using System.Collections.Generic;
using System.Linq;
using System.Text.Json.Serialization;
using System.Xml.Serialization;
using MediaBrowser.Model.Plugins;

namespace Jellyfin.Plugin.FinStream.Configuration;

/// <summary>
/// FinStream plugin configuration (admin-only browse layout + server-side TMDB key).
/// </summary>
public class PluginConfiguration : BasePluginConfiguration
{
    /// <summary>
    /// Initializes a new instance of the <see cref="PluginConfiguration"/> class.
    /// </summary>
    public PluginConfiguration()
    {
        HomeSlots = DefaultSlots.Home();
        MoviesSlots = DefaultSlots.Movies();
        SeriesSlots = DefaultSlots.Series();
        TmdbApiKey = string.Empty;
        TvdbApiKey = string.Empty;
        TvdbPin = string.Empty;
        GenreMerges = [];
    }

    /// <summary>
    /// Gets or sets Home tab slots.
    /// </summary>
    [JsonPropertyName("homeSlots")]
    [XmlArray("HomeSlots")]
    [XmlArrayItem("BrowseCategorySlot")]
    public List<BrowseCategorySlot> HomeSlots { get; set; }

    /// <summary>
    /// Gets or sets Movies tab slots.
    /// </summary>
    [JsonPropertyName("moviesSlots")]
    [XmlArray("MoviesSlots")]
    [XmlArrayItem("BrowseCategorySlot")]
    public List<BrowseCategorySlot> MoviesSlots { get; set; }

    /// <summary>
    /// Gets or sets Series tab slots.
    /// </summary>
    [JsonPropertyName("seriesSlots")]
    [XmlArray("SeriesSlots")]
    [XmlArrayItem("BrowseCategorySlot")]
    public List<BrowseCategorySlot> SeriesSlots { get; set; }

    /// <summary>
    /// Gets or sets the TMDB API key (server-only; never sent to clients).
    /// </summary>
    [JsonPropertyName("tmdbApiKey")]
    public string TmdbApiKey { get; set; }

    /// <summary>
    /// Gets or sets the TheTVDB v4 API key (server-only; never sent to clients).
    /// Used for official series franchise lists.
    /// </summary>
    [JsonPropertyName("tvdbApiKey")]
    public string TvdbApiKey { get; set; }

    /// <summary>
    /// Gets or sets the TheTVDB subscriber PIN (server-only).
    /// Required for user-supported v4 API keys; omit for project keys that do not need a PIN.
    /// </summary>
    [JsonPropertyName("tvdbPin")]
    public string TvdbPin { get; set; }

    /// <summary>
    /// Gets or sets manual genre merges for names automatic matching does not recognise.
    /// </summary>
    [JsonPropertyName("genreMerges")]
    [XmlArray("GenreMerges")]
    [XmlArrayItem("GenreMerge")]
    public List<GenreMerge> GenreMerges { get; set; }

    /// <summary>
    /// Builds the DTO consumed by FinStream clients (layout only, no API key).
    /// Empty or all-None lists fall back to defaults (XML save often leaves empty lists).
    /// </summary>
    public BrowseTabConfigurationDto ToBrowseConfig() =>
        new()
        {
            HomeSlots = CoalesceSlots(HomeSlots, DefaultSlots.Home()),
            MoviesSlots = CoalesceSlots(MoviesSlots, DefaultSlots.Movies()),
            SeriesSlots = CoalesceSlots(SeriesSlots, DefaultSlots.Series()),
        };

    private static List<BrowseCategorySlot> CoalesceSlots(
        List<BrowseCategorySlot>? slots,
        List<BrowseCategorySlot> defaults)
    {
        if (slots is null || slots.Count == 0)
        {
            return defaults;
        }

        if (slots.All(s => s.Kind == AppBrowseRowKind.None))
        {
            return defaults;
        }

        return slots;
    }
}
