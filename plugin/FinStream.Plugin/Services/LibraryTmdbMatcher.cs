using System;
using System.Collections.Generic;
using System.Linq;
using Jellyfin.Data.Enums;
using MediaBrowser.Controller.Entities;
using MediaBrowser.Controller.Library;
using MediaBrowser.Model.Entities;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Builds a TMDB-id → Jellyfin item Guid index from the local library
/// (same provider-id keys as FinStream Kotlin <c>tmdbIdFromProviderIds</c>).
/// </summary>
public sealed class LibraryTmdbMatcher
{
    private static readonly string[] TmdbProviderKeys =
    [
        "Tmdb",
        "tmdb",
        "TMDB",
        "TheMovieDb",
        "themoviedb",
    ];

    private readonly ILibraryManager _libraryManager;
    private readonly ILogger<LibraryTmdbMatcher> _logger;

    /// <summary>
    /// Initializes a new instance of the <see cref="LibraryTmdbMatcher"/> class.
    /// </summary>
    public LibraryTmdbMatcher(ILibraryManager libraryManager, ILogger<LibraryTmdbMatcher> logger)
    {
        _libraryManager = libraryManager;
        _logger = logger;
    }

    /// <summary>
    /// Builds index keys <c>movie:{tmdbId}</c> / <c>tv:{tmdbId}</c> → item Guid.
    /// </summary>
    public IReadOnlyDictionary<string, Guid> BuildIndex(bool includeMovies, bool includeSeries)
    {
        var index = new Dictionary<string, Guid>(StringComparer.OrdinalIgnoreCase);
        var kinds = new List<BaseItemKind>();
        if (includeMovies)
        {
            kinds.Add(BaseItemKind.Movie);
        }

        if (includeSeries)
        {
            kinds.Add(BaseItemKind.Series);
        }

        if (kinds.Count == 0)
        {
            return index;
        }

        var items = _libraryManager.GetItemList(new InternalItemsQuery
        {
            IncludeItemTypes = kinds.ToArray(),
            Recursive = true,
            HasTmdbId = true,
        });

        foreach (var item in items)
        {
            var tmdbId = ResolveTmdbId(item);
            if (string.IsNullOrWhiteSpace(tmdbId))
            {
                continue;
            }

            var key = item.GetBaseItemKind() switch
            {
                BaseItemKind.Movie => $"movie:{tmdbId}",
                BaseItemKind.Series => $"tv:{tmdbId}",
                _ => null,
            };
            if (key is null)
            {
                continue;
            }

            // Keep the first match; duplicates are rare (same as client putIfAbsent).
            index.TryAdd(key, item.Id);
        }

        _logger.LogInformation(
            "FinStream TMDB library index size={Count} (movies={Movies}, series={Series})",
            index.Count,
            includeMovies,
            includeSeries);
        return index;
    }

    /// <summary>
    /// Builds TVDB series id → Jellyfin item Guid.
    /// </summary>
    public IReadOnlyDictionary<string, Guid> BuildTvdbSeriesIndex()
    {
        var index = new Dictionary<string, Guid>(StringComparer.OrdinalIgnoreCase);
        var items = _libraryManager.GetItemList(new InternalItemsQuery
        {
            IncludeItemTypes = [BaseItemKind.Series],
            Recursive = true,
        });

        foreach (var item in items)
        {
            var tvdbId = ResolveTvdbId(item);
            if (string.IsNullOrWhiteSpace(tvdbId))
            {
                continue;
            }

            index.TryAdd(tvdbId, item.Id);
        }

        _logger.LogInformation("FinStream TVDB series index size={Count}", index.Count);
        return index;
    }

    /// <summary>
    /// TMDB series id → Jellyfin item Guid (keys <c>tv:{tmdbId}</c>).
    /// </summary>
    public IReadOnlyDictionary<string, Guid> BuildSeriesTmdbIndex() =>
        BuildIndex(includeMovies: false, includeSeries: true);

    /// <summary>
    /// IMDB series id → Jellyfin item Guid.
    /// </summary>
    public IReadOnlyDictionary<string, Guid> BuildImdbSeriesIndex()
    {
        var index = new Dictionary<string, Guid>(StringComparer.OrdinalIgnoreCase);
        var items = _libraryManager.GetItemList(new InternalItemsQuery
        {
            IncludeItemTypes = [BaseItemKind.Series],
            Recursive = true,
        });

        foreach (var item in items)
        {
            var imdbId = ResolveImdbId(item);
            if (string.IsNullOrWhiteSpace(imdbId))
            {
                continue;
            }

            index.TryAdd(imdbId, item.Id);
        }

        _logger.LogInformation("FinStream IMDB series index size={Count}", index.Count);
        return index;
    }

    /// <summary>
    /// All library series ids (for series-collection refresh, including titles without TVDB).
    /// </summary>
    public IReadOnlyList<Guid> ListSeriesItemIds()
    {
        var items = _libraryManager.GetItemList(new InternalItemsQuery
        {
            IncludeItemTypes = [BaseItemKind.Series],
            Recursive = true,
        });
        return items.Select(item => item.Id).ToList();
    }

    /// <summary>
    /// Resolves TVDB id for a Jellyfin series item.
    /// </summary>
    public string? GetSeriesTvdbId(Guid itemId)
    {
        var item = _libraryManager.GetItemById(itemId);
        if (item is null || item.GetBaseItemKind() != BaseItemKind.Series)
        {
            return null;
        }

        return ResolveTvdbId(item);
    }

    /// <summary>
    /// Resolves TMDB id for a Jellyfin series item.
    /// </summary>
    public string? GetSeriesTmdbId(Guid itemId)
    {
        var item = _libraryManager.GetItemById(itemId);
        if (item is null || item.GetBaseItemKind() != BaseItemKind.Series)
        {
            return null;
        }

        return ResolveTmdbId(item);
    }

    /// <summary>
    /// Resolves TMDB id for a Jellyfin movie item.
    /// </summary>
    public string? GetMovieTmdbId(Guid itemId)
    {
        var item = _libraryManager.GetItemById(itemId);
        if (item is null || item.GetBaseItemKind() != BaseItemKind.Movie)
        {
            return null;
        }

        return ResolveTmdbId(item);
    }

    /// <summary>
    /// Matches ranked TMDB entries against a library index (order preserved, max <paramref name="limit"/>).
    /// </summary>
    public static IReadOnlyList<Guid> MatchRanked(
        IEnumerable<TmdbHttpClient.RankedEntry> ranked,
        IReadOnlyDictionary<string, Guid> index,
        int limit)
    {
        var result = new List<Guid>(Math.Min(limit, 10));
        var seen = new HashSet<Guid>();
        foreach (var entry in ranked)
        {
            var key = $"{entry.MediaKind}:{entry.Id}";
            if (!index.TryGetValue(key, out var guid))
            {
                continue;
            }

            if (!seen.Add(guid))
            {
                continue;
            }

            result.Add(guid);
            if (result.Count >= limit)
            {
                break;
            }
        }

        return result;
    }

    /// <summary>
    /// Same key priority as Kotlin <c>tmdbIdFromProviderIds</c>.
    /// </summary>
    private static string? ResolveTmdbId(BaseItem item)
    {
        var fromEnum = item.GetProviderId(MetadataProvider.Tmdb);
        if (!string.IsNullOrWhiteSpace(fromEnum))
        {
            return fromEnum.Trim();
        }

        var providerIds = item.ProviderIds;
        if (providerIds is null || providerIds.Count == 0)
        {
            return null;
        }

        foreach (var key in TmdbProviderKeys)
        {
            if (providerIds.TryGetValue(key, out var value) && !string.IsNullOrWhiteSpace(value))
            {
                return value.Trim();
            }
        }

        // Case-insensitive scan for any leftover key variants.
        foreach (var pair in providerIds)
        {
            if (pair.Key.Contains("tmdb", StringComparison.OrdinalIgnoreCase) ||
                pair.Key.Contains("themoviedb", StringComparison.OrdinalIgnoreCase))
            {
                if (!string.IsNullOrWhiteSpace(pair.Value))
                {
                    return pair.Value.Trim();
                }
            }
        }

        return null;
    }

    private static string? ResolveImdbId(BaseItem item)
    {
        var fromEnum = item.GetProviderId(MetadataProvider.Imdb);
        if (!string.IsNullOrWhiteSpace(fromEnum))
        {
            return fromEnum.Trim();
        }

        var providerIds = item.ProviderIds;
        if (providerIds is null || providerIds.Count == 0)
        {
            return null;
        }

        foreach (var pair in providerIds)
        {
            if (pair.Key.Contains("imdb", StringComparison.OrdinalIgnoreCase) &&
                !string.IsNullOrWhiteSpace(pair.Value))
            {
                return pair.Value.Trim();
            }
        }

        return null;
    }

    private static readonly string[] TvdbProviderKeys =
    [
        "Tvdb",
        "tvdb",
        "TVDB",
        "TheTVDB",
        "thetvdb",
    ];

    private static string? ResolveTvdbId(BaseItem item)
    {
        var fromEnum = item.GetProviderId(MetadataProvider.Tvdb);
        if (!string.IsNullOrWhiteSpace(fromEnum))
        {
            return fromEnum.Trim();
        }

        var providerIds = item.ProviderIds;
        if (providerIds is null || providerIds.Count == 0)
        {
            return null;
        }

        foreach (var key in TvdbProviderKeys)
        {
            if (providerIds.TryGetValue(key, out var value) && !string.IsNullOrWhiteSpace(value))
            {
                return value.Trim();
            }
        }

        foreach (var pair in providerIds)
        {
            if (pair.Key.Contains("tvdb", StringComparison.OrdinalIgnoreCase) &&
                !string.IsNullOrWhiteSpace(pair.Value))
            {
                return pair.Value.Trim();
            }
        }

        return null;
    }
}
