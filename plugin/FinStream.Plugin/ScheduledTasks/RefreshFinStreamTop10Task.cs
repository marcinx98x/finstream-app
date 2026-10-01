using System;
using System.Collections.Generic;
using System.Net.Http;
using System.Threading;
using System.Threading.Tasks;
using Jellyfin.Plugin.FinStream.Services;
using MediaBrowser.Common.Configuration;
using MediaBrowser.Controller.Configuration;
using MediaBrowser.Controller.Library;
using MediaBrowser.Model.Tasks;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.ScheduledTasks;

/// <summary>
/// Refreshes FinStream Top 10 caches from TMDB on a schedule.
/// Uses only Jellyfin host services (no plugin DI registrator).
/// </summary>
public sealed class RefreshFinStreamTop10Task : IScheduledTask
{
    private readonly IApplicationPaths _paths;
    private readonly ILibraryManager _library;
    private readonly IHttpClientFactory _httpClientFactory;
    private readonly ILoggerFactory _loggerFactory;
    private readonly IServerConfigurationManager _serverConfig;
    private readonly ILogger<RefreshFinStreamTop10Task> _logger;

    /// <summary>
    /// Initializes a new instance of the <see cref="RefreshFinStreamTop10Task"/> class.
    /// </summary>
    public RefreshFinStreamTop10Task(
        IApplicationPaths paths,
        ILibraryManager library,
        IHttpClientFactory httpClientFactory,
        ILoggerFactory loggerFactory,
        IServerConfigurationManager serverConfig)
    {
        _paths = paths;
        _library = library;
        _httpClientFactory = httpClientFactory;
        _loggerFactory = loggerFactory;
        _serverConfig = serverConfig;
        _logger = loggerFactory.CreateLogger<RefreshFinStreamTop10Task>();
    }

    /// <inheritdoc />
    public string Name => "Refresh FinStream Top 10";

    /// <inheritdoc />
    public string Key => "FinStream.Top10.Refresh";

    /// <inheritdoc />
    public string Description =>
        "Fetches TMDB trending/popular and movie collections, plus TVDB series universes, then caches matching Jellyfin library ids for FinStream. Also refreshes TMDB genre names used to merge genres across languages.";

    /// <inheritdoc />
    public string Category => "FinStream";

    /// <inheritdoc />
    public async Task ExecuteAsync(IProgress<double> progress, CancellationToken cancellationToken)
    {
        progress.Report(0);

        if (!Top10ServiceFactory.TryCreate(
                _paths,
                _library,
                _httpClientFactory,
                _loggerFactory,
                out _,
                out var refresh,
                out _))
        {
            _logger.LogWarning("FinStream Top10 scheduled refresh skipped: host services unavailable");
            progress.Report(100);
            return;
        }

        try
        {
            await refresh.RefreshAllAsync(cancellationToken).ConfigureAwait(false);
            _logger.LogInformation("FinStream Top10 scheduled refresh completed");
            progress.Report(20);
            await refresh.RefreshMovieCollectionsAsync(
                    cancellationToken,
                    new Progress<double>(p => progress.Report(20 + (p * 0.4))))
                .ConfigureAwait(false);
            _logger.LogInformation("FinStream movie-collection scheduled refresh completed");
            progress.Report(60);
            await refresh.RefreshSeriesCollectionsAsync(
                    cancellationToken,
                    new Progress<double>(p => progress.Report(60 + (p * 0.4))))
                .ConfigureAwait(false);
            _logger.LogInformation("FinStream series-collection scheduled refresh completed");
            if (GenreCatalogService.TryCreate(_paths, _library, _httpClientFactory, _loggerFactory, _serverConfig, out var genres))
            {
                await genres.RefreshTranslationsAsync(cancellationToken).ConfigureAwait(false);
                _logger.LogInformation("FinStream genre translations scheduled refresh completed");
            }
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "FinStream Top10 / collections scheduled refresh failed");
        }

        progress.Report(100);
    }

    /// <inheritdoc />
    public IEnumerable<TaskTriggerInfo> GetDefaultTriggers()
    {
        // Same trigger kinds as Moonfin; 10.11 uses TaskTriggerInfoType enum (not string).
        yield return new TaskTriggerInfo
        {
            Type = TaskTriggerInfoType.StartupTrigger,
        };
        yield return new TaskTriggerInfo
        {
            Type = TaskTriggerInfoType.DailyTrigger,
            TimeOfDayTicks = TimeSpan.FromHours(3).Ticks,
        };
    }
}
