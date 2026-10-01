using System.Net.Http;
using MediaBrowser.Common.Configuration;
using MediaBrowser.Controller.Library;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Shared Top10 cache + refresh construction for HTTP and scheduled task.
/// No plugin DI — callers pass Jellyfin host services.
/// </summary>
public static class Top10ServiceFactory
{
    private static readonly object CacheGate = new();
    private static Top10CacheStore? SharedCache;
    private static MovieCollectionCacheStore? SharedCollectionCache;
    private static MovieCollectionCacheStore? SharedSeriesCollectionCache;

    /// <summary>
    /// Creates (or reuses) the process-wide cache and a fresh refresh service.
    /// </summary>
    public static bool TryCreate(
        IApplicationPaths? paths,
        ILibraryManager? library,
        IHttpClientFactory? httpFactory,
        ILoggerFactory? loggerFactory,
        out Top10CacheStore cache,
        out Top10RefreshService refresh,
        out ILogger logger)
    {
        cache = null!;
        refresh = null!;
        logger = null!;

        if (paths is null || library is null || httpFactory is null || loggerFactory is null)
        {
            return false;
        }

        logger = loggerFactory.CreateLogger("Jellyfin.Plugin.FinStream.Top10");
        MovieCollectionCacheStore collectionCache;
        MovieCollectionCacheStore seriesCollectionCache;
        lock (CacheGate)
        {
            SharedCache ??= new Top10CacheStore(paths, loggerFactory.CreateLogger<Top10CacheStore>());
            SharedCollectionCache ??= new MovieCollectionCacheStore(
                paths,
                loggerFactory.CreateLogger<MovieCollectionCacheStore>());
            SharedSeriesCollectionCache ??= new MovieCollectionCacheStore(
                paths,
                loggerFactory.CreateLogger<MovieCollectionCacheStore>(),
                "series-collections-cache-v4.json");
            cache = SharedCache;
            collectionCache = SharedCollectionCache;
            seriesCollectionCache = SharedSeriesCollectionCache;
        }

        var tmdb = new TmdbHttpClient(httpFactory, loggerFactory.CreateLogger<TmdbHttpClient>());
        var tvdb = new TvdbHttpClient(httpFactory, loggerFactory.CreateLogger<TvdbHttpClient>());
        var matcher = new LibraryTmdbMatcher(library, loggerFactory.CreateLogger<LibraryTmdbMatcher>());
        refresh = new Top10RefreshService(
            tmdb,
            tvdb,
            matcher,
            cache,
            collectionCache,
            seriesCollectionCache,
            library,
            loggerFactory.CreateLogger<Top10RefreshService>());
        return true;
    }
}
