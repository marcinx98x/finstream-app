using System.Text.Json;
using Jellyfin.Plugin.FinStream.Configuration;
using Xunit;

namespace Jellyfin.Plugin.FinStream.Tests;

/// <summary>
/// API keys must never leave the server via BrowseConfig.
/// </summary>
public sealed class BrowseConfigSecurityTests
{
    private static readonly string[] ForbiddenKeys =
    [
        "tmdbApiKey",
        "tvdbApiKey",
        "tvdbPin",
        "TmdbApiKey",
        "TvdbApiKey",
        "TvdbPin",
        "api_key",
        "apikey",
    ];

    [Fact]
    public void ToBrowseConfig_OmitsProviderSecrets()
    {
        var config = new PluginConfiguration
        {
            TmdbApiKey = "secret-tmdb-key-do-not-leak",
            TvdbApiKey = "secret-tvdb-key-do-not-leak",
            TvdbPin = "secret-pin",
        };

        var dto = config.ToBrowseConfig();
        var json = JsonSerializer.Serialize(dto);

        foreach (var key in ForbiddenKeys)
        {
            Assert.DoesNotContain(key, json, StringComparison.OrdinalIgnoreCase);
        }

        Assert.DoesNotContain("secret-tmdb-key-do-not-leak", json, StringComparison.Ordinal);
        Assert.DoesNotContain("secret-tvdb-key-do-not-leak", json, StringComparison.Ordinal);
        Assert.DoesNotContain("secret-pin", json, StringComparison.Ordinal);
        Assert.NotEmpty(dto.HomeSlots);
        Assert.NotEmpty(dto.MoviesSlots);
        Assert.NotEmpty(dto.SeriesSlots);
    }

    [Fact]
    public void GoldenBrowseConfigFixture_HasNoSecrets()
    {
        var path = FixturePaths.Resolve("finstream", "browse-config.json");
        var json = File.ReadAllText(path);
        foreach (var key in ForbiddenKeys)
        {
            Assert.DoesNotContain(key, json, StringComparison.OrdinalIgnoreCase);
        }
    }
}
