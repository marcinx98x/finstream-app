using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text.Json;
using System.Text.Json.Serialization;
using MediaBrowser.Common.Configuration;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Persists TMDB movie-collection → Jellyfin item ids. Never throws during construction.
/// </summary>
public sealed class MovieCollectionCacheStore
{
    private const int NoCollectionId = 0;

    /// <summary>
    /// Max franchise rows returned to FinStream browse (Movies tab).
    /// </summary>
    public const int BrowseCatalogLimit = 25;

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        WriteIndented = true,
    };

    private readonly IApplicationPaths _applicationPaths;
    private readonly ILogger<MovieCollectionCacheStore> _logger;
    private readonly string _fileName;
    private readonly object _gate = new();
    private string? _cachePath;
    private MovieCollectionCacheFile _cache = new();
    private bool _loaded;
    private bool _dirty;

    /// <summary>
    /// Initializes a new instance of the <see cref="MovieCollectionCacheStore"/> class.
    /// </summary>
    public MovieCollectionCacheStore(
        IApplicationPaths applicationPaths,
        ILogger<MovieCollectionCacheStore> logger,
        string fileName = "movie-collections-cache.json")
    {
        _applicationPaths = applicationPaths;
        _logger = logger;
        _fileName = string.IsNullOrWhiteSpace(fileName) ? "movie-collections-cache.json" : fileName;
    }

    /// <summary>
    /// Cached collection payload.
    /// </summary>
    public sealed class CollectionSnapshot
    {
        public int CollectionId { get; set; }

        public string Title { get; set; } = string.Empty;

        public List<string> ItemIds { get; set; } = [];

        public DateTime? UpdatedAt { get; set; }
    }

    /// <summary>
    /// Returns a cached collection for a library item, or null if unknown / expired negative.
    /// Empty <see cref="CollectionSnapshot.ItemIds"/> means no franchise (negative cache).
    /// When <paramref name="maxNegativeAge"/> is set, negatives older than that are dropped so
    /// library growth (e.g. adding a second series) can re-resolve.
    /// Expired negatives are evicted from memory only — no disk write on the read path.
    /// </summary>
    public CollectionSnapshot? TryGetByItemId(Guid itemId, TimeSpan? maxNegativeAge = null)
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            var key = itemId.ToString("D");
            if (!_cache.ItemToCollectionId.TryGetValue(key, out var collectionId))
            {
                return null;
            }

            if (collectionId == NoCollectionId)
            {
                if (maxNegativeAge is { } ttl &&
                    _cache.NegativeUpdatedAt.TryGetValue(key, out var updatedAt) &&
                    DateTime.UtcNow - updatedAt > ttl)
                {
                    _cache.ItemToCollectionId.Remove(key);
                    _cache.NegativeUpdatedAt.Remove(key);
                    return null;
                }

                // Legacy negatives without a timestamp: treat as expired when a TTL is requested.
                if (maxNegativeAge is not null && !_cache.NegativeUpdatedAt.ContainsKey(key))
                {
                    _cache.ItemToCollectionId.Remove(key);
                    return null;
                }

                return new CollectionSnapshot
                {
                    CollectionId = NoCollectionId,
                    UpdatedAt = _cache.NegativeUpdatedAt.TryGetValue(key, out var at) ? at : null,
                };
            }

            if (!_cache.Collections.TryGetValue(collectionId.ToString(), out var snapshot) || snapshot is null)
            {
                return null;
            }

            return Clone(snapshot);
        }
    }

    /// <summary>
    /// Stores a resolved collection (or a negative result) and maps every member item to it.
    /// </summary>
    public void Set(
        Guid requestedItemId,
        int collectionId,
        string title,
        IReadOnlyList<string> itemIds,
        bool persistImmediately = true)
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            var now = DateTime.UtcNow;
            var requestedKey = requestedItemId.ToString("D");
            if (collectionId == NoCollectionId || itemIds.Count < 2)
            {
                _cache.ItemToCollectionId[requestedKey] = NoCollectionId;
                _cache.NegativeUpdatedAt[requestedKey] = now;
                MarkDirtyAndMaybePersist(persistImmediately);
                return;
            }

            var snapshot = new CollectionSnapshot
            {
                CollectionId = collectionId,
                Title = title,
                ItemIds = [.. itemIds],
                UpdatedAt = now,
            };
            _cache.Collections[collectionId.ToString()] = snapshot;
            foreach (var id in itemIds)
            {
                _cache.ItemToCollectionId[id] = collectionId;
                _cache.NegativeUpdatedAt.Remove(id);
            }

            _cache.ItemToCollectionId[requestedKey] = collectionId;
            _cache.NegativeUpdatedAt.Remove(requestedKey);
            MarkDirtyAndMaybePersist(persistImmediately);
        }
    }

    /// <summary>
    /// Writes dirty in-memory state to disk (atomic tmp → move).
    /// </summary>
    public void Flush()
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            if (!_dirty)
            {
                return;
            }

            SaveUnlocked();
            _dirty = false;
        }
    }

    /// <summary>
    /// Number of cached franchises with at least two library titles.
    /// </summary>
    public int CatalogCount()
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            return _cache.Collections.Values.Count(s => s is not null && s.ItemIds.Count >= 2);
        }
    }

    /// <summary>
    /// Browse catalog: largest franchises first, then title. No TMDB calls.
    /// </summary>
    public IReadOnlyList<CollectionSnapshot> ListCatalog(int limit = BrowseCatalogLimit)
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            var take = Math.Max(limit, 0);
            return _cache.Collections.Values
                .Where(s => s is not null && s.ItemIds.Count >= 2)
                .OrderByDescending(s => s.ItemIds.Count)
                .ThenBy(s => s.Title, StringComparer.OrdinalIgnoreCase)
                .Take(take)
                .Select(Clone)
                .ToList();
        }
    }

    private void MarkDirtyAndMaybePersist(bool persistImmediately)
    {
        _dirty = true;
        if (persistImmediately)
        {
            SaveUnlocked();
            _dirty = false;
        }
    }

    private void EnsureLoadedUnlocked()
    {
        if (_loaded)
        {
            return;
        }

        _loaded = true;
        try
        {
            var dataPath = _applicationPaths.DataPath;
            if (string.IsNullOrWhiteSpace(dataPath))
            {
                _logger.LogWarning("FinStream movie-collection cache: DataPath is empty; using in-memory only");
                return;
            }

            var dir = Path.Combine(dataPath, "finstream");
            Directory.CreateDirectory(dir);
            _cachePath = Path.Combine(dir, _fileName);
            LoadUnlocked();
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "FinStream movie-collection cache init failed; using in-memory only");
            _cachePath = null;
            _cache = new MovieCollectionCacheFile();
        }
    }

    private void LoadUnlocked()
    {
        if (string.IsNullOrEmpty(_cachePath) || !File.Exists(_cachePath))
        {
            return;
        }

        try
        {
            var json = File.ReadAllText(_cachePath);
            var loaded = JsonSerializer.Deserialize<MovieCollectionCacheFile>(json, JsonOptions);
            if (loaded is not null)
            {
                _cache = loaded;
            }
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "Failed to load FinStream movie-collection cache from {Path}", _cachePath);
            _cache = new MovieCollectionCacheFile();
        }
    }

    private void SaveUnlocked()
    {
        if (string.IsNullOrEmpty(_cachePath))
        {
            return;
        }

        try
        {
            var json = JsonSerializer.Serialize(_cache, JsonOptions);
            var tmp = _cachePath + ".tmp";
            File.WriteAllText(tmp, json);
            File.Move(tmp, _cachePath, overwrite: true);
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "Failed to save FinStream movie-collection cache to {Path}", _cachePath);
        }
    }

    private static CollectionSnapshot Clone(CollectionSnapshot source) =>
        new()
        {
            CollectionId = source.CollectionId,
            Title = source.Title,
            ItemIds = [.. source.ItemIds],
            UpdatedAt = source.UpdatedAt,
        };

    private sealed class MovieCollectionCacheFile
    {
        [JsonPropertyName("itemToCollectionId")]
        public Dictionary<string, int> ItemToCollectionId { get; set; } = new(StringComparer.OrdinalIgnoreCase);

        [JsonPropertyName("negativeUpdatedAt")]
        public Dictionary<string, DateTime> NegativeUpdatedAt { get; set; } = new(StringComparer.OrdinalIgnoreCase);

        [JsonPropertyName("collections")]
        public Dictionary<string, CollectionSnapshot> Collections { get; set; } = new(StringComparer.OrdinalIgnoreCase);
    }
}
