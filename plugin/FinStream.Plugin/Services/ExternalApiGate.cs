using System;
using System.Net;
using System.Net.Http;
using System.Threading;
using System.Threading.Tasks;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Shared rate limit + short timeout + light retry for TMDB/TVDB calls.
/// </summary>
internal static class ExternalApiGate
{
    public static readonly TimeSpan RequestTimeout = TimeSpan.FromSeconds(12);
    private const int MaxConcurrent = 5;
    private static readonly SemaphoreSlim RateLimit = new(MaxConcurrent, MaxConcurrent);

    public static async Task<T> RunAsync<T>(
        Func<CancellationToken, Task<T>> action,
        CancellationToken cancellationToken,
        int maxAttempts = 3)
    {
        Exception? last = null;
        for (var attempt = 1; attempt <= maxAttempts; attempt++)
        {
            cancellationToken.ThrowIfCancellationRequested();
            await RateLimit.WaitAsync(cancellationToken).ConfigureAwait(false);
            try
            {
                using var linked = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
                linked.CancelAfter(RequestTimeout);
                return await action(linked.Token).ConfigureAwait(false);
            }
            catch (OperationCanceledException) when (!cancellationToken.IsCancellationRequested)
            {
                last = new TimeoutException($"External API timed out after {RequestTimeout.TotalSeconds:0}s");
            }
            catch (HttpRequestException ex) when (IsTransient(ex) && attempt < maxAttempts)
            {
                last = ex;
            }
            finally
            {
                RateLimit.Release();
            }

            if (attempt < maxAttempts)
            {
                await Task.Delay(RetryDelayMs(attempt, last), cancellationToken).ConfigureAwait(false);
            }
        }

        throw last ?? new InvalidOperationException("External API call failed");
    }

    public static bool IsTransientStatus(HttpStatusCode status) =>
        status is HttpStatusCode.TooManyRequests
            or HttpStatusCode.RequestTimeout
            or HttpStatusCode.BadGateway
            or HttpStatusCode.ServiceUnavailable
            or HttpStatusCode.GatewayTimeout;

    private static int RetryDelayMs(int attempt, Exception? ex)
    {
        if (ex is HttpRequestException { StatusCode: HttpStatusCode.TooManyRequests })
        {
            return 1500 * attempt;
        }

        return (int)(250 * Math.Pow(2, attempt - 1));
    }

    private static bool IsTransient(HttpRequestException ex) =>
        ex.StatusCode is { } code && IsTransientStatus(code);
}
