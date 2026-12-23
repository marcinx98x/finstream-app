using System;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Parses the FinStream GitHub <c>latest.json</c> plugin channel and validates download URLs.
/// </summary>
public static class PluginUpdateManifest
{
    /// <summary>
    /// Same GitHub Releases manifest used by the FinStream apps.
    /// </summary>
    public const string ManifestUrl =
        "https://github.com/marcinx98x/finstream-app/releases/latest/download/latest.json";

    private const string AllowedHost = "github.com";
    private const string AllowedPathPrefix = "/marcinx98x/finstream-app/releases/";

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true,
        ReadCommentHandling = JsonCommentHandling.Skip,
        AllowTrailingCommas = true,
    };

    /// <summary>
    /// Plugin package described by <c>latest.json</c>.
    /// </summary>
    public sealed class PluginPackage
    {
        /// <summary>
        /// Gets or sets the four-part plugin version.
        /// </summary>
        [JsonPropertyName("version")]
        public string Version { get; set; } = string.Empty;

        /// <summary>
        /// Gets or sets the zip download URL.
        /// </summary>
        [JsonPropertyName("zipUrl")]
        public string ZipUrl { get; set; } = string.Empty;

        /// <summary>
        /// Gets or sets the MD5 checksum of the zip.
        /// </summary>
        [JsonPropertyName("checksum")]
        public string Checksum { get; set; } = string.Empty;

        /// <summary>
        /// Gets or sets the changelog text.
        /// </summary>
        [JsonPropertyName("changelog")]
        public string Changelog { get; set; } = string.Empty;
    }

    /// <summary>
    /// Result of comparing the installed plugin with <c>latest.json</c>.
    /// </summary>
    public sealed class CheckResult
    {
        /// <summary>
        /// Gets or sets a value indicating whether the manifest could be used.
        /// </summary>
        public bool Ok { get; set; }

        /// <summary>
        /// Gets or sets a machine-readable error when <see cref="Ok"/> is false.
        /// </summary>
        public string? Error { get; set; }

        /// <summary>
        /// Gets or sets the installed plugin version.
        /// </summary>
        public string InstalledVersion { get; set; } = string.Empty;

        /// <summary>
        /// Gets or sets the version published on GitHub.
        /// </summary>
        public string? AvailableVersion { get; set; }

        /// <summary>
        /// Gets or sets the published changelog.
        /// </summary>
        public string? Changelog { get; set; }

        /// <summary>
        /// Gets or sets a value indicating whether the published version is newer.
        /// </summary>
        public bool UpdateAvailable { get; set; }

        /// <summary>
        /// Gets the validated package when the channel is present and safe.
        /// </summary>
        public PluginPackage? Package { get; set; }
    }

    /// <summary>
    /// Reads the plugin channel from <paramref name="json"/> and compares it with <paramref name="installedVersion"/>.
    /// </summary>
    public static CheckResult Evaluate(string json, Version installedVersion)
    {
        var installed = installedVersion.ToString();
        LatestFile? file;
        try
        {
            file = JsonSerializer.Deserialize<LatestFile>(json, JsonOptions);
        }
        catch (JsonException)
        {
            return Fail(installed, "invalid_manifest");
        }

        var plugin = file?.Plugin;
        if (plugin is null || string.IsNullOrWhiteSpace(plugin.Version))
        {
            return Fail(installed, "missing_channel");
        }

        if (!Version.TryParse(plugin.Version.Trim(), out var remoteVersion))
        {
            return Fail(installed, "invalid_version");
        }

        if (!IsAllowedZipUrl(plugin.ZipUrl))
        {
            return Fail(installed, "invalid_url");
        }

        if (string.IsNullOrWhiteSpace(plugin.Checksum) || plugin.Checksum.Trim().Length != 32)
        {
            return Fail(installed, "invalid_checksum");
        }

        var package = new PluginPackage
        {
            Version = remoteVersion.ToString(),
            ZipUrl = plugin.ZipUrl.Trim(),
            Checksum = plugin.Checksum.Trim(),
            Changelog = plugin.Changelog?.Trim() ?? string.Empty,
        };

        return new CheckResult
        {
            Ok = true,
            InstalledVersion = installed,
            AvailableVersion = package.Version,
            Changelog = package.Changelog,
            UpdateAvailable = remoteVersion > installedVersion,
            Package = package,
        };
    }

    /// <summary>
    /// Returns true when <paramref name="url"/> is an HTTPS GitHub Releases zip for this repository.
    /// </summary>
    public static bool IsAllowedZipUrl(string? url)
    {
        if (string.IsNullOrWhiteSpace(url) ||
            !Uri.TryCreate(url.Trim(), UriKind.Absolute, out var uri))
        {
            return false;
        }

        if (!string.Equals(uri.Scheme, Uri.UriSchemeHttps, StringComparison.OrdinalIgnoreCase) ||
            !string.Equals(uri.Host, AllowedHost, StringComparison.OrdinalIgnoreCase) ||
            !string.IsNullOrEmpty(uri.UserInfo) ||
            !string.IsNullOrEmpty(uri.Query) ||
            !uri.AbsolutePath.StartsWith(AllowedPathPrefix, StringComparison.OrdinalIgnoreCase) ||
            !uri.AbsolutePath.EndsWith(".zip", StringComparison.OrdinalIgnoreCase))
        {
            return false;
        }

        return true;
    }

    private static CheckResult Fail(string installed, string error) =>
        new()
        {
            Ok = false,
            Error = error,
            InstalledVersion = installed,
            UpdateAvailable = false,
        };

    private sealed class LatestFile
    {
        [JsonPropertyName("plugin")]
        public PluginPackage? Plugin { get; set; }
    }
}
