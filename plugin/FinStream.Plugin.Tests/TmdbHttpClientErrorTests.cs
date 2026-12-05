using System.Net;
using Jellyfin.Plugin.FinStream.Services;
using Microsoft.Extensions.Logging.Abstractions;
using WireMock.RequestBuilders;
using WireMock.ResponseBuilders;
using WireMock.Server;
using Xunit;

namespace Jellyfin.Plugin.FinStream.Tests;

/// <summary>
/// External TMDB failures must surface as exceptions/empty results — not hang the process forever.
/// Uses a redirecting handler so production BaseUrl stays unchanged.
/// </summary>
public sealed class TmdbHttpClientErrorTests : IDisposable
{
    private readonly WireMockServer _server;
    private readonly HttpClient _httpClient;
    private readonly TmdbHttpClient _tmdb;

    public TmdbHttpClientErrorTests()
    {
        _server = WireMockServer.Start();
        var handler = new RewriteHostHandler(_server.Urls[0], new HttpClientHandler());
        _httpClient = new HttpClient(handler)
        {
            Timeout = TimeSpan.FromSeconds(3),
        };
        var factory = new FixedHttpClientFactory(_httpClient);
        _tmdb = new TmdbHttpClient(factory, NullLogger<TmdbHttpClient>.Instance);
    }

    public void Dispose()
    {
        _httpClient.Dispose();
        _server.Stop();
        _server.Dispose();
    }

    [Fact]
    public async Task GetPopularMovies_OnHttp500_ThrowsAndDoesNotHang()
    {
        _server
            .Given(Request.Create().WithPath("/3/movie/popular").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(500).WithBody("{\"status_message\":\"fail\"}"));

        var started = DateTime.UtcNow;
        await Assert.ThrowsAnyAsync<Exception>(async () =>
            await _tmdb.GetPopularMoviesAsync("test-key", CancellationToken.None));
        Assert.True(DateTime.UtcNow - started < TimeSpan.FromSeconds(15));
    }

    [Fact]
    public async Task GetMovieCollection_OnHttp404_ReturnsNull()
    {
        _server
            .Given(Request.Create().WithPath("/3/movie/42").UsingGet())
            .RespondWith(Response.Create().WithStatusCode(404).WithBody("{}"));

        var result = await _tmdb.GetMovieCollectionAsync("test-key", "42", CancellationToken.None);
        Assert.Null(result);
    }

    [Fact]
    public async Task GetPopularMovies_OnSlowUpstream_HonorsHttpClientTimeout()
    {
        _server
            .Given(Request.Create().WithPath("/3/movie/popular").UsingGet())
            .RespondWith(Response.Create()
                .WithStatusCode(200)
                .WithDelay(TimeSpan.FromSeconds(30))
                .WithBody("{\"results\":[]}"));

        var started = DateTime.UtcNow;
        await Assert.ThrowsAnyAsync<Exception>(async () =>
            await _tmdb.GetPopularMoviesAsync("test-key", CancellationToken.None));
        var elapsed = DateTime.UtcNow - started;
        Assert.True(elapsed < TimeSpan.FromSeconds(20), $"Expected timeout, elapsed={elapsed}");
    }

    private sealed class FixedHttpClientFactory(HttpClient client) : IHttpClientFactory
    {
        public HttpClient CreateClient(string name) => client;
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
                request.RequestUri.Host.Equals("api.themoviedb.org", StringComparison.OrdinalIgnoreCase))
            {
                var rewritten = new UriBuilder(request.RequestUri)
                {
                    Scheme = _wireMock.Scheme,
                    Host = _wireMock.Host,
                    Port = _wireMock.Port,
                };
                // Production path is /3/...; WireMock base has no /3 prefix in host rewrite.
                request.RequestUri = rewritten.Uri;
            }

            return base.SendAsync(request, cancellationToken);
        }
    }
}
