using Jellyfin.Plugin.FinStream.Services;
using Xunit;

namespace Jellyfin.Plugin.FinStream.Tests;

/// <summary>
/// GitHub latest.json plugin channel parsing and URL allow-list.
/// </summary>
public sealed class PluginUpdateManifestTests
{
    private static readonly Version Installed = new(1, 2, 5, 0);

    private const string ValidZip =
        "https://github.com/marcinx98x/finstream-app/releases/latest/download/FinStream-Plugin-1.2.6.0.zip";

    [Fact]
    public void Evaluate_NewerVersion_IsUpdateAvailable()
    {
        var json = Manifest("1.2.6.0", ValidZip, "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "notes");
        var result = PluginUpdateManifest.Evaluate(json, Installed);

        Assert.True(result.Ok);
        Assert.True(result.UpdateAvailable);
        Assert.Equal("1.2.6.0", result.AvailableVersion);
        Assert.Equal("notes", result.Changelog);
        Assert.NotNull(result.Package);
        Assert.Equal(ValidZip, result.Package!.ZipUrl);
    }

    [Fact]
    public void Evaluate_SameVersion_IsNotUpdateAvailable()
    {
        var json = Manifest(
            "1.2.5.0",
            "https://github.com/marcinx98x/finstream-app/releases/latest/download/FinStream-Plugin-1.2.5.0.zip",
            "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
            "");
        var result = PluginUpdateManifest.Evaluate(json, Installed);

        Assert.True(result.Ok);
        Assert.False(result.UpdateAvailable);
        Assert.Equal("1.2.5.0", result.AvailableVersion);
    }

    [Fact]
    public void Evaluate_ForeignZipHost_IsRejected()
    {
        var json = Manifest(
            "1.2.6.0",
            "https://evil.example/FinStream-Plugin-1.2.6.0.zip",
            "cccccccccccccccccccccccccccccccc",
            "");
        var result = PluginUpdateManifest.Evaluate(json, Installed);

        Assert.False(result.Ok);
        Assert.Equal("invalid_url", result.Error);
        Assert.False(result.UpdateAvailable);
    }

    [Fact]
    public void Evaluate_MissingPluginChannel_IsRejected()
    {
        var result = PluginUpdateManifest.Evaluate(
            """{"mobile":{"versionName":"3.0.12-RC"}}""",
            Installed);

        Assert.False(result.Ok);
        Assert.Equal("missing_channel", result.Error);
    }

    [Theory]
    [InlineData("http://github.com/marcinx98x/finstream-app/releases/latest/download/FinStream-Plugin-1.2.6.0.zip")]
    [InlineData("https://github.com/other/repo/releases/latest/download/FinStream-Plugin-1.2.6.0.zip")]
    [InlineData("https://github.com/marcinx98x/finstream-app/releases/latest/download/latest.json")]
    public void IsAllowedZipUrl_RejectsUnsafeUrls(string url)
    {
        Assert.False(PluginUpdateManifest.IsAllowedZipUrl(url));
    }

    [Fact]
    public void IsAllowedZipUrl_AcceptsRepositoryReleaseZip()
    {
        Assert.True(PluginUpdateManifest.IsAllowedZipUrl(ValidZip));
    }

    private static string Manifest(string version, string zipUrl, string checksum, string changelog) =>
        $$"""
        {
          "plugin": {
            "version": "{{version}}",
            "zipUrl": "{{zipUrl}}",
            "checksum": "{{checksum}}",
            "changelog": "{{changelog}}"
          }
        }
        """;
}
