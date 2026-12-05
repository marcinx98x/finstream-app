using System.Reflection;
using System.Text.Json;
using Jellyfin.Plugin.FinStream.Api;
using Xunit;

namespace Jellyfin.Plugin.FinStream.Tests;

/// <summary>
/// Documents and locks the soft-fail contract: companion GETs prefer HTTP 200 + empty lists
/// over 5xx when external providers fail, so Jellyfin itself stays up.
/// </summary>
public sealed class SoftFailBehaviorTests
{
    [Fact]
    public void MovieSimilar_EmptyBody_IsValidSuccessPayload()
    {
        var json = File.ReadAllText(FixturePaths.Resolve("errors", "movie-similar-empty.json"));
        var dto = JsonSerializer.Deserialize<FinStreamController.MovieSimilarResponse>(json);
        Assert.NotNull(dto);
        Assert.Empty(dto!.ItemIds);
    }

    [Fact]
    public void Top10_InvalidScope_Produces400Shape()
    {
        var json = File.ReadAllText(FixturePaths.Resolve("errors", "top10-bad-scope.json"));
        using var doc = JsonDocument.Parse(json);
        Assert.True(doc.RootElement.TryGetProperty("error", out var error));
        Assert.Contains("scope", error.GetString(), StringComparison.OrdinalIgnoreCase);
    }

    [Fact]
    public void CompanionGetMethods_Declare200ProducesResponseType()
    {
        var methods = new[]
        {
            nameof(FinStreamController.Top10),
            nameof(FinStreamController.MovieSimilar),
            nameof(FinStreamController.MovieCollection),
            nameof(FinStreamController.SeriesCollection),
        };

        foreach (var name in methods)
        {
            var method = typeof(FinStreamController).GetMethod(name);
            Assert.NotNull(method);
            var produces = method!.GetCustomAttributes<Microsoft.AspNetCore.Mvc.ProducesResponseTypeAttribute>(true);
            Assert.Contains(produces, p => p.StatusCode == 200);
        }
    }

    [Fact]
    public void SoftFailCatchBlocks_PresentOnExternalBackedGets()
    {
        // Regression guard: controller source must keep try/catch soft-fail around TMDB-backed GETs.
        var controllerPath = Path.GetFullPath(Path.Combine(
            AppContext.BaseDirectory,
            "..", "..", "..", "..", "FinStream.Plugin", "Api", "FinStreamController.cs"));
        if (!File.Exists(controllerPath))
        {
            // Packaged CI may not ship sources next to bin; skip rather than fail the suite.
            return;
        }

        var source = File.ReadAllText(controllerPath);
        Assert.Contains("Keep HTTP 200 to avoid the client silently swapping", source, StringComparison.Ordinal);
        Assert.Contains("return Ok(new MovieSimilarResponse { ItemIds = [] });", source, StringComparison.Ordinal);
        Assert.Contains("LogWarning(ex, \"FinStream MovieSimilar soft-fail", source, StringComparison.Ordinal);
        Assert.Contains("StatusCodes.Status202Accepted", source, StringComparison.Ordinal);
    }
}
