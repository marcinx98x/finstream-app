using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.Linq;
using System.Net.Http;
using System.Net.Mime;
using System.Text.Json.Serialization;
using System.Threading;
using System.Threading.Tasks;
using Jellyfin.Plugin.FinStream.Configuration;
using Jellyfin.Plugin.FinStream.Services;
using MediaBrowser.Common.Api;
using MediaBrowser.Common.Configuration;
using MediaBrowser.Common.Updates;
using MediaBrowser.Controller.Configuration;
using MediaBrowser.Controller.Library;
using MediaBrowser.Model.Updates;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Api;

/// <summary>
/// FinStream HTTP endpoints for companion apps.
/// Parameterless controller, no plugin DI registrator — same load surface as 1.0.0.
/// Top10 services are created per-request via <see cref="Top10ServiceFactory"/>.
/// </summary>
[ApiController]
[Route("[controller]")]
[Produces(MediaTypeNames.Application.Json)]
public sealed class FinStreamController : ControllerBase
{
    /// <summary>
    /// Health / discovery probe used by the FinStream client.
    /// </summary>
    [HttpGet("Ping")]
    [Authorize]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public ActionResult<object> Ping()
    {
        var plugin = Plugin.Instance;
        return Ok(new
        {
            ok = true,
            plugin = "FinStream",
            version = plugin?.Version.ToString() ?? "unknown",
        });
    }

    /// <summary>
    /// Returns the admin-managed browse layout for clients. API keys never leave the server.
    /// </summary>
    [HttpGet("BrowseConfig")]
    [Authorize]
    [ProducesResponseType(typeof(BrowseTabConfigurationDto), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status503ServiceUnavailable)]
    public ActionResult<BrowseTabConfigurationDto> BrowseConfig()
    {
        var plugin = Plugin.Instance;
        if (plugin is null)
        {
            return StatusCode(StatusCodes.Status503ServiceUnavailable);
        }

        return Ok(plugin.Configuration.ToBrowseConfig());
    }

    /// <summary>
    /// Returns library genres merged across languages and provider spellings.
    /// Only genres that have movies or series in the library are listed.
    /// </summary>
    [HttpGet("Genres")]
    [Authorize]
    [ProducesResponseType(typeof(GenreCatalogResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status503ServiceUnavailable)]
    public async Task<ActionResult<GenreCatalogResponse>> Genres(
        [FromQuery] string? lang,
        CancellationToken cancellationToken)
    {
        var sp = HttpContext.RequestServices;
        if (!GenreCatalogService.TryCreate(
                sp.GetService<IApplicationPaths>(),
                sp.GetService<ILibraryManager>(),
                sp.GetService<IHttpClientFactory>(),
                sp.GetService<ILoggerFactory>(),
                sp.GetService<IServerConfigurationManager>(),
                out var catalog))
        {
            return StatusCode(StatusCodes.Status503ServiceUnavailable);
        }

        return Ok(await catalog.GetCatalogAsync(lang, cancellationToken).ConfigureAwait(false));
    }

    /// <summary>
    /// Returns cached Top 10 Jellyfin item ids for a browse scope.
    /// </summary>
    [HttpGet("Top10")]
    [Authorize]
    [ProducesResponseType(typeof(Top10Response), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    public async Task<ActionResult<Top10Response>> Top10(
        [FromQuery, Required] string scope,
        CancellationToken cancellationToken)
    {
        if (!Top10CacheStore.TryParseScope(scope, out var parsed))
        {
            return BadRequest(new { error = "scope must be home, movies, or series" });
        }

        if (!TryCreateTop10Services(out var cache, out var refresh, out var logger))
        {
            return Ok(CreateTop10Response(parsed, new Top10CacheStore.ScopeSnapshot()));
        }

        try
        {
            await refresh.EnsureScopeAsync(parsed, cancellationToken).ConfigureAwait(false);
        }
        catch (Exception ex)
        {
            // Keep HTTP 200 to avoid the client silently swapping in CommunityRating fallback.
            logger.LogWarning(ex, "FinStream Top10 soft-fail for scope {Scope}", parsed);
        }

        var snapshot = cache.Get(parsed);
        return Ok(CreateTop10Response(parsed, snapshot));
    }

    /// <summary>
    /// Returns similar movies from TMDB mapped to library ids (on-demand).
    /// </summary>
    [HttpGet("MovieSimilar")]
    [Authorize]
    [ProducesResponseType(typeof(MovieSimilarResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status503ServiceUnavailable)]
    public async Task<ActionResult<MovieSimilarResponse>> MovieSimilar(
        [FromQuery, Required] Guid itemId,
        CancellationToken cancellationToken = default)
    {
        if (itemId == Guid.Empty)
        {
            return BadRequest(new { error = "itemId is required" });
        }

        if (!TryCreateTop10Services(out _, out var refresh, out var logger))
        {
            return StatusCode(StatusCodes.Status503ServiceUnavailable);
        }

        try
        {
            var ids = await refresh.ResolveMovieSimilarAsync(itemId, cancellationToken).ConfigureAwait(false);
            return Ok(new MovieSimilarResponse { ItemIds = [.. ids] });
        }
        catch (Exception ex)
        {
            logger.LogWarning(ex, "FinStream MovieSimilar soft-fail for {ItemId}", itemId);
            return Ok(new MovieSimilarResponse { ItemIds = [] });
        }
    }

    /// <summary>
    /// Returns a TMDB franchise collection mapped to library movie ids (cache, then on-demand).
    /// </summary>
    [HttpGet("MovieCollection")]
    [Authorize]
    [ProducesResponseType(typeof(MovieCollectionResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status503ServiceUnavailable)]
    public async Task<ActionResult<MovieCollectionResponse>> MovieCollection(
        [FromQuery, Required] Guid itemId,
        CancellationToken cancellationToken = default)
    {
        if (itemId == Guid.Empty)
        {
            return BadRequest(new { error = "itemId is required" });
        }

        if (!TryCreateTop10Services(out _, out var refresh, out var logger))
        {
            return StatusCode(StatusCodes.Status503ServiceUnavailable);
        }

        try
        {
            var result = await refresh.ResolveMovieCollectionAsync(itemId, cancellationToken).ConfigureAwait(false);
            return Ok(new MovieCollectionResponse
            {
                Title = result.Title,
                ItemIds = [.. result.ItemIds],
            });
        }
        catch (Exception ex)
        {
            logger.LogWarning(ex, "FinStream MovieCollection soft-fail for {ItemId}", itemId);
            return Ok(new MovieCollectionResponse { Title = string.Empty, ItemIds = [] });
        }
    }

    /// <summary>
    /// Returns a TVDB official franchise list mapped to library series ids.
    /// </summary>
    [HttpGet("SeriesCollection")]
    [Authorize]
    [ProducesResponseType(typeof(MovieCollectionResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status503ServiceUnavailable)]
    public async Task<ActionResult<MovieCollectionResponse>> SeriesCollection(
        [FromQuery, Required] Guid itemId,
        CancellationToken cancellationToken = default)
    {
        if (itemId == Guid.Empty)
        {
            return BadRequest(new { error = "itemId is required" });
        }

        if (!TryCreateTop10Services(out _, out var refresh, out var logger))
        {
            return StatusCode(StatusCodes.Status503ServiceUnavailable);
        }

        try
        {
            var result = await refresh.ResolveSeriesCollectionAsync(itemId, cancellationToken).ConfigureAwait(false);
            return Ok(new MovieCollectionResponse
            {
                Title = result.Title,
                ItemIds = [.. result.ItemIds],
            });
        }
        catch (Exception ex)
        {
            logger.LogWarning(ex, "FinStream SeriesCollection soft-fail for {ItemId}", itemId);
            return Ok(new MovieCollectionResponse { Title = string.Empty, ItemIds = [] });
        }
    }

    /// <summary>
    /// Returns the precomputed TMDB movie-collection catalog (largest franchises first).
    /// </summary>
    [HttpGet("MovieCollections")]
    [Authorize]
    [ProducesResponseType(typeof(MovieCollectionsResponse), StatusCodes.Status200OK)]
    public ActionResult<MovieCollectionsResponse> MovieCollections()
    {
        if (!TryCreateTop10Services(out _, out var refresh, out _))
        {
            return Ok(new MovieCollectionsResponse());
        }

        var entries = refresh.ListMovieCollectionCatalog();
        return Ok(new MovieCollectionsResponse
        {
            Collections = [.. entries.Select(snapshot => new MovieCollectionCatalogEntry
            {
                CollectionId = snapshot.CollectionId,
                Title = snapshot.Title,
                ItemIds = [.. snapshot.ItemIds],
            })],
        });
    }

    /// <summary>
    /// Admin-only: kick off Top 10 / collection refresh in the background.
    /// Returns 202 immediately; poll <see cref="Top10Status"/> for progress.
    /// </summary>
    [HttpPost("RefreshTop10")]
    [Authorize(Policy = Policies.RequiresElevation)]
    [ProducesResponseType(typeof(Top10AdminStatusResponse), StatusCodes.Status202Accepted)]
    [ProducesResponseType(StatusCodes.Status503ServiceUnavailable)]
    public ActionResult<object> RefreshTop10()
    {
        if (!TryCreateTop10Services(out var cache, out var refresh, out var logger))
        {
            return StatusCode(StatusCodes.Status503ServiceUnavailable, new { error = "Top10 services unavailable" });
        }

        var sp = HttpContext.RequestServices;
        var paths = sp.GetService<IApplicationPaths>();
        var library = sp.GetService<ILibraryManager>();
        var httpFactory = sp.GetService<IHttpClientFactory>();
        var loggerFactory = sp.GetService<ILoggerFactory>();
        var serverConfig = sp.GetService<IServerConfigurationManager>();

        _ = Task.Run(async () =>
        {
            try
            {
                await refresh.RefreshAllAsync(CancellationToken.None).ConfigureAwait(false);
                await refresh.RefreshMovieCollectionsAsync(CancellationToken.None).ConfigureAwait(false);
                await refresh.RefreshSeriesCollectionsAsync(CancellationToken.None).ConfigureAwait(false);
                if (GenreCatalogService.TryCreate(
                        paths,
                        library,
                        httpFactory,
                        loggerFactory,
                        serverConfig,
                        out var genres))
                {
                    await genres.RefreshTranslationsAsync(CancellationToken.None).ConfigureAwait(false);
                }
            }
            catch (Exception ex)
            {
                logger.LogError(ex, "FinStream Top 10 / collections background refresh failed");
            }
        });

        return Accepted(CreateAdminStatusResponse(
            cache,
            refresh,
            hasTmdbKey: HasTmdbKeyConfigured(),
            hasTvdbKey: HasTvdbKeyConfigured()));
    }

    /// <summary>
    /// Admin-only status for cache freshness / counts.
    /// </summary>
    [HttpGet("Top10Status")]
    [Authorize(Policy = Policies.RequiresElevation)]
    [ProducesResponseType(typeof(Top10AdminStatusResponse), StatusCodes.Status200OK)]
    public ActionResult<Top10AdminStatusResponse> Top10Status()
    {
        if (!TryCreateTop10Services(out var cache, out var refresh, out _))
        {
            return Ok(new Top10AdminStatusResponse
            {
                Ok = false,
                HasTmdbKey = HasTmdbKeyConfigured(),
                HasTvdbKey = HasTvdbKeyConfigured(),
                ServiceAvailable = false,
            });
        }

        return Ok(CreateAdminStatusResponse(
            cache,
            refresh,
            hasTmdbKey: HasTmdbKeyConfigured(),
            hasTvdbKey: HasTvdbKeyConfigured()));
    }

    /// <summary>
    /// Admin-only: compare the installed plugin with the GitHub Releases <c>latest.json</c> channel.
    /// </summary>
    [HttpGet("PluginUpdate")]
    [Authorize(Policy = Policies.RequiresElevation)]
    [ProducesResponseType(typeof(PluginUpdateStatusResponse), StatusCodes.Status200OK)]
    public async Task<ActionResult<PluginUpdateStatusResponse>> PluginUpdate(CancellationToken cancellationToken)
    {
        var installed = Plugin.Instance?.Version ?? new Version(0, 0, 0, 0);
        var check = await CheckPluginUpdateAsync(installed, cancellationToken).ConfigureAwait(false);
        return Ok(ToStatusResponse(check));
    }

    /// <summary>
    /// Admin-only: download and stage a newer plugin zip from the GitHub Releases channel.
    /// Jellyfin requires a restart before the new version loads.
    /// </summary>
    [HttpPost("PluginUpdate")]
    [Authorize(Policy = Policies.RequiresElevation)]
    [ProducesResponseType(typeof(PluginUpdateStatusResponse), StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status409Conflict)]
    [ProducesResponseType(StatusCodes.Status503ServiceUnavailable)]
    public async Task<ActionResult<PluginUpdateStatusResponse>> InstallPluginUpdate(CancellationToken cancellationToken)
    {
        var plugin = Plugin.Instance;
        if (plugin is null)
        {
            return StatusCode(StatusCodes.Status503ServiceUnavailable, new { error = "plugin_unavailable" });
        }

        var check = await CheckPluginUpdateAsync(plugin.Version, cancellationToken).ConfigureAwait(false);
        if (!check.Ok || check.Package is null)
        {
            return BadRequest(ToStatusResponse(check));
        }

        if (!check.UpdateAvailable)
        {
            return Conflict(ToStatusResponse(check));
        }

        var installer = HttpContext.RequestServices.GetService<IInstallationManager>();
        if (installer is null)
        {
            return StatusCode(StatusCodes.Status503ServiceUnavailable, new { error = "installer_unavailable" });
        }

        if (!Version.TryParse(check.Package.Version, out var remoteVersion))
        {
            return BadRequest(ToStatusResponse(PluginUpdateManifest.Evaluate("{}", plugin.Version)));
        }

        var packageInfo = new PackageInfo
        {
            Id = plugin.Id,
            Name = plugin.Name,
            Description = plugin.Description,
            Overview = "Server-side browse layout and Top 10 for FinStream",
            Owner = "finstream",
            Category = "General",
        };

        await installer.InstallPackage(
                new InstallationInfo
                {
                    Id = plugin.Id,
                    Name = plugin.Name,
                    Version = remoteVersion,
                    Changelog = check.Package.Changelog,
                    SourceUrl = check.Package.ZipUrl,
                    Checksum = check.Package.Checksum,
                    PackageInfo = packageInfo,
                },
                cancellationToken)
            .ConfigureAwait(false);

        var response = ToStatusResponse(check);
        response.RestartRequired = true;
        return Ok(response);
    }

    private async Task<PluginUpdateManifest.CheckResult> CheckPluginUpdateAsync(
        Version installed,
        CancellationToken cancellationToken)
    {
        var httpFactory = HttpContext.RequestServices.GetService<IHttpClientFactory>();
        if (httpFactory is null)
        {
            return new PluginUpdateManifest.CheckResult
            {
                Ok = false,
                Error = "http_unavailable",
                InstalledVersion = installed.ToString(),
            };
        }

        try
        {
            var client = httpFactory.CreateClient();
            using var request = new HttpRequestMessage(HttpMethod.Get, PluginUpdateManifest.ManifestUrl);
            request.Headers.UserAgent.ParseAdd("FinStream-Plugin");
            using var response = await client.SendAsync(request, cancellationToken).ConfigureAwait(false);
            if (!response.IsSuccessStatusCode)
            {
                return new PluginUpdateManifest.CheckResult
                {
                    Ok = false,
                    Error = "manifest_unavailable",
                    InstalledVersion = installed.ToString(),
                };
            }

            var json = await response.Content.ReadAsStringAsync(cancellationToken).ConfigureAwait(false);
            return PluginUpdateManifest.Evaluate(json, installed);
        }
        catch (Exception ex) when (ex is HttpRequestException or TaskCanceledException or OperationCanceledException)
        {
            return new PluginUpdateManifest.CheckResult
            {
                Ok = false,
                Error = "manifest_unavailable",
                InstalledVersion = installed.ToString(),
            };
        }
    }

    private static PluginUpdateStatusResponse ToStatusResponse(PluginUpdateManifest.CheckResult check) =>
        new()
        {
            Ok = check.Ok,
            Error = check.Error,
            InstalledVersion = check.InstalledVersion,
            AvailableVersion = check.AvailableVersion,
            Changelog = check.Changelog,
            UpdateAvailable = check.UpdateAvailable,
            RestartRequired = false,
        };

    private bool TryCreateTop10Services(
        out Top10CacheStore cache,
        out Top10RefreshService refresh,
        out ILogger logger)
    {
        var sp = HttpContext.RequestServices;
        return Top10ServiceFactory.TryCreate(
            sp.GetService<IApplicationPaths>(),
            sp.GetService<ILibraryManager>(),
            sp.GetService<IHttpClientFactory>(),
            sp.GetService<ILoggerFactory>(),
            out cache,
            out refresh,
            out logger);
    }

    private static Top10Response CreateTop10Response(
        Top10CacheStore.Top10Scope scope,
        Top10CacheStore.ScopeSnapshot snapshot) =>
        new()
        {
            Scope = scope.ToString().ToLowerInvariant(),
            ItemIds = snapshot.ItemIds,
            UpdatedAt = snapshot.UpdatedAt,
        };

    private static Top10AdminStatusResponse CreateAdminStatusResponse(
        Top10CacheStore cache,
        Top10RefreshService refresh,
        bool hasTmdbKey,
        bool hasTvdbKey) =>
        new()
        {
            Ok = true,
            HasTmdbKey = hasTmdbKey,
            HasTvdbKey = hasTvdbKey,
            ServiceAvailable = true,
            HomeCount = cache.Get(Top10CacheStore.Top10Scope.Home).ItemIds.Count,
            MoviesCount = cache.Get(Top10CacheStore.Top10Scope.Movies).ItemIds.Count,
            SeriesCount = cache.Get(Top10CacheStore.Top10Scope.Series).ItemIds.Count,
            CollectionsCount = refresh.MovieCollectionCatalogCount(),
            SeriesCollectionsCount = refresh.SeriesCollectionCatalogCount(),
            HomeUpdatedAt = cache.Get(Top10CacheStore.Top10Scope.Home).UpdatedAt,
            MoviesUpdatedAt = cache.Get(Top10CacheStore.Top10Scope.Movies).UpdatedAt,
            SeriesUpdatedAt = cache.Get(Top10CacheStore.Top10Scope.Series).UpdatedAt,
        };

    private static bool HasTmdbKeyConfigured() =>
        !string.IsNullOrWhiteSpace(Plugin.Instance?.Configuration.TmdbApiKey);

    private static bool HasTvdbKeyConfigured() =>
        !string.IsNullOrWhiteSpace(Plugin.Instance?.Configuration.TvdbApiKey);

    /// <summary>
    /// Top10 JSON body.
    /// </summary>
    public sealed class Top10Response
    {
        /// <summary>
        /// Gets or sets scope name.
        /// </summary>
        [JsonPropertyName("scope")]
        public string Scope { get; set; } = string.Empty;

        /// <summary>
        /// Gets or sets ordered item ids.
        /// </summary>
        [JsonPropertyName("itemIds")]
        public List<string> ItemIds { get; set; } = [];

        /// <summary>
        /// Gets or sets last refresh time.
        /// </summary>
        [JsonPropertyName("updatedAt")]
        public DateTime? UpdatedAt { get; set; }
    }

    /// <summary>
    /// MovieSimilar JSON body.
    /// </summary>
    public sealed class MovieSimilarResponse
    {
        /// <summary>
        /// Gets or sets ordered similar movie ids.
        /// </summary>
        [JsonPropertyName("itemIds")]
        public List<string> ItemIds { get; set; } = [];
    }

    /// <summary>
    /// MovieCollection JSON body.
    /// </summary>
    public sealed class MovieCollectionResponse
    {
        /// <summary>
        /// Gets or sets TMDB collection title.
        /// </summary>
        [JsonPropertyName("title")]
        public string Title { get; set; } = string.Empty;

        /// <summary>
        /// Gets or sets ordered collection movie ids (oldest first).
        /// </summary>
        [JsonPropertyName("itemIds")]
        public List<string> ItemIds { get; set; } = [];
    }

    /// <summary>
    /// One franchise in the movie-collection catalog.
    /// </summary>
    public sealed class MovieCollectionCatalogEntry
    {
        /// <summary>
        /// Gets or sets TMDB collection id.
        /// </summary>
        [JsonPropertyName("collectionId")]
        public int CollectionId { get; set; }

        /// <summary>
        /// Gets or sets TMDB collection title.
        /// </summary>
        [JsonPropertyName("title")]
        public string Title { get; set; } = string.Empty;

        /// <summary>
        /// Gets or sets ordered collection movie ids (oldest first).
        /// </summary>
        [JsonPropertyName("itemIds")]
        public List<string> ItemIds { get; set; } = [];
    }

    /// <summary>
    /// GET /FinStream/MovieCollections body.
    /// </summary>
    public sealed class MovieCollectionsResponse
    {
        /// <summary>
        /// Gets or sets cached franchises for browse rows.
        /// </summary>
        [JsonPropertyName("collections")]
        public List<MovieCollectionCatalogEntry> Collections { get; set; } = [];
    }

    /// <summary>
    /// Admin cache / refresh status.
    /// </summary>
    public sealed class Top10AdminStatusResponse
    {
        [JsonPropertyName("ok")]
        public bool Ok { get; set; }

        [JsonPropertyName("hasTmdbKey")]
        public bool HasTmdbKey { get; set; }

        [JsonPropertyName("hasTvdbKey")]
        public bool HasTvdbKey { get; set; }

        [JsonPropertyName("serviceAvailable")]
        public bool ServiceAvailable { get; set; }

        [JsonPropertyName("homeCount")]
        public int HomeCount { get; set; }

        [JsonPropertyName("moviesCount")]
        public int MoviesCount { get; set; }

        [JsonPropertyName("seriesCount")]
        public int SeriesCount { get; set; }

        [JsonPropertyName("collectionsCount")]
        public int CollectionsCount { get; set; }

        [JsonPropertyName("seriesCollectionsCount")]
        public int SeriesCollectionsCount { get; set; }

        [JsonPropertyName("homeUpdatedAt")]
        public DateTime? HomeUpdatedAt { get; set; }

        [JsonPropertyName("moviesUpdatedAt")]
        public DateTime? MoviesUpdatedAt { get; set; }

        [JsonPropertyName("seriesUpdatedAt")]
        public DateTime? SeriesUpdatedAt { get; set; }
    }

    /// <summary>
    /// Admin JSON body for plugin update checks and installs.
    /// </summary>
    public sealed class PluginUpdateStatusResponse
    {
        /// <summary>
        /// Gets or sets a value indicating whether the GitHub channel was read.
        /// </summary>
        [JsonPropertyName("ok")]
        public bool Ok { get; set; }

        /// <summary>
        /// Gets or sets a machine-readable error.
        /// </summary>
        [JsonPropertyName("error")]
        public string? Error { get; set; }

        /// <summary>
        /// Gets or sets the installed plugin version.
        /// </summary>
        [JsonPropertyName("installedVersion")]
        public string InstalledVersion { get; set; } = string.Empty;

        /// <summary>
        /// Gets or sets the version published on GitHub.
        /// </summary>
        [JsonPropertyName("availableVersion")]
        public string? AvailableVersion { get; set; }

        /// <summary>
        /// Gets or sets the published changelog.
        /// </summary>
        [JsonPropertyName("changelog")]
        public string? Changelog { get; set; }

        /// <summary>
        /// Gets or sets a value indicating whether a newer version is available.
        /// </summary>
        [JsonPropertyName("updateAvailable")]
        public bool UpdateAvailable { get; set; }

        /// <summary>
        /// Gets or sets a value indicating whether Jellyfin must be restarted.
        /// </summary>
        [JsonPropertyName("restartRequired")]
        public bool RestartRequired { get; set; }
    }
}
