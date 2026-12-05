using System;
using System.Collections.Generic;
using System.IO;
using System.Text.Json;
using System.Text.Json.Serialization;
using MediaBrowser.Common.Configuration;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Persists Top 10 Jellyfin item id lists to disk. Never throws during construction.
/// </summary>
public sealed class Top10CacheStore
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        WriteIndented = true,
    };

    private readonly IApplicationPaths _applicationPaths;
    private readonly ILogger<Top10CacheStore> _logger;
    private readonly object _gate = new();
    private string? _cachePath;
    private Top10CacheFile _cache = new();
    private bool _loaded;
    private bool _dirty;

    /// <summary>
    /// Initializes a new instance of the <see cref="Top10CacheStore"/> class.
    /// </summary>
    public Top10CacheStore(IApplicationPaths applicationPaths, ILogger<Top10CacheStore> logger)
    {
        _applicationPaths = applicationPaths;
        _logger = logger;
        // Do not touch the filesystem here — failures must not abort plugin load.
    }

    /// <summary>
    /// Top 10 scopes served by the plugin.
    /// </summary>
    public enum Top10Scope
    {
        Home,
        Movies,
        Series,
    }

    /// <summary>
    /// Snapshot for one scope.
    /// </summary>
    public sealed class ScopeSnapshot
    {
        /// <summary>
        /// Gets or sets ordered Jellyfin item ids.
        /// </summary>
        public List<string> ItemIds { get; set; } = [];

        /// <summary>
        /// Gets or sets last refresh UTC timestamp.
        /// </summary>
        public DateTime? UpdatedAt { get; set; }
    }

    /// <summary>
    /// Parses scope query values: home | movies | series.
    /// </summary>
    public static bool TryParseScope(string? scope, out Top10Scope parsed)
    {
        parsed = Top10Scope.Home;
        if (string.IsNullOrWhiteSpace(scope))
        {
            return false;
        }

        switch (scope.Trim().ToLowerInvariant())
        {
            case "home":
                parsed = Top10Scope.Home;
                return true;
            case "movies":
                parsed = Top10Scope.Movies;
                return true;
            case "series":
                parsed = Top10Scope.Series;
                return true;
            default:
                return false;
        }
    }

    /// <summary>
    /// Returns a copy of the cached snapshot for <paramref name="scope"/>.
    /// </summary>
    public ScopeSnapshot Get(Top10Scope scope)
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            return Clone(GetMutable(scope));
        }
    }

    /// <summary>
    /// True when the scope has no cached ids.
    /// </summary>
    public bool IsEmpty(Top10Scope scope)
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            return GetMutable(scope).ItemIds.Count == 0;
        }
    }

    /// <summary>
    /// True when all scopes are empty.
    /// </summary>
    public bool IsAllEmpty()
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            return _cache.Home.ItemIds.Count == 0
                && _cache.Movies.ItemIds.Count == 0
                && _cache.Series.ItemIds.Count == 0;
        }
    }

    /// <summary>
    /// True when the scope has never been refreshed or is older than <paramref name="maxAge"/>.
    /// Empty ItemIds with a fresh UpdatedAt do not need refresh.
    /// </summary>
    public bool NeedsRefresh(Top10Scope scope, TimeSpan maxAge)
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            var updatedAt = GetMutable(scope).UpdatedAt;
            if (updatedAt is null)
            {
                return true;
            }

            return DateTime.UtcNow - updatedAt.Value > maxAge;
        }
    }

    /// <summary>
    /// Replaces the snapshot for <paramref name="scope"/>.
    /// </summary>
    public void Set(Top10Scope scope, IReadOnlyList<Guid> itemIds, DateTime updatedAtUtc, bool persistImmediately = true)
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            var target = GetMutable(scope);
            // Dashed Guid strings for Jellyfin REST Ids= compatibility.
            target.ItemIds = new List<string>(itemIds.Count);
            foreach (var id in itemIds)
            {
                target.ItemIds.Add(id.ToString("D"));
            }

            target.UpdatedAt = updatedAtUtc;
            _dirty = true;
            if (persistImmediately)
            {
                SaveUnlocked();
                _dirty = false;
            }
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

    private ScopeSnapshot GetMutable(Top10Scope scope) =>
        scope switch
        {
            Top10Scope.Movies => _cache.Movies,
            Top10Scope.Series => _cache.Series,
            _ => _cache.Home,
        };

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
                _logger.LogWarning("FinStream Top10 cache: DataPath is empty; using in-memory only");
                return;
            }

            var dir = Path.Combine(dataPath, "finstream");
            Directory.CreateDirectory(dir);
            _cachePath = Path.Combine(dir, "top10-cache.json");
            LoadUnlocked();
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "FinStream Top10 cache init failed; using in-memory only");
            _cachePath = null;
            _cache = new Top10CacheFile();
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
            var loaded = JsonSerializer.Deserialize<Top10CacheFile>(json, JsonOptions);
            if (loaded is not null)
            {
                _cache = loaded;
            }
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "Failed to load FinStream Top10 cache from {Path}", _cachePath);
            _cache = new Top10CacheFile();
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
            _logger.LogWarning(ex, "Failed to save FinStream Top10 cache to {Path}", _cachePath);
        }
    }

    private static ScopeSnapshot Clone(ScopeSnapshot source) =>
        new()
        {
            ItemIds = [.. source.ItemIds],
            UpdatedAt = source.UpdatedAt,
        };

    private sealed class Top10CacheFile
    {
        [JsonPropertyName("home")]
        public ScopeSnapshot Home { get; set; } = new();

        [JsonPropertyName("movies")]
        public ScopeSnapshot Movies { get; set; } = new();

        [JsonPropertyName("series")]
        public ScopeSnapshot Series { get; set; } = new();
    }
}
