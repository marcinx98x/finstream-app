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
/// Persists TMDB genre lists per language (<c>finstream/genre-translations.json</c>).
/// Never throws; falls back to in-memory only when the data folder is unusable.
/// </summary>
public sealed class GenreTranslationCacheStore
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        WriteIndented = true,
    };

    private readonly IApplicationPaths _applicationPaths;
    private readonly ILogger<GenreTranslationCacheStore> _logger;
    private readonly object _gate = new();
    private string? _cachePath;
    private CacheFile _cache = new();
    private bool _loaded;

    /// <summary>
    /// Initializes a new instance of the <see cref="GenreTranslationCacheStore"/> class.
    /// </summary>
    public GenreTranslationCacheStore(IApplicationPaths applicationPaths, ILogger<GenreTranslationCacheStore> logger)
    {
        _applicationPaths = applicationPaths;
        _logger = logger;
    }

    /// <summary>
    /// Languages with a stored list and the time each was fetched.
    /// </summary>
    public IReadOnlyDictionary<string, DateTime> FetchedLanguages()
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            return _cache.Languages.ToDictionary(p => p.Key, p => p.Value.FetchedAt);
        }
    }

    /// <summary>
    /// Snapshot of all stored languages: language → (movie genres, tv genres).
    /// </summary>
    public IReadOnlyDictionary<string, LanguageLists> Snapshot()
    {
        lock (_gate)
        {
            EnsureLoadedUnlocked();
            return _cache.Languages.ToDictionary(
                p => p.Key,
                p => new LanguageLists
                {
                    FetchedAt = p.Value.FetchedAt,
                    Movie = new Dictionary<int, string>(p.Value.Movie),
                    Tv = new Dictionary<int, string>(p.Value.Tv),
                });
        }
    }

    /// <summary>
    /// Stores one language. Empty lists are ignored so a failed fetch never wipes good data.
    /// </summary>
    public void Set(string language, IReadOnlyList<TmdbHttpClient.GenreEntry> movie, IReadOnlyList<TmdbHttpClient.GenreEntry> tv, DateTime fetchedAtUtc)
    {
        if (movie.Count == 0 && tv.Count == 0)
        {
            return;
        }

        lock (_gate)
        {
            EnsureLoadedUnlocked();
            _cache.Languages[language] = new LanguageLists
            {
                FetchedAt = fetchedAtUtc,
                Movie = movie.GroupBy(g => g.Id).ToDictionary(g => g.Key, g => g.First().Name),
                Tv = tv.GroupBy(g => g.Id).ToDictionary(g => g.Key, g => g.First().Name),
            };
            SaveUnlocked();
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
                return;
            }

            var dir = Path.Combine(dataPath, "finstream");
            Directory.CreateDirectory(dir);
            _cachePath = Path.Combine(dir, "genre-translations.json");
            if (File.Exists(_cachePath))
            {
                var loaded = JsonSerializer.Deserialize<CacheFile>(File.ReadAllText(_cachePath), JsonOptions);
                if (loaded?.Languages is not null)
                {
                    _cache = loaded;
                }
            }
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "FinStream genre translation cache init failed; using in-memory only");
            _cachePath = null;
            _cache = new CacheFile();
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
            File.WriteAllText(_cachePath, JsonSerializer.Serialize(_cache, JsonOptions));
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "Failed to save FinStream genre translation cache to {Path}", _cachePath);
        }
    }

    /// <summary>
    /// TMDB genre names for one language.
    /// </summary>
    public sealed class LanguageLists
    {
        /// <summary>
        /// Gets or sets fetch time (UTC).
        /// </summary>
        [JsonPropertyName("fetchedAt")]
        public DateTime FetchedAt { get; set; }

        /// <summary>
        /// Gets or sets movie genres: TMDB id → name.
        /// </summary>
        [JsonPropertyName("movie")]
        public Dictionary<int, string> Movie { get; set; } = [];

        /// <summary>
        /// Gets or sets TV genres: TMDB id → name.
        /// </summary>
        [JsonPropertyName("tv")]
        public Dictionary<int, string> Tv { get; set; } = [];
    }

    private sealed class CacheFile
    {
        [JsonPropertyName("languages")]
        public Dictionary<string, LanguageLists> Languages { get; set; } = [];
    }
}
