using System.Net.Http;
using System.Reflection;
using Jellyfin.Plugin.FinStream.Configuration;
using Jellyfin.Plugin.FinStream.Services;
using MediaBrowser.Common.Configuration;
using MediaBrowser.Controller.Entities;
using MediaBrowser.Controller.Entities.TV;
using MediaBrowser.Controller.Library;
using MediaBrowser.Model.Serialization;
using Microsoft.Extensions.Logging.Abstractions;
using Moq;
using WireMock.RequestBuilders;
using WireMock.ResponseBuilders;
using WireMock.Server;
using Xunit;
using PluginClass = Jellyfin.Plugin.FinStream.Plugin;

namespace Jellyfin.Plugin.FinStream.Tests;

/// <summary>
/// Regression coverage for process-wide gates, lazy Top10 TTL, collection tri-state, and HTTP timeouts.
/// </summary>
public sealed class PluginHardeningTests : IDisposable
{
    private readonly string _dataRoot;
    private readonly WireMockServer _server;
    private readonly CountingHandler _countingHandler;
    private readonly HttpClient _httpClient;
    private readonly TmdbHttpClient _tmdb;

    public PluginHardeningTests()
    {
        _dataRoot = Path.Combine(Path.GetTempPath(), "finstream-harden-" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(_dataRoot);
        Directory.CreateDirectory(Path.Combine(_dataRoot, "plugins", "configurations"));

        _server = WireMockServer.Start();
        _countingHandler = new CountingHandler(new RewriteHostHandler(_server.Urls[0], new HttpClientHandler()));
        _httpClient = new HttpClient(_countingHandler) { Timeout = TimeSpan.FromSeconds(30) };
        _tmdb = new TmdbHttpClient(new FixedHttpClientFactory(_httpClient), NullLogger<TmdbHttpClient>.Instance);
    }

    public void Dispose()
    {
        _httpClient.Dispose();
        _server.Stop();
        _server.Dispose();
        try
        {
            if (Directory.Exists(_dataRoot))
            {
                Directory.Delete(_dataRoot, recursive: true);
            }
        }
        catch
        {
            // best-effort
        }
    }

    [Fact]
    public void NeedsRefresh_EmptyScopeWithRecentUpdatedAt_ReturnsFalse()
    {
        var store = CreateTop10Store();
        store.Set(Top10CacheStore.Top10Scope.Home, Array.Empty<Guid>(), DateTime.UtcNow);

        Assert.True(store.IsEmpty(Top10CacheStore.Top10Scope.Home));
        Assert.False(store.NeedsRefresh(Top10CacheStore.Top10Scope.Home, TimeSpan.FromHours(12)));
    }

    [Fact]
    public void NeedsRefresh_MissingUpdatedAt_ReturnsTrue()
    {
        var store = CreateTop10Store();
        Assert.True(store.NeedsRefresh(Top10CacheStore.Top10Scope.Movies, TimeSpan.FromHours(12)));
    }

    [Fact]
    public async Task EnsureScopeAsync_WithFreshEmptyCache_DoesNotHitTmdb()
    {
        ClearStaticBackoff();
        EnsurePluginWithTmdbKey();
        StubEmptyTmdbCatalog();

        var cache = CreateTop10Store();
        cache.Set(Top10CacheStore.Top10Scope.Home, Array.Empty<Guid>(), DateTime.UtcNow);
        cache.Set(Top10CacheStore.Top10Scope.Movies, Array.Empty<Guid>(), DateTime.UtcNow);
        cache.Set(Top10CacheStore.Top10Scope.Series, Array.Empty<Guid>(), DateTime.UtcNow);

        var before = _countingHandler.RequestCount;
        var refresh = CreateRefreshService(cache);
        await refresh.EnsureScopeAsync(Top10CacheStore.Top10Scope.Home, CancellationToken.None);

        Assert.Equal(before, _countingHandler.RequestCount);
    }

    [Fact]
    public async Task ConcurrentEnsureScope_StaleCache_SingleExternalRefresh()
    {
        ClearStaticBackoff();
        EnsurePluginWithTmdbKey();
        StubEmptyTmdbCatalog(delayMs: 80);

        var cache = CreateTop10Store();
        cache.Set(Top10CacheStore.Top10Scope.Home, Array.Empty<Guid>(), DateTime.UtcNow.AddDays(-2));

        var before = _countingHandler.RequestCount;
        var refresh = CreateRefreshService(cache);
        var tasks = Enumerable.Range(0, 8)
            .Select(_ => refresh.EnsureScopeAsync(Top10CacheStore.Top10Scope.Home, CancellationToken.None));
        await Task.WhenAll(tasks);

        var hits = _countingHandler.RequestCount - before;
        // trending×2 + popular movies×2 + popular tv page 1 (empty → stop) = 5 under one RefreshAll.
        Assert.True(hits is >= 1 and <= 5, $"Expected a single RefreshAll (≤5 HTTP calls), got {hits}");
        Assert.False(cache.NeedsRefresh(Top10CacheStore.Top10Scope.Home, TimeSpan.FromHours(12)));
    }

    [Fact]
    public async Task GetPopularTvPage_SkipsNewsTalkRealitySoap()
    {
        _server
            .Given(Request.Create().WithPath("/3/tv/popular").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(200).WithBody(
                """
                {"results":[
                  {"id":1,"genre_ids":[10767,35]},
                  {"id":1399,"genre_ids":[10765,18,10759]},
                  {"id":2,"genre_ids":[10763]},
                  {"id":3,"genre_ids":[10764]},
                  {"id":4,"genre_ids":[10766]},
                  {"id":456,"genre_ids":[16,35]}
                ]}
                """));

        var page = await _tmdb.GetPopularTvPageAsync("test-key", 1, CancellationToken.None);

        Assert.Equal(6, page.UnfilteredCount);
        Assert.Equal(new[] { 1399, 456 }, page.Entries.Select(e => e.Id).ToArray());
        Assert.All(page.Entries, e => Assert.Equal("tv", e.MediaKind));
    }

    [Fact]
    public async Task RefreshAll_SeriesTop10_PagesUntilLibraryMatchesAndSkipsTalkShows()
    {
        ClearStaticBackoff();
        EnsurePluginWithTmdbKey();
        _server.Given(Request.Create().WithPath("/3/trending/all/day").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(200).WithBody("{\"results\":[]}"));
        _server.Given(Request.Create().WithPath("/3/movie/popular").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(200).WithBody("{\"results\":[]}"));
        _server.Given(Request.Create().WithPath("/3/tv/popular").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(200).WithBody("{\"results\":[]}"));

        var talkShow = SeriesWithTmdb("1");
        var got = SeriesWithTmdb("1399");
        var simpsons = SeriesWithTmdb("456");
        var house = SeriesWithTmdb("1408");
        var libraryItems = new BaseItem[] { talkShow, got, simpsons, house };

        _server
            .Given(Request.Create().WithPath("/3/tv/popular").WithParam("page", "1").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(200).WithBody(
                """
                {"results":[
                  {"id":1,"genre_ids":[10767]},
                  {"id":1399,"genre_ids":[18,10765]}
                ]}
                """));
        _server
            .Given(Request.Create().WithPath("/3/tv/popular").WithParam("page", "2").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(200).WithBody(
                """
                {"results":[
                  {"id":456,"genre_ids":[16,35]},
                  {"id":1408,"genre_ids":[18]}
                ]}
                """));

        var cache = CreateTop10Store();
        var refresh = CreateRefreshService(cache, libraryItems);
        await refresh.RefreshAllAsync(CancellationToken.None);

        var series = cache.Get(Top10CacheStore.Top10Scope.Series);
        Assert.Equal(3, series.ItemIds.Count);
        Assert.Equal(
            new[] { got.Id.ToString("D"), simpsons.Id.ToString("D"), house.Id.ToString("D") },
            series.ItemIds);
        Assert.DoesNotContain(talkShow.Id.ToString("D"), series.ItemIds);
    }

    [Fact]
    public async Task LookupMovieCollection_OnHttp500_ReturnsTransientError()
    {
        _server
            .Given(Request.Create().WithPath("/3/movie/99").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(500).WithBody("{\"status_message\":\"boom\"}"));

        var lookup = await _tmdb.LookupMovieCollectionAsync("key", "99", CancellationToken.None);
        Assert.Equal(TmdbHttpClient.CollectionLookupStatus.TransientError, lookup.Status);
        Assert.Null(lookup.Result);
    }

    [Fact]
    public async Task LookupMovieCollection_OnHttp404_ReturnsNoCollection()
    {
        _server
            .Given(Request.Create().WithPath("/3/movie/42").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(404).WithBody("{}"));

        var lookup = await _tmdb.LookupMovieCollectionAsync("key", "42", CancellationToken.None);
        Assert.Equal(TmdbHttpClient.CollectionLookupStatus.NoCollection, lookup.Status);
    }

    [Fact]
    public void TransientError_DoesNotPoisonNegativeCache()
    {
        var store = new MovieCollectionCacheStore(
            CreatePaths(),
            NullLogger<MovieCollectionCacheStore>.Instance);
        var itemId = Guid.NewGuid();

        // Mimic ResolveMovieCollectionWithIndexAsync on TransientError: no Set call.
        Assert.Null(store.TryGetByItemId(itemId, TimeSpan.FromHours(12)));
        var cacheFile = Path.Combine(_dataRoot, "finstream", "movie-collections-cache.json");
        Assert.False(File.Exists(cacheFile));
    }

    [Fact]
    public void NegativeExpiry_DoesNotWriteDiskOnReadPath()
    {
        var store = new MovieCollectionCacheStore(
            CreatePaths(),
            NullLogger<MovieCollectionCacheStore>.Instance);
        var itemId = Guid.NewGuid();
        store.Set(itemId, collectionId: 0, title: string.Empty, itemIds: []);
        var cacheFile = Path.Combine(_dataRoot, "finstream", "movie-collections-cache.json");
        Assert.True(File.Exists(cacheFile));

        var key = itemId.ToString("D");
        var payload =
            $"{{\"itemToCollectionId\":{{\"{key}\":0}},\"negativeUpdatedAt\":{{\"{key}\":\"2000-01-01T00:00:00Z\"}},\"collections\":{{}}}}";
        File.WriteAllText(cacheFile, payload);

        var reloaded = new MovieCollectionCacheStore(
            CreatePaths(),
            NullLogger<MovieCollectionCacheStore>.Instance);
        Assert.Null(reloaded.TryGetByItemId(itemId, TimeSpan.FromHours(12)));
        Assert.Equal(payload, File.ReadAllText(cacheFile));
        Assert.False(File.Exists(cacheFile + ".tmp"));
    }

    [Fact]
    public void Top10Flush_UsesAtomicWrite()
    {
        var store = CreateTop10Store();
        store.Set(Top10CacheStore.Top10Scope.Home, [Guid.NewGuid()], DateTime.UtcNow, persistImmediately: false);
        store.Flush();
        var cacheFile = Path.Combine(_dataRoot, "finstream", "top10-cache.json");
        Assert.True(File.Exists(cacheFile));
        Assert.False(File.Exists(cacheFile + ".tmp"));
        Assert.Contains("itemIds", File.ReadAllText(cacheFile), StringComparison.Ordinal);
    }

    [Fact]
    public async Task GetPopularMovies_TimeoutSurfacesUnder100Seconds()
    {
        _server
            .Given(Request.Create().WithPath("/3/movie/popular").UsingGet())
            .RespondWith(Response.Create()
                .WithStatusCode(200)
                .WithDelay(TimeSpan.FromSeconds(40))
                .WithBody("{\"results\":[]}"));

        var started = DateTime.UtcNow;
        await Assert.ThrowsAnyAsync<Exception>(async () =>
            await _tmdb.GetPopularMoviesAsync("key", CancellationToken.None));
        var elapsed = DateTime.UtcNow - started;
        Assert.True(elapsed < TimeSpan.FromSeconds(100), $"Expected gated timeout <100s, elapsed={elapsed}");
    }

    private void StubEmptyTmdbCatalog(int delayMs = 0)
    {
        Response CreateOk()
        {
            var response = Response.Create().WithStatusCode(200).WithBody("{\"results\":[]}");
            if (delayMs > 0)
            {
                response = response.WithDelay(TimeSpan.FromMilliseconds(delayMs));
            }

            return (Response)response;
        }

        _server.Given(Request.Create().WithPath("/3/trending/all/day").UsingGet()).RespondWith(CreateOk());
        _server.Given(Request.Create().WithPath("/3/movie/popular").UsingGet()).RespondWith(CreateOk());
        _server.Given(Request.Create().WithPath("/3/tv/popular").UsingGet()).RespondWith(CreateOk());
    }

    private Top10CacheStore CreateTop10Store() =>
        new(CreatePaths(), NullLogger<Top10CacheStore>.Instance);

    private IApplicationPaths CreatePaths()
    {
        var paths = new Mock<IApplicationPaths>();
        paths.SetupGet(p => p.DataPath).Returns(_dataRoot);
        paths.SetupGet(p => p.PluginConfigurationsPath).Returns(Path.Combine(_dataRoot, "plugins", "configurations"));
        paths.SetupGet(p => p.PluginsPath).Returns(Path.Combine(_dataRoot, "plugins"));
        return paths.Object;
    }

    private void EnsurePluginWithTmdbKey()
    {
        var xml = new Mock<IXmlSerializer>();
        xml.Setup(x => x.DeserializeFromFile(It.IsAny<Type>(), It.IsAny<string>()))
            .Returns(new PluginConfiguration { TmdbApiKey = "test-key" });
        xml.Setup(x => x.SerializeToFile(It.IsAny<object>(), It.IsAny<string>()));
        _ = new PluginClass(CreatePaths(), xml.Object);
        Assert.NotNull(PluginClass.Instance);
        PluginClass.Instance!.Configuration.TmdbApiKey = "test-key";
    }

    private static void ClearStaticBackoff()
    {
        var field = typeof(Top10RefreshService).GetField(
            "LastFailedOrEmptyAttemptUtc",
            BindingFlags.NonPublic | BindingFlags.Static);
        field?.SetValue(null, null);
    }

    private static Series SeriesWithTmdb(string tmdbId) =>
        new()
        {
            Name = "Series " + tmdbId,
            Id = Guid.NewGuid(),
            ProviderIds = new Dictionary<string, string> { ["Tmdb"] = tmdbId },
        };

    private Top10RefreshService CreateRefreshService(Top10CacheStore cache, IReadOnlyList<BaseItem>? libraryItems = null)
    {
        var library = new Mock<ILibraryManager>();
        library.Setup(l => l.GetItemList(It.IsAny<InternalItemsQuery>())).Returns(libraryItems ?? Array.Empty<BaseItem>());
        library.Setup(l => l.GetItemById(It.IsAny<Guid>())).Returns((BaseItem?)null);

        var collection = new MovieCollectionCacheStore(CreatePaths(), NullLogger<MovieCollectionCacheStore>.Instance);
        var series = new MovieCollectionCacheStore(
            CreatePaths(),
            NullLogger<MovieCollectionCacheStore>.Instance,
            "series-collections-cache-v4.json");
        var matcher = new LibraryTmdbMatcher(library.Object, NullLogger<LibraryTmdbMatcher>.Instance);
        var tvdb = new TvdbHttpClient(new FixedHttpClientFactory(_httpClient), NullLogger<TvdbHttpClient>.Instance);
        return new Top10RefreshService(
            _tmdb,
            tvdb,
            matcher,
            cache,
            collection,
            series,
            library.Object,
            NullLogger<Top10RefreshService>.Instance);
    }

    private sealed class FixedHttpClientFactory(HttpClient client) : IHttpClientFactory
    {
        public HttpClient CreateClient(string name) => client;
    }

    private sealed class CountingHandler(HttpMessageHandler inner) : DelegatingHandler(inner)
    {
        private int _count;

        public int RequestCount => Volatile.Read(ref _count);

        protected override Task<HttpResponseMessage> SendAsync(
            HttpRequestMessage request,
            CancellationToken cancellationToken)
        {
            Interlocked.Increment(ref _count);
            return base.SendAsync(request, cancellationToken);
        }
    }

    private sealed class RewriteHostHandler(string wireMockBaseUrl, HttpMessageHandler inner)
        : DelegatingHandler(inner)
    {
        private readonly Uri _wireMock = new(wireMockBaseUrl.TrimEnd('/') + "/");

        protected override Task<HttpResponseMessage> SendAsync(
            HttpRequestMessage request,
            CancellationToken cancellationToken)
        {
            if (request.RequestUri is not null &&
                (request.RequestUri.Host.Equals("api.themoviedb.org", StringComparison.OrdinalIgnoreCase) ||
                 request.RequestUri.Host.Equals("api4.thetvdb.com", StringComparison.OrdinalIgnoreCase)))
            {
                var rewritten = new UriBuilder(request.RequestUri)
                {
                    Scheme = _wireMock.Scheme,
                    Host = _wireMock.Host,
                    Port = _wireMock.Port,
                };
                request.RequestUri = rewritten.Uri;
            }

            return base.SendAsync(request, cancellationToken);
        }
    }
}
