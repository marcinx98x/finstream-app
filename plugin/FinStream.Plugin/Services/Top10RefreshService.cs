using System;
using System.Collections.Concurrent;
using System.Collections.Generic;
using System.Linq;
using System.Threading;
using System.Threading.Tasks;
using MediaBrowser.Controller.Library;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Refreshes Top 10 caches from TMDB + local library matching (same flow as old FinStream client).
/// Process-wide gates so per-request factory reuse still serializes external API work.
/// </summary>
public sealed class Top10RefreshService
{
    private const int Top10Limit = 10;
    private const int SimilarLimit = 20;
    private const int CollectionTmdbDelayMs = 250;
    private const int CollectionTvdbDelayMs = 200;

    /// <summary>
    /// Negatives (no universe / &lt;2 library hits) expire so adding spin-offs can re-resolve.
    /// </summary>
    private static readonly TimeSpan NegativeCacheTtl = TimeSpan.FromHours(12);

    private static readonly TimeSpan ScopeTtl = TimeSpan.FromHours(12);
    private static readonly TimeSpan RefreshBackoff = TimeSpan.FromMinutes(5);

    private static readonly SemaphoreSlim RefreshGate = new(1, 1);
    private static readonly SemaphoreSlim CollectionRefreshGate = new(1, 1);
    private static readonly SemaphoreSlim SeriesCollectionRefreshGate = new(1, 1);
    private static readonly object BackoffGate = new();
    private static DateTime? LastFailedOrEmptyAttemptUtc;

    private static readonly ConcurrentDictionary<Guid, Task<IReadOnlyList<string>>> SimilarFlights = new();
    private static readonly ConcurrentDictionary<Guid, Task<MovieCollectionResolveResult>> MovieCollectionFlights = new();
    private static readonly ConcurrentDictionary<Guid, Task<MovieCollectionResolveResult>> SeriesCollectionFlights = new();

    private readonly TmdbHttpClient _tmdb;
    private readonly TvdbHttpClient _tvdb;
    private readonly LibraryTmdbMatcher _matcher;
    private readonly Top10CacheStore _cache;
    private readonly MovieCollectionCacheStore _collectionCache;
    private readonly MovieCollectionCacheStore _seriesCollectionCache;
    private readonly ILibraryManager _libraryManager;
    private readonly ILogger<Top10RefreshService> _logger;

    /// <summary>
    /// Initializes a new instance of the <see cref="Top10RefreshService"/> class.
    /// </summary>
    public Top10RefreshService(
        TmdbHttpClient tmdb,
        TvdbHttpClient tvdb,
        LibraryTmdbMatcher matcher,
        Top10CacheStore cache,
        MovieCollectionCacheStore collectionCache,
        MovieCollectionCacheStore seriesCollectionCache,
        ILibraryManager libraryManager,
        ILogger<Top10RefreshService> logger)
    {
        _tmdb = tmdb;
        _tvdb = tvdb;
        _matcher = matcher;
        _cache = cache;
        _collectionCache = collectionCache;
        _seriesCollectionCache = seriesCollectionCache;
        _libraryManager = libraryManager;
        _logger = logger;
    }

    /// <summary>
    /// Refreshes all Top 10 scopes. No-op when TMDB key is missing.
    /// When <paramref name="force"/> is false, skips work if another caller already refreshed within TTL.
    /// </summary>
    public async Task RefreshAllAsync(CancellationToken cancellationToken, bool force = true)
    {
        var apiKey = Plugin.Instance?.Configuration.TmdbApiKey?.Trim();
        if (string.IsNullOrWhiteSpace(apiKey))
        {
            _logger.LogWarning("FinStream Top10 refresh skipped: TMDB API key is not configured");
            return;
        }

        await RefreshGate.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            if (!force &&
                !_cache.NeedsRefresh(Top10CacheStore.Top10Scope.Home, ScopeTtl) &&
                !_cache.NeedsRefresh(Top10CacheStore.Top10Scope.Movies, ScopeTtl) &&
                !_cache.NeedsRefresh(Top10CacheStore.Top10Scope.Series, ScopeTtl))
            {
                return;
            }

            var now = DateTime.UtcNow;
            var movieSeriesIndex = _matcher.BuildIndex(includeMovies: true, includeSeries: true);
            var movieIndex = FilterIndex(movieSeriesIndex, "movie:");
            var seriesIndex = FilterIndex(movieSeriesIndex, "tv:");

            IReadOnlyList<TmdbHttpClient.RankedEntry> trending;
            IReadOnlyList<TmdbHttpClient.RankedEntry> popularMovies;
            IReadOnlyList<TmdbHttpClient.RankedEntry> popularTv;
            IReadOnlyList<Guid> seriesIds;
            try
            {
                trending = await _tmdb.GetTrendingAllDayAsync(apiKey, cancellationToken).ConfigureAwait(false);
                popularMovies = await _tmdb.GetPopularMoviesAsync(apiKey, cancellationToken).ConfigureAwait(false);
                (popularTv, seriesIds) = await MatchPopularTvUntilLimitAsync(
                        apiKey,
                        seriesIndex,
                        cancellationToken)
                    .ConfigureAwait(false);
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "FinStream Top10 refresh failed: TMDB request error (cache unchanged)");
                MarkBackoff();
                throw;
            }

            _logger.LogInformation(
                "FinStream TMDB fetched: trending={Trending}, popularMovies={Movies}, popularTv={Tv}",
                trending.Count,
                popularMovies.Count,
                popularTv.Count);

            var homeIds = LibraryTmdbMatcher.MatchRanked(trending, movieSeriesIndex, Top10Limit);
            _cache.Set(Top10CacheStore.Top10Scope.Home, homeIds, now, persistImmediately: false);
            WarnIfEmpty("home", trending.Count, movieSeriesIndex.Count, homeIds.Count);

            var movieIds = LibraryTmdbMatcher.MatchRanked(popularMovies, movieIndex, Top10Limit);
            _cache.Set(Top10CacheStore.Top10Scope.Movies, movieIds, now, persistImmediately: false);
            WarnIfEmpty("movies", popularMovies.Count, movieIndex.Count, movieIds.Count);

            _cache.Set(Top10CacheStore.Top10Scope.Series, seriesIds, now, persistImmediately: false);
            WarnIfEmpty("series", popularTv.Count, seriesIndex.Count, seriesIds.Count);

            _cache.Flush();

            if (homeIds.Count == 0 && movieIds.Count == 0 && seriesIds.Count == 0)
            {
                MarkBackoff();
            }
            else
            {
                ClearBackoff();
            }

            _logger.LogInformation(
                "FinStream Top10 refreshed: home={Home}, movies={Movies}, series={Series}",
                homeIds.Count,
                movieIds.Count,
                seriesIds.Count);
        }
        finally
        {
            RefreshGate.Release();
        }
    }

    /// <summary>
    /// Ensures cache for <paramref name="scope"/> is fresh (TTL / missing UpdatedAt), not merely non-empty.
    /// </summary>
    public async Task EnsureScopeAsync(Top10CacheStore.Top10Scope scope, CancellationToken cancellationToken)
    {
        if (!_cache.NeedsRefresh(scope, ScopeTtl))
        {
            return;
        }

        if (IsInBackoff())
        {
            return;
        }

        var apiKey = Plugin.Instance?.Configuration.TmdbApiKey?.Trim();
        if (string.IsNullOrWhiteSpace(apiKey))
        {
            return;
        }

        try
        {
            await RefreshAllAsync(cancellationToken, force: false).ConfigureAwait(false);
        }
        catch (Exception ex)
        {
            MarkBackoff();
            _logger.LogWarning(ex, "FinStream Top10 lazy refresh failed for scope {Scope}", scope);
        }
    }

    /// <summary>
    /// Incremental TMDB collection scan for every library movie with a TMDB id.
    /// Uses a separate gate so Top 10 HTTP is not blocked for minutes.
    /// </summary>
    public async Task RefreshMovieCollectionsAsync(
        CancellationToken cancellationToken,
        IProgress<double>? progress = null)
    {
        var apiKey = Plugin.Instance?.Configuration.TmdbApiKey?.Trim();
        if (string.IsNullOrWhiteSpace(apiKey))
        {
            _logger.LogWarning("FinStream movie-collection refresh skipped: TMDB API key is not configured");
            progress?.Report(100);
            return;
        }

        await CollectionRefreshGate.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            var movieIndex = _matcher.BuildIndex(includeMovies: true, includeSeries: false);
            var entries = movieIndex.ToList();
            var total = Math.Max(entries.Count, 1);
            var lookedUp = 0;
            var skipped = 0;

            for (var i = 0; i < entries.Count; i++)
            {
                cancellationToken.ThrowIfCancellationRequested();
                progress?.Report(100.0 * i / total);

                var itemId = entries[i].Value;
                if (_collectionCache.TryGetByItemId(itemId, NegativeCacheTtl) is not null)
                {
                    skipped++;
                    continue;
                }

                var tmdbId = TmdbIdFromMovieIndexKey(entries[i].Key) ?? _matcher.GetMovieTmdbId(itemId);
                await ResolveMovieCollectionWithIndexAsync(
                        itemId,
                        tmdbId,
                        apiKey,
                        movieIndex,
                        persistImmediately: false,
                        cancellationToken)
                    .ConfigureAwait(false);
                lookedUp++;
                await Task.Delay(CollectionTmdbDelayMs, cancellationToken).ConfigureAwait(false);
            }

            _collectionCache.Flush();
            progress?.Report(100);
            _logger.LogInformation(
                "FinStream movie collections refreshed: catalog={Catalog}, tmdbLookups={Lookups}, skippedCached={Skipped}",
                _collectionCache.CatalogCount(),
                lookedUp,
                skipped);
        }
        finally
        {
            CollectionRefreshGate.Release();
        }
    }

    /// <summary>
    /// Incremental TVDB official-list scan for every library series.
    /// </summary>
    public async Task RefreshSeriesCollectionsAsync(
        CancellationToken cancellationToken,
        IProgress<double>? progress = null)
    {
        var apiKey = Plugin.Instance?.Configuration.TvdbApiKey?.Trim();
        if (string.IsNullOrWhiteSpace(apiKey))
        {
            _logger.LogWarning("FinStream series-collection refresh skipped: TVDB API key is not configured");
            progress?.Report(100);
            return;
        }

        await SeriesCollectionRefreshGate.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            if (!await _tvdb.TryLoginAsync(apiKey, cancellationToken).ConfigureAwait(false))
            {
                _logger.LogWarning(
                    "FinStream series-collection refresh skipped: TVDB login failed (check API key and PIN)");
                progress?.Report(100);
                return;
            }

            var seriesIndex = _matcher.BuildTvdbSeriesIndex();
            var tmdbIndex = _matcher.BuildSeriesTmdbIndex();
            var imdbIndex = _matcher.BuildImdbSeriesIndex();
            var entries = _matcher.ListSeriesItemIds();
            var total = Math.Max(entries.Count, 1);
            var lookedUp = 0;
            var skipped = 0;
            var remoteCache = new Dictionary<int, TvdbHttpClient.SeriesRemoteIds>();

            for (var i = 0; i < entries.Count; i++)
            {
                cancellationToken.ThrowIfCancellationRequested();
                progress?.Report(100.0 * i / total);

                var itemId = entries[i];
                if (_seriesCollectionCache.TryGetByItemId(itemId, NegativeCacheTtl) is not null)
                {
                    skipped++;
                    continue;
                }

                var tvdbId = await ResolveSeriesTvdbIdAsync(itemId, cancellationToken).ConfigureAwait(false);
                await ResolveSeriesCollectionWithIndexAsync(
                        itemId,
                        tvdbId,
                        apiKey,
                        seriesIndex,
                        tmdbIndex,
                        imdbIndex,
                        remoteCache,
                        persistImmediately: false,
                        cancellationToken)
                    .ConfigureAwait(false);
                lookedUp++;
                await Task.Delay(CollectionTvdbDelayMs, cancellationToken).ConfigureAwait(false);
            }

            _seriesCollectionCache.Flush();
            progress?.Report(100);
            _logger.LogInformation(
                "FinStream series collections refreshed: catalog={Catalog}, tvdbLookups={Lookups}, skippedCached={Skipped}",
                _seriesCollectionCache.CatalogCount(),
                lookedUp,
                skipped);
        }
        finally
        {
            SeriesCollectionRefreshGate.Release();
        }
    }

    /// <summary>
    /// Browse catalog of cached franchises (no TMDB).
    /// </summary>
    public IReadOnlyList<MovieCollectionCacheStore.CollectionSnapshot> ListMovieCollectionCatalog(
        int limit = MovieCollectionCacheStore.BrowseCatalogLimit) =>
        _collectionCache.ListCatalog(limit);

    /// <summary>
    /// Cached franchise count with at least two library titles.
    /// </summary>
    public int MovieCollectionCatalogCount() => _collectionCache.CatalogCount();

    /// <summary>
    /// Cached TVDB franchise count with at least two library series.
    /// </summary>
    public int SeriesCollectionCatalogCount() => _seriesCollectionCache.CatalogCount();

    /// <summary>
    /// Resolves movie similar / recommendations to Jellyfin item ids (single-flight per item).
    /// </summary>
    public Task<IReadOnlyList<string>> ResolveMovieSimilarAsync(Guid itemId, CancellationToken cancellationToken) =>
        RunSingleFlightAsync(
            SimilarFlights,
            itemId,
            ct => ResolveMovieSimilarCoreAsync(itemId, ct),
            cancellationToken);

    /// <summary>
    /// TMDB franchise collection mapped to library movie ids (oldest first).
    /// </summary>
    public sealed record MovieCollectionResolveResult(string Title, IReadOnlyList<string> ItemIds);

    /// <summary>
    /// Resolves a movie collection on demand and caches it by TMDB collection id (single-flight).
    /// </summary>
    public Task<MovieCollectionResolveResult> ResolveMovieCollectionAsync(
        Guid itemId,
        CancellationToken cancellationToken) =>
        RunSingleFlightAsync(
            MovieCollectionFlights,
            itemId,
            ct => ResolveMovieCollectionCoreAsync(itemId, ct),
            cancellationToken);

    /// <summary>
    /// Resolves a TVDB official series list on demand and caches it (single-flight).
    /// </summary>
    public Task<MovieCollectionResolveResult> ResolveSeriesCollectionAsync(
        Guid itemId,
        CancellationToken cancellationToken) =>
        RunSingleFlightAsync(
            SeriesCollectionFlights,
            itemId,
            ct => ResolveSeriesCollectionCoreAsync(itemId, ct),
            cancellationToken);

    private async Task<IReadOnlyList<string>> ResolveMovieSimilarCoreAsync(
        Guid itemId,
        CancellationToken cancellationToken)
    {
        var apiKey = Plugin.Instance?.Configuration.TmdbApiKey?.Trim();
        if (string.IsNullOrWhiteSpace(apiKey))
        {
            return Array.Empty<string>();
        }

        var tmdbId = _matcher.GetMovieTmdbId(itemId);
        if (string.IsNullOrWhiteSpace(tmdbId))
        {
            return Array.Empty<string>();
        }

        var ranked = await _tmdb.GetMovieRecommendationsAndSimilarAsync(apiKey, tmdbId, cancellationToken)
            .ConfigureAwait(false);
        var index = _matcher.BuildIndex(includeMovies: true, includeSeries: false);
        var matched = LibraryTmdbMatcher.MatchRanked(ranked, index, SimilarLimit);
        var result = new List<string>(matched.Count);
        foreach (var id in matched)
        {
            if (id == itemId)
            {
                continue;
            }

            result.Add(id.ToString("D"));
        }

        return result;
    }

    private async Task<MovieCollectionResolveResult> ResolveMovieCollectionCoreAsync(
        Guid itemId,
        CancellationToken cancellationToken)
    {
        var cached = _collectionCache.TryGetByItemId(itemId, NegativeCacheTtl);
        if (cached is not null)
        {
            return new MovieCollectionResolveResult(cached.Title, cached.ItemIds);
        }

        var apiKey = Plugin.Instance?.Configuration.TmdbApiKey?.Trim();
        if (string.IsNullOrWhiteSpace(apiKey))
        {
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        var tmdbId = _matcher.GetMovieTmdbId(itemId);
        var index = _matcher.BuildIndex(includeMovies: true, includeSeries: false);
        return await ResolveMovieCollectionWithIndexAsync(
                itemId,
                tmdbId,
                apiKey,
                index,
                persistImmediately: true,
                cancellationToken)
            .ConfigureAwait(false);
    }

    private async Task<MovieCollectionResolveResult> ResolveSeriesCollectionCoreAsync(
        Guid itemId,
        CancellationToken cancellationToken)
    {
        var cached = _seriesCollectionCache.TryGetByItemId(itemId, NegativeCacheTtl);
        if (cached is not null)
        {
            return new MovieCollectionResolveResult(cached.Title, cached.ItemIds);
        }

        var apiKey = Plugin.Instance?.Configuration.TvdbApiKey?.Trim();
        if (string.IsNullOrWhiteSpace(apiKey))
        {
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        var tvdbId = await ResolveSeriesTvdbIdAsync(itemId, cancellationToken).ConfigureAwait(false);
        var index = _matcher.BuildTvdbSeriesIndex();
        var tmdbIndex = _matcher.BuildSeriesTmdbIndex();
        var imdbIndex = _matcher.BuildImdbSeriesIndex();
        return await ResolveSeriesCollectionWithIndexAsync(
                itemId,
                tvdbId,
                apiKey,
                index,
                tmdbIndex,
                imdbIndex,
                remoteCache: new Dictionary<int, TvdbHttpClient.SeriesRemoteIds>(),
                persistImmediately: true,
                cancellationToken)
            .ConfigureAwait(false);
    }

    private async Task<MovieCollectionResolveResult> ResolveMovieCollectionWithIndexAsync(
        Guid itemId,
        string? tmdbId,
        string apiKey,
        IReadOnlyDictionary<string, Guid> movieIndex,
        bool persistImmediately,
        CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(tmdbId))
        {
            // Missing provider id is not a durable "no collection" — skip negative cache.
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        TmdbHttpClient.MovieCollectionLookup lookup;
        try
        {
            lookup = await _tmdb.LookupMovieCollectionAsync(apiKey, tmdbId, cancellationToken)
                .ConfigureAwait(false);
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "FinStream movie collection TMDB lookup failed for {ItemId}", itemId);
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        if (lookup.Status == TmdbHttpClient.CollectionLookupStatus.TransientError)
        {
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        if (lookup.Status == TmdbHttpClient.CollectionLookupStatus.NoCollection ||
            lookup.Result is null ||
            lookup.Result.Parts.Count == 0)
        {
            _collectionCache.Set(itemId, collectionId: 0, title: string.Empty, itemIds: [], persistImmediately);
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        var collection = lookup.Result;
        var matched = LibraryTmdbMatcher.MatchRanked(collection.Parts, movieIndex, Math.Max(collection.Parts.Count, 2));
        var ids = new List<Guid>(matched);
        if (!ids.Contains(itemId))
        {
            ids.Add(itemId);
        }

        var sortedIds = SortCollectionMovies(ids);
        var dashed = sortedIds.Select(id => id.ToString("D")).ToList();
        if (dashed.Count < 2)
        {
            _collectionCache.Set(itemId, collectionId: 0, title: string.Empty, itemIds: [], persistImmediately);
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        var title = string.IsNullOrWhiteSpace(collection.Title) ? string.Empty : collection.Title.Trim();
        _collectionCache.Set(itemId, collection.CollectionId, title, dashed, persistImmediately);
        return new MovieCollectionResolveResult(title, dashed);
    }

    private async Task<MovieCollectionResolveResult> ResolveSeriesCollectionWithIndexAsync(
        Guid itemId,
        string? tvdbId,
        string apiKey,
        IReadOnlyDictionary<string, Guid> seriesIndex,
        IReadOnlyDictionary<string, Guid> tmdbIndex,
        IReadOnlyDictionary<string, Guid> imdbIndex,
        Dictionary<int, TvdbHttpClient.SeriesRemoteIds> remoteCache,
        bool persistImmediately,
        CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(tvdbId))
        {
            // Missing TVDB id — do not poison negative cache permanently.
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        if (!await _tvdb.TryLoginAsync(apiKey, cancellationToken).ConfigureAwait(false))
        {
            // Login failure is transient from the caller's perspective (creds/network).
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        IReadOnlyList<TvdbHttpClient.OfficialList> lists;
        try
        {
            lists = await _tvdb.GetOfficialListsForSeriesAsync(apiKey, tvdbId, cancellationToken)
                .ConfigureAwait(false);
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "FinStream series collection TVDB lookup failed for {ItemId}", itemId);
            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        TvdbHttpClient.OfficialList? best = null;
        List<Guid>? bestIds = null;
        var anyRemoteError = false;
        foreach (var list in lists)
        {
            var (ids, remoteError) = await MapOfficialListToLibraryAsync(
                    list,
                    itemId,
                    apiKey,
                    seriesIndex,
                    tmdbIndex,
                    imdbIndex,
                    remoteCache,
                    cancellationToken)
                .ConfigureAwait(false);
            anyRemoteError |= remoteError;

            if (ids.Count < 2)
            {
                continue;
            }

            if (bestIds is null ||
                ids.Count > bestIds.Count ||
                (ids.Count == bestIds.Count && list.SeriesIds.Count < (best?.SeriesIds.Count ?? int.MaxValue)))
            {
                best = list;
                bestIds = ids;
            }
        }

        if (best is null || bestIds is null || bestIds.Count < 2)
        {
            // Only cache durable "no franchise" when remote mapping did not fail partially.
            if (!anyRemoteError)
            {
                _seriesCollectionCache.Set(itemId, collectionId: 0, title: string.Empty, itemIds: [], persistImmediately);
            }

            return new MovieCollectionResolveResult(string.Empty, Array.Empty<string>());
        }

        var sortedIds = SortCollectionMovies(bestIds);
        var dashed = sortedIds.Select(id => id.ToString("D")).ToList();
        var title = string.IsNullOrWhiteSpace(best.Title) ? string.Empty : best.Title.Trim();

        // Partial remote-id map → return result but do not persist a positive that may grow later.
        if (!anyRemoteError)
        {
            _seriesCollectionCache.Set(itemId, best.ListId, title, dashed, persistImmediately);
        }

        return new MovieCollectionResolveResult(title, dashed);
    }

    private async Task<string?> ResolveSeriesTvdbIdAsync(Guid itemId, CancellationToken cancellationToken)
    {
        var tvdbId = _matcher.GetSeriesTvdbId(itemId);
        if (!string.IsNullOrWhiteSpace(tvdbId))
        {
            return tvdbId;
        }

        var tmdbId = _matcher.GetSeriesTmdbId(itemId);
        var tmdbKey = Plugin.Instance?.Configuration.TmdbApiKey?.Trim();
        if (string.IsNullOrWhiteSpace(tmdbId) || string.IsNullOrWhiteSpace(tmdbKey))
        {
            return null;
        }

        try
        {
            return await _tmdb.GetTvTvdbIdAsync(tmdbKey, tmdbId, cancellationToken).ConfigureAwait(false);
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "FinStream TMDB→TVDB lookup failed for {ItemId}", itemId);
            return null;
        }
    }

    private async Task<(List<Guid> Ids, bool HadRemoteError)> MapOfficialListToLibraryAsync(
        TvdbHttpClient.OfficialList list,
        Guid currentItemId,
        string apiKey,
        IReadOnlyDictionary<string, Guid> seriesIndex,
        IReadOnlyDictionary<string, Guid> tmdbIndex,
        IReadOnlyDictionary<string, Guid> imdbIndex,
        Dictionary<int, TvdbHttpClient.SeriesRemoteIds> remoteCache,
        CancellationToken cancellationToken)
    {
        var ids = new List<Guid>();
        var seen = new HashSet<Guid>();
        var hadRemoteError = false;
        foreach (var seriesTvdbId in list.SeriesIds)
        {
            if (seriesIndex.TryGetValue(seriesTvdbId.ToString(), out var guid) && seen.Add(guid))
            {
                ids.Add(guid);
                continue;
            }

            if (!remoteCache.TryGetValue(seriesTvdbId, out var remotes))
            {
                try
                {
                    remotes = await _tvdb.GetSeriesRemoteIdsAsync(apiKey, seriesTvdbId, cancellationToken)
                        .ConfigureAwait(false);
                }
                catch (Exception ex)
                {
                    _logger.LogWarning(ex, "FinStream TVDB remoteIds failed for series {TvdbId}", seriesTvdbId);
                    remotes = new TvdbHttpClient.SeriesRemoteIds(null, null);
                    hadRemoteError = true;
                }

                remoteCache[seriesTvdbId] = remotes;
            }

            if (!string.IsNullOrWhiteSpace(remotes.TmdbId) &&
                tmdbIndex.TryGetValue($"tv:{remotes.TmdbId}", out guid) &&
                seen.Add(guid))
            {
                ids.Add(guid);
                continue;
            }

            if (!string.IsNullOrWhiteSpace(remotes.ImdbId) &&
                imdbIndex.TryGetValue(remotes.ImdbId, out guid) &&
                seen.Add(guid))
            {
                ids.Add(guid);
            }
        }

        if (seen.Add(currentItemId))
        {
            ids.Add(currentItemId);
        }

        return (ids, hadRemoteError);
    }

    private static async Task<T> RunSingleFlightAsync<T>(
        ConcurrentDictionary<Guid, Task<T>> flights,
        Guid itemId,
        Func<CancellationToken, Task<T>> work,
        CancellationToken cancellationToken)
    {
        // Shared work ignores per-request cancellation so co-waiters are not cancelled by the first abort.
        var task = flights.GetOrAdd(itemId, _ => work(CancellationToken.None));
        try
        {
            return await task.WaitAsync(cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            flights.TryRemove(new KeyValuePair<Guid, Task<T>>(itemId, task));
        }
    }

    /// <summary>
    /// Walks <c>tv/popular</c> until Series Top 10 has <see cref="Top10Limit"/> library matches
    /// or <see cref="TmdbHttpClient.PopularTvMaxPages"/> is reached.
    /// </summary>
    private async Task<(IReadOnlyList<TmdbHttpClient.RankedEntry> Ranked, IReadOnlyList<Guid> Matched)> MatchPopularTvUntilLimitAsync(
        string apiKey,
        IReadOnlyDictionary<string, Guid> seriesIndex,
        CancellationToken cancellationToken)
    {
        var ranked = new List<TmdbHttpClient.RankedEntry>();
        IReadOnlyList<Guid> matched = Array.Empty<Guid>();
        for (var page = 1; page <= TmdbHttpClient.PopularTvMaxPages; page++)
        {
            var tvPage = await _tmdb.GetPopularTvPageAsync(apiKey, page, cancellationToken).ConfigureAwait(false);
            if (tvPage.UnfilteredCount == 0)
            {
                break;
            }

            ranked.AddRange(tvPage.Entries);
            matched = LibraryTmdbMatcher.MatchRanked(ranked, seriesIndex, Top10Limit);
            if (matched.Count >= Top10Limit)
            {
                break;
            }
        }

        return (ranked, matched);
    }

    private static IReadOnlyDictionary<string, Guid> FilterIndex(
        IReadOnlyDictionary<string, Guid> source,
        string prefix)
    {
        var filtered = new Dictionary<string, Guid>(StringComparer.OrdinalIgnoreCase);
        foreach (var (key, value) in source)
        {
            if (key.StartsWith(prefix, StringComparison.OrdinalIgnoreCase))
            {
                filtered[key] = value;
            }
        }

        return filtered;
    }

    private static string? TmdbIdFromMovieIndexKey(string key)
    {
        const string prefix = "movie:";
        if (!key.StartsWith(prefix, StringComparison.OrdinalIgnoreCase))
        {
            return null;
        }

        var id = key[prefix.Length..];
        return string.IsNullOrWhiteSpace(id) ? null : id;
    }

    private List<Guid> SortCollectionMovies(IReadOnlyList<Guid> ids)
    {
        return ids
            .Select(id => _libraryManager.GetItemById(id))
            .Where(item => item is not null)
            .OrderBy(item => item!.PremiereDate ?? DateTime.MaxValue)
            .ThenBy(item => item!.ProductionYear ?? int.MaxValue)
            .ThenBy(item => item!.Name, StringComparer.OrdinalIgnoreCase)
            .Select(item => item!.Id)
            .ToList();
    }

    private void WarnIfEmpty(string scope, int tmdbCount, int indexCount, int matchedCount)
    {
        if (matchedCount > 0)
        {
            return;
        }

        _logger.LogWarning(
            "FinStream Top10 scope={Scope} matched 0 items (tmdbEntries={Tmdb}, libraryIndex={Index}). " +
            "Check TMDB key, ProviderIds.Tmdb on library items, and Run Now after saving the key.",
            scope,
            tmdbCount,
            indexCount);
    }

    private static bool IsInBackoff()
    {
        lock (BackoffGate)
        {
            return LastFailedOrEmptyAttemptUtc is { } last &&
                   DateTime.UtcNow - last < RefreshBackoff;
        }
    }

    private static void MarkBackoff()
    {
        lock (BackoffGate)
        {
            LastFailedOrEmptyAttemptUtc = DateTime.UtcNow;
        }
    }

    private static void ClearBackoff()
    {
        lock (BackoffGate)
        {
            LastFailedOrEmptyAttemptUtc = null;
        }
    }
}
