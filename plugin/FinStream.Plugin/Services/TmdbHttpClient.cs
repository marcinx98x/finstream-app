using System;
using System.Collections.Generic;
using System.Linq;
using System.Net;
using System.Net.Http;
using System.Net.Http.Json;
using System.Text.Json.Serialization;
using System.Threading;
using System.Threading.Tasks;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Minimal TMDB API client used by the FinStream plugin (server-side only).
/// Mirrors FinStream Kotlin <c>TmdbApiClient</c> endpoints/params.
/// </summary>
public sealed class TmdbHttpClient
{
    private const string BaseUrl = "https://api.themoviedb.org/3";
    private const string PolishLanguage = "pl-PL";
    private const string PolandRegion = "PL";

    private readonly IHttpClientFactory _httpClientFactory;
    private readonly ILogger<TmdbHttpClient> _logger;

    /// <summary>
    /// Initializes a new instance of the <see cref="TmdbHttpClient"/> class.
    /// </summary>
    public TmdbHttpClient(IHttpClientFactory httpClientFactory, ILogger<TmdbHttpClient> logger)
    {
        _httpClientFactory = httpClientFactory;
        _logger = logger;
    }

    /// <summary>
    /// Ranked TMDB entry (movie or TV).
    /// </summary>
    public readonly record struct RankedEntry(int Id, string MediaKind);

    /// <summary>
    /// Outcome of a collection lookup (tri-state).
    /// </summary>
    public enum CollectionLookupStatus
    {
        Found,
        NoCollection,
        TransientError,
    }

    /// <summary>
    /// Tri-state movie collection lookup result.
    /// </summary>
    public sealed record MovieCollectionLookup(
        CollectionLookupStatus Status,
        MovieCollectionResult? Result);

    /// <summary>
    /// Fetches trending all/day (pages 1–2).
    /// </summary>
    public async Task<IReadOnlyList<RankedEntry>> GetTrendingAllDayAsync(string apiKey, CancellationToken cancellationToken)
    {
        var results = new List<RankedEntry>();
        for (var page = 1; page <= 2; page++)
        {
            var pageResults = await GetPagedAsync(
                $"trending/all/day?api_key={Uri.EscapeDataString(apiKey)}&language={PolishLanguage}&page={page}",
                requireMediaType: true,
                cancellationToken).ConfigureAwait(false);
            results.AddRange(pageResults);
        }

        return results;
    }

    /// <summary>
    /// Fetches popular movies for PL (pages 1–2).
    /// </summary>
    public async Task<IReadOnlyList<RankedEntry>> GetPopularMoviesAsync(string apiKey, CancellationToken cancellationToken)
    {
        var results = new List<RankedEntry>();
        for (var page = 1; page <= 2; page++)
        {
            var pageResults = await GetPagedAsync(
                $"movie/popular?api_key={Uri.EscapeDataString(apiKey)}&region={PolandRegion}&language={PolishLanguage}&page={page}",
                requireMediaType: false,
                defaultKind: "movie",
                cancellationToken: cancellationToken).ConfigureAwait(false);
            results.AddRange(pageResults);
        }

        return results;
    }

    /// <summary>
    /// Fetches popular TV for PL (pages 1–2).
    /// </summary>
    public async Task<IReadOnlyList<RankedEntry>> GetPopularTvAsync(string apiKey, CancellationToken cancellationToken)
    {
        var results = new List<RankedEntry>();
        for (var page = 1; page <= 2; page++)
        {
            var pageResults = await GetPagedAsync(
                $"tv/popular?api_key={Uri.EscapeDataString(apiKey)}&region={PolandRegion}&language={PolishLanguage}&page={page}",
                requireMediaType: false,
                defaultKind: "tv",
                cancellationToken: cancellationToken).ConfigureAwait(false);
            results.AddRange(pageResults);
        }

        return results;
    }

    /// <summary>
    /// Fetches movie recommendations + similar and merges them (deduped).
    /// </summary>
    public async Task<IReadOnlyList<RankedEntry>> GetMovieRecommendationsAndSimilarAsync(
        string apiKey,
        string tmdbMovieId,
        CancellationToken cancellationToken)
    {
        var recommendations = await GetPagedAsync(
            $"movie/{Uri.EscapeDataString(tmdbMovieId)}/recommendations?api_key={Uri.EscapeDataString(apiKey)}&language={PolishLanguage}&page=1",
            requireMediaType: false,
            defaultKind: "movie",
            cancellationToken: cancellationToken).ConfigureAwait(false);
        var similar = await GetPagedAsync(
            $"movie/{Uri.EscapeDataString(tmdbMovieId)}/similar?api_key={Uri.EscapeDataString(apiKey)}&language={PolishLanguage}&page=1",
            requireMediaType: false,
            defaultKind: "movie",
            cancellationToken: cancellationToken).ConfigureAwait(false);

        var seen = new HashSet<int>();
        var merged = new List<RankedEntry>();
        foreach (var entry in recommendations.Concat(similar))
        {
            if (seen.Add(entry.Id))
            {
                merged.Add(entry);
            }
        }

        return merged;
    }

    /// <summary>
    /// TMDB collection mapped to ranked movie parts (release order from TMDB, not library dates).
    /// </summary>
    public sealed record MovieCollectionResult(int CollectionId, string Title, IReadOnlyList<RankedEntry> Parts);

    /// <summary>
    /// Loads belongs_to_collection + collection parts for a TMDB movie id (tri-state).
    /// </summary>
    public async Task<MovieCollectionLookup> LookupMovieCollectionAsync(
        string apiKey,
        string tmdbMovieId,
        CancellationToken cancellationToken)
    {
        try
        {
            return await ExternalApiGate.RunAsync(
                    async ct =>
                    {
                        var client = _httpClientFactory.CreateClient(nameof(TmdbHttpClient));
                        var detailsUrl =
                            $"{BaseUrl}/movie/{Uri.EscapeDataString(tmdbMovieId)}?api_key={Uri.EscapeDataString(apiKey)}&language={PolishLanguage}";
                        using var detailsResponse = await client.GetAsync(detailsUrl, ct).ConfigureAwait(false);
                        if (ExternalApiGate.IsTransientStatus(detailsResponse.StatusCode))
                        {
                            throw new HttpRequestException(
                                $"Transient TMDB {(int)detailsResponse.StatusCode}",
                                null,
                                detailsResponse.StatusCode);
                        }

                        if (detailsResponse.StatusCode == HttpStatusCode.NotFound)
                        {
                            return new MovieCollectionLookup(CollectionLookupStatus.NoCollection, null);
                        }

                        if ((int)detailsResponse.StatusCode >= 500)
                        {
                            _logger.LogWarning(
                                "TMDB movie details failed: {StatusCode} movie={MovieId}",
                                (int)detailsResponse.StatusCode,
                                tmdbMovieId);
                            return new MovieCollectionLookup(CollectionLookupStatus.TransientError, null);
                        }

                        if (!detailsResponse.IsSuccessStatusCode)
                        {
                            _logger.LogWarning(
                                "TMDB movie details failed: {StatusCode} movie={MovieId}",
                                (int)detailsResponse.StatusCode,
                                tmdbMovieId);
                            // Other 4xx → treat as no collection.
                            return new MovieCollectionLookup(CollectionLookupStatus.NoCollection, null);
                        }

                        var details = await detailsResponse.Content
                            .ReadFromJsonAsync<TmdbMovieDetails>(cancellationToken: ct)
                            .ConfigureAwait(false);
                        var collectionRef = details?.BelongsToCollection;
                        if (collectionRef is null || collectionRef.Id <= 0)
                        {
                            return new MovieCollectionLookup(CollectionLookupStatus.NoCollection, null);
                        }

                        var collectionUrl =
                            $"{BaseUrl}/collection/{collectionRef.Id}?api_key={Uri.EscapeDataString(apiKey)}&language={PolishLanguage}";
                        using var collectionResponse = await client.GetAsync(collectionUrl, ct).ConfigureAwait(false);
                        if (ExternalApiGate.IsTransientStatus(collectionResponse.StatusCode))
                        {
                            throw new HttpRequestException(
                                $"Transient TMDB {(int)collectionResponse.StatusCode}",
                                null,
                                collectionResponse.StatusCode);
                        }

                        if (!collectionResponse.IsSuccessStatusCode)
                        {
                            _logger.LogWarning(
                                "TMDB collection failed: {StatusCode} collection={CollectionId}",
                                (int)collectionResponse.StatusCode,
                                collectionRef.Id);
                            // Collection fetch failures are not a durable "no collection".
                            return new MovieCollectionLookup(CollectionLookupStatus.TransientError, null);
                        }

                        var collection = await collectionResponse.Content
                            .ReadFromJsonAsync<TmdbCollectionDetails>(cancellationToken: ct)
                            .ConfigureAwait(false);
                        var title = collection?.Name;
                        if (string.IsNullOrWhiteSpace(title))
                        {
                            title = collectionRef.Name;
                        }

                        var parts = new List<RankedEntry>();
                        var seen = new HashSet<int>();
                        foreach (var part in collection?.Parts ?? [])
                        {
                            if (part.Id <= 0 || !seen.Add(part.Id))
                            {
                                continue;
                            }

                            parts.Add(new RankedEntry(part.Id, "movie"));
                        }

                        var result = new MovieCollectionResult(collectionRef.Id, title ?? string.Empty, parts);
                        return new MovieCollectionLookup(CollectionLookupStatus.Found, result);
                    },
                    cancellationToken)
                .ConfigureAwait(false);
        }
        catch (Exception ex) when (ex is not OperationCanceledException)
        {
            _logger.LogWarning(ex, "TMDB movie collection lookup failed movie={MovieId}", tmdbMovieId);
            return new MovieCollectionLookup(CollectionLookupStatus.TransientError, null);
        }
    }

    /// <summary>
    /// Loads belongs_to_collection + collection parts. Null when none (compat wrapper).
    /// </summary>
    public async Task<MovieCollectionResult?> GetMovieCollectionAsync(
        string apiKey,
        string tmdbMovieId,
        CancellationToken cancellationToken)
    {
        var lookup = await LookupMovieCollectionAsync(apiKey, tmdbMovieId, cancellationToken).ConfigureAwait(false);
        return lookup.Status == CollectionLookupStatus.Found ? lookup.Result : null;
    }

    /// <summary>
    /// TVDB id from TMDB TV external_ids. Null when missing.
    /// </summary>
    public async Task<string?> GetTvTvdbIdAsync(
        string apiKey,
        string tmdbTvId,
        CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(tmdbTvId))
        {
            return null;
        }

        try
        {
            return await ExternalApiGate.RunAsync(
                    async ct =>
                    {
                        var client = _httpClientFactory.CreateClient(nameof(TmdbHttpClient));
                        var url =
                            $"{BaseUrl}/tv/{Uri.EscapeDataString(tmdbTvId)}/external_ids?api_key={Uri.EscapeDataString(apiKey)}";
                        using var response = await client.GetAsync(url, ct).ConfigureAwait(false);
                        if (ExternalApiGate.IsTransientStatus(response.StatusCode))
                        {
                            throw new HttpRequestException(
                                $"Transient TMDB {(int)response.StatusCode}",
                                null,
                                response.StatusCode);
                        }

                        if (!response.IsSuccessStatusCode)
                        {
                            _logger.LogWarning(
                                "TMDB TV external_ids failed: {StatusCode} tv={TmdbId}",
                                (int)response.StatusCode,
                                tmdbTvId);
                            return null;
                        }

                        var payload = await response.Content
                            .ReadFromJsonAsync<TmdbTvExternalIds>(cancellationToken: ct)
                            .ConfigureAwait(false);
                        return payload?.TvdbId is > 0 ? payload.TvdbId.Value.ToString() : null;
                    },
                    cancellationToken)
                .ConfigureAwait(false);
        }
        catch (Exception ex) when (ex is not OperationCanceledException)
        {
            _logger.LogWarning(ex, "TMDB TV external_ids failed tv={TmdbId}", tmdbTvId);
            return null;
        }
    }

    /// <summary>
    /// Official TMDB genre list (<c>genre/movie/list</c> or <c>genre/tv/list</c>) in one language.
    /// Returns an empty list on any failure.
    /// </summary>
    public async Task<IReadOnlyList<GenreEntry>> GetGenreListAsync(
        string apiKey,
        string mediaKind,
        string language,
        CancellationToken cancellationToken)
    {
        try
        {
            return await ExternalApiGate.RunAsync(
                    async ct =>
                    {
                        var client = _httpClientFactory.CreateClient(nameof(TmdbHttpClient));
                        var url =
                            $"{BaseUrl}/genre/{mediaKind}/list?api_key={Uri.EscapeDataString(apiKey)}&language={Uri.EscapeDataString(language)}";
                        using var response = await client.GetAsync(url, ct).ConfigureAwait(false);
                        if (ExternalApiGate.IsTransientStatus(response.StatusCode))
                        {
                            throw new HttpRequestException(
                                $"Transient TMDB {(int)response.StatusCode}",
                                null,
                                response.StatusCode);
                        }

                        if (!response.IsSuccessStatusCode)
                        {
                            _logger.LogWarning(
                                "TMDB genre list failed: {StatusCode} kind={Kind} language={Language}",
                                (int)response.StatusCode,
                                mediaKind,
                                language);
                            return (IReadOnlyList<GenreEntry>)Array.Empty<GenreEntry>();
                        }

                        var payload = await response.Content
                            .ReadFromJsonAsync<TmdbGenreListResponse>(cancellationToken: ct)
                            .ConfigureAwait(false);
                        return (IReadOnlyList<GenreEntry>)(payload?.Genres ?? [])
                            .Where(g => g.Id > 0 && !string.IsNullOrWhiteSpace(g.Name))
                            .Select(g => new GenreEntry(g.Id, g.Name!.Trim()))
                            .ToList();
                    },
                    cancellationToken)
                .ConfigureAwait(false);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "TMDB genre list failed: kind={Kind} language={Language}", mediaKind, language);
            return Array.Empty<GenreEntry>();
        }
    }

    /// <summary>
    /// TMDB genre id + localized name.
    /// </summary>
    public readonly record struct GenreEntry(int Id, string Name);

    private async Task<IReadOnlyList<RankedEntry>> GetPagedAsync(
        string relativeUrl,
        bool requireMediaType,
        CancellationToken cancellationToken,
        string? defaultKind = null)
    {
        return await ExternalApiGate.RunAsync(
                async ct =>
                {
                    var client = _httpClientFactory.CreateClient(nameof(TmdbHttpClient));
                    var url = $"{BaseUrl}/{relativeUrl}";
                    using var response = await client.GetAsync(url, ct).ConfigureAwait(false);
                    if (ExternalApiGate.IsTransientStatus(response.StatusCode))
                    {
                        throw new HttpRequestException(
                            $"Transient TMDB {(int)response.StatusCode}",
                            null,
                            response.StatusCode);
                    }

                    if (!response.IsSuccessStatusCode)
                    {
                        _logger.LogWarning(
                            "TMDB request failed: {StatusCode} {Reason} url={Url}",
                            (int)response.StatusCode,
                            response.ReasonPhrase,
                            url.Split('?')[0]);
                        response.EnsureSuccessStatusCode();
                    }

                    var payload = await response.Content
                        .ReadFromJsonAsync<TmdbPagedResponse>(cancellationToken: ct)
                        .ConfigureAwait(false);
                    if (payload?.Results is null)
                    {
                        return (IReadOnlyList<RankedEntry>)Array.Empty<RankedEntry>();
                    }

                    var list = new List<RankedEntry>(payload.Results.Count);
                    foreach (var result in payload.Results)
                    {
                        var kind = result.MediaType?.ToLowerInvariant();
                        if (string.IsNullOrWhiteSpace(kind))
                        {
                            kind = defaultKind;
                        }

                        if (requireMediaType && kind is not ("movie" or "tv"))
                        {
                            continue;
                        }

                        if (kind is not ("movie" or "tv"))
                        {
                            continue;
                        }

                        list.Add(new RankedEntry(result.Id, kind));
                    }

                    return (IReadOnlyList<RankedEntry>)list;
                },
                cancellationToken)
            .ConfigureAwait(false);
    }

    private sealed class TmdbPagedResponse
    {
        [JsonPropertyName("results")]
        public List<TmdbResult>? Results { get; set; }
    }

    private sealed class TmdbResult
    {
        [JsonPropertyName("id")]
        public int Id { get; set; }

        [JsonPropertyName("media_type")]
        public string? MediaType { get; set; }
    }

    private sealed class TmdbMovieDetails
    {
        [JsonPropertyName("belongs_to_collection")]
        public TmdbCollectionRef? BelongsToCollection { get; set; }
    }

    private sealed class TmdbCollectionRef
    {
        [JsonPropertyName("id")]
        public int Id { get; set; }

        [JsonPropertyName("name")]
        public string? Name { get; set; }
    }

    private sealed class TmdbCollectionDetails
    {
        [JsonPropertyName("id")]
        public int Id { get; set; }

        [JsonPropertyName("name")]
        public string? Name { get; set; }

        [JsonPropertyName("parts")]
        public List<TmdbCollectionPart>? Parts { get; set; }
    }

    private sealed class TmdbCollectionPart
    {
        [JsonPropertyName("id")]
        public int Id { get; set; }
    }

    private sealed class TmdbGenreListResponse
    {
        [JsonPropertyName("genres")]
        public List<TmdbGenre>? Genres { get; set; }
    }

    private sealed class TmdbGenre
    {
        [JsonPropertyName("id")]
        public int Id { get; set; }

        [JsonPropertyName("name")]
        public string? Name { get; set; }
    }

    private sealed class TmdbTvExternalIds
    {
        [JsonPropertyName("tvdb_id")]
        public int? TvdbId { get; set; }
    }
}
