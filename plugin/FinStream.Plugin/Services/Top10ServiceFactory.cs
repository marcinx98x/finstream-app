using System.Net.Http;
using MediaBrowser.Common.Configuration;
using MediaBrowser.Controller.Library;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Shared Top10 cache + refresh construction for HTTP and scheduled task.
/// No plugin DI — callers pass Jellyfin host services.
/// Process-wide singleton: one refresh service so SemaphoreSlim gates are effective.
/// </summary>
public static class Top10ServiceFactory
{
    private static readonly object CacheGate = new();
    private static Top10CacheStore? SharedCache;
    private static MovieCollectionCacheStore? SharedCollectionCache;
    private static MovieCollectionCacheStore? SharedSeriesCollectionCache;
    private static Top10RefreshService? SharedRefresh;

    /// <summary>
    /// Creates (or reuses) the process-wide cache and refresh service.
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
            SharedRefresh ??= new Top10RefreshService(
                new TmdbHttpClient(httpFactory, loggerFactory.CreateLogger<TmdbHttpClient>()),
                new TvdbHttpClient(httpFactory, loggerFactory.CreateLogger<TvdbHttpClient>()),
                new LibraryTmdbMatcher(library, loggerFactory.CreateLogger<LibraryTmdbMatcher>()),
                SharedCache,
                SharedCollectionCache,
                SharedSeriesCollectionCache,
                library,
                loggerFactory.CreateLogger<Top10RefreshService>());
            cache = SharedCache;
            refresh = SharedRefresh;
        }

        return true;
    }
}
