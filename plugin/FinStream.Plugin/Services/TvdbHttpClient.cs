using System;
using System.Collections.Generic;
using System.Linq;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json.Serialization;
using System.Threading;
using System.Threading.Tasks;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// TheTVDB v4 client for official franchise lists (series universes).
/// </summary>
public sealed class TvdbHttpClient
{
    private const string BaseUrl = "https://api4.thetvdb.com/v4";

    private readonly IHttpClientFactory _httpClientFactory;
    private readonly ILogger<TvdbHttpClient> _logger;
    private readonly SemaphoreSlim _tokenGate = new(1, 1);
    private string? _token;
    private string? _tokenCredentials;
    private string? _failedCredentials;
    private bool _loggedLoginFailure;

    /// <summary>
    /// Initializes a new instance of the <see cref="TvdbHttpClient"/> class.
    /// </summary>
    public TvdbHttpClient(IHttpClientFactory httpClientFactory, ILogger<TvdbHttpClient> logger)
    {
        _httpClientFactory = httpClientFactory;
        _logger = logger;
    }

    /// <summary>
    /// Official TVDB list mapped to member series ids.
    /// </summary>
    public sealed record OfficialList(int ListId, string Title, IReadOnlyList<int> SeriesIds);

    /// <summary>
    /// Cross-provider ids for a TVDB series (used when Jellyfin has TMDB/IMDB but no Tvdb).
    /// </summary>
    public sealed record SeriesRemoteIds(string? TmdbId, string? ImdbId);

    /// <summary>
    /// Official franchise lists attached to a series.
    /// Official flag is taken from list extended — series stubs often omit isOfficial.
    /// </summary>
    public async Task<IReadOnlyList<OfficialList>> GetOfficialListsForSeriesAsync(
        string apiKey,
        string tvdbSeriesId,
        CancellationToken cancellationToken)
    {
        var series = await GetSeriesExtendedAsync(apiKey, tvdbSeriesId, cancellationToken).ConfigureAwait(false);
        var stubs = (series?.Lists ?? [])
            .Where(list => list.Id > 0)
            .GroupBy(list => list.Id)
            .Select(group => group.First())
            .ToList();
        if (stubs.Count == 0)
        {
            return [];
        }

        var results = new List<OfficialList>(stubs.Count);
        foreach (var list in stubs)
        {
            var extended = await GetListExtendedAsync(apiKey, list.Id, cancellationToken).ConfigureAwait(false);
            if (extended is null || !extended.IsOfficial)
            {
                continue;
            }

            var seriesIds = (extended.Entities ?? [])
                .Select(entity => entity.ResolvedSeriesId)
                .Where(id => id > 0)
                .Distinct()
                .ToList();
            var title = string.IsNullOrWhiteSpace(extended.Name) ? list.Name : extended.Name;
            results.Add(new OfficialList(list.Id, title ?? string.Empty, seriesIds));
        }

        return results;
    }

    /// <summary>
    /// TMDB / IMDB ids for a TVDB series, used to match library items without ProviderIds.Tvdb.
    /// </summary>
    public async Task<SeriesRemoteIds> GetSeriesRemoteIdsAsync(
        string apiKey,
        int tvdbSeriesId,
        CancellationToken cancellationToken)
    {
        if (tvdbSeriesId <= 0)
        {
            return new SeriesRemoteIds(null, null);
        }

        var payload = await GetAsync<TvdbData<TvdbSeriesBase>>(
                apiKey,
                $"/series/{tvdbSeriesId}/extended?short=true",
                cancellationToken)
            .ConfigureAwait(false);
        var remotes = payload?.Data?.RemoteIds ?? [];
        string? tmdbId = null;
        string? imdbId = null;
        foreach (var remote in remotes)
        {
            if (string.IsNullOrWhiteSpace(remote.Id))
            {
                continue;
            }

            var source = remote.SourceName ?? string.Empty;
            if (tmdbId is null &&
                (source.Contains("themoviedb", StringComparison.OrdinalIgnoreCase) ||
                 source.Contains("tmdb", StringComparison.OrdinalIgnoreCase)))
            {
                tmdbId = remote.Id.Trim();
            }
            else if (imdbId is null &&
                     (source.Contains("imdb", StringComparison.OrdinalIgnoreCase) ||
                      remote.Id.StartsWith("tt", StringComparison.OrdinalIgnoreCase)))
            {
                imdbId = remote.Id.Trim();
            }
        }

        return new SeriesRemoteIds(tmdbId, imdbId);
    }

    private async Task<TvdbSeriesExtended?> GetSeriesExtendedAsync(
        string apiKey,
        string tvdbSeriesId,
        CancellationToken cancellationToken)
    {
        var payload = await GetAsync<TvdbData<TvdbSeriesExtended>>(
                apiKey,
                $"/series/{Uri.EscapeDataString(tvdbSeriesId)}/extended",
                cancellationToken)
            .ConfigureAwait(false);
        return payload?.Data;
    }

    private async Task<TvdbListExtended?> GetListExtendedAsync(
        string apiKey,
        int listId,
        CancellationToken cancellationToken)
    {
        var payload = await GetAsync<TvdbData<TvdbListExtended>>(
                apiKey,
                $"/lists/{listId}/extended",
                cancellationToken)
            .ConfigureAwait(false);
        return payload?.Data;
    }

    /// <summary>
    /// Logs in once. False when TVDB rejects the key/PIN; does not retry the same credentials.
    /// </summary>
    public async Task<bool> TryLoginAsync(string apiKey, CancellationToken cancellationToken)
    {
        var token = await EnsureTokenAsync(apiKey, cancellationToken).ConfigureAwait(false);
        return !string.IsNullOrWhiteSpace(token);
    }

    private async Task<T?> GetAsync<T>(string apiKey, string path, CancellationToken cancellationToken)
    {
        var token = await EnsureTokenAsync(apiKey, cancellationToken).ConfigureAwait(false);
        if (string.IsNullOrWhiteSpace(token))
        {
            return default;
        }

        var client = _httpClientFactory.CreateClient(nameof(TvdbHttpClient));
        using var request = new HttpRequestMessage(HttpMethod.Get, $"{BaseUrl}{path}");
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
        using var response = await client.SendAsync(request, cancellationToken).ConfigureAwait(false);
        if (!response.IsSuccessStatusCode)
        {
            _logger.LogWarning(
                "TVDB request failed: {StatusCode} path={Path}",
                (int)response.StatusCode,
                path);
            return default;
        }

        return await response.Content.ReadFromJsonAsync<T>(cancellationToken: cancellationToken)
            .ConfigureAwait(false);
    }

    private async Task<string?> EnsureTokenAsync(string apiKey, CancellationToken cancellationToken)
    {
        var pin = Plugin.Instance?.Configuration.TvdbPin?.Trim();
        if (string.IsNullOrWhiteSpace(pin))
        {
            pin = null;
        }

        var credentials = CredentialsKey(apiKey, pin);
        if (!string.IsNullOrWhiteSpace(_token) &&
            string.Equals(_tokenCredentials, credentials, StringComparison.Ordinal))
        {
            return _token;
        }

        if (string.Equals(_failedCredentials, credentials, StringComparison.Ordinal))
        {
            return null;
        }

        await _tokenGate.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            if (!string.IsNullOrWhiteSpace(_token) &&
                string.Equals(_tokenCredentials, credentials, StringComparison.Ordinal))
            {
                return _token;
            }

            if (string.Equals(_failedCredentials, credentials, StringComparison.Ordinal))
            {
                return null;
            }

            var client = _httpClientFactory.CreateClient(nameof(TvdbHttpClient));
            using var response = await client.PostAsJsonAsync(
                    $"{BaseUrl}/login",
                    new TvdbLoginRequest { ApiKey = apiKey, Pin = pin },
                    cancellationToken)
                .ConfigureAwait(false);
            if (!response.IsSuccessStatusCode)
            {
                var body = await response.Content.ReadAsStringAsync(cancellationToken).ConfigureAwait(false);
                if (!_loggedLoginFailure)
                {
                    _loggedLoginFailure = true;
                    _logger.LogWarning(
                        "TVDB login failed: {StatusCode} body={Body}",
                        (int)response.StatusCode,
                        Truncate(body, 300));
                }

                _failedCredentials = credentials;
                _token = null;
                _tokenCredentials = null;
                return null;
            }

            var payload = await response.Content
                .ReadFromJsonAsync<TvdbData<TvdbLoginData>>(cancellationToken: cancellationToken)
                .ConfigureAwait(false);
            var token = payload?.Data?.Token;
            if (string.IsNullOrWhiteSpace(token))
            {
                _logger.LogWarning("TVDB login returned an empty token");
                _failedCredentials = credentials;
                return null;
            }

            _token = token;
            _tokenCredentials = credentials;
            _failedCredentials = null;
            _loggedLoginFailure = false;
            return _token;
        }
        finally
        {
            _tokenGate.Release();
        }
    }

    private static string CredentialsKey(string apiKey, string? pin) =>
        apiKey + "\n" + (pin ?? string.Empty);

    private static string Truncate(string? value, int max)
    {
        if (string.IsNullOrEmpty(value) || value.Length <= max)
        {
            return value ?? string.Empty;
        }

        return value[..max];
    }

    private sealed class TvdbLoginRequest
    {
        [JsonPropertyName("apikey")]
        public string ApiKey { get; set; } = string.Empty;

        [JsonPropertyName("pin")]
        [JsonIgnore(Condition = JsonIgnoreCondition.WhenWritingNull)]
        public string? Pin { get; set; }
    }

    private sealed class TvdbData<T>
    {
        [JsonPropertyName("data")]
        public T? Data { get; set; }
    }

    private sealed class TvdbLoginData
    {
        [JsonPropertyName("token")]
        public string? Token { get; set; }
    }

    private sealed class TvdbSeriesBase
    {
        [JsonPropertyName("id")]
        public int Id { get; set; }

        [JsonPropertyName("remoteIds")]
        public List<TvdbRemoteId> RemoteIds { get; set; } = [];
    }

    private sealed class TvdbRemoteId
    {
        [JsonPropertyName("id")]
        public string? Id { get; set; }

        [JsonPropertyName("sourceName")]
        public string? SourceName { get; set; }
    }

    private sealed class TvdbSeriesExtended
    {
        [JsonPropertyName("lists")]
        public List<TvdbListBase> Lists { get; set; } = [];
    }

    private sealed class TvdbListBase
    {
        [JsonPropertyName("id")]
        public int Id { get; set; }

        [JsonPropertyName("name")]
        public string Name { get; set; } = string.Empty;

        [JsonPropertyName("isOfficial")]
        public bool IsOfficial { get; set; }
    }

    private sealed class TvdbListExtended
    {
        [JsonPropertyName("id")]
        public int Id { get; set; }

        [JsonPropertyName("name")]
        public string Name { get; set; } = string.Empty;

        [JsonPropertyName("entities")]
        public List<TvdbEntity> Entities { get; set; } = [];

        [JsonPropertyName("isOfficial")]
        public bool IsOfficial { get; set; }
    }

    private sealed class TvdbEntity
    {
        [JsonPropertyName("seriesId")]
        public int SeriesId { get; set; }

        [JsonPropertyName("movieId")]
        public int MovieId { get; set; }

        [JsonPropertyName("id")]
        public int Id { get; set; }

        [JsonPropertyName("type")]
        public string? Type { get; set; }

        public int ResolvedSeriesId
        {
            get
            {
                if (SeriesId > 0)
                {
                    return SeriesId;
                }

                if (!string.IsNullOrWhiteSpace(Type) &&
                    Type.Contains("series", StringComparison.OrdinalIgnoreCase) &&
                    Id > 0)
                {
                    return Id;
                }

                return 0;
            }
        }
    }
}
