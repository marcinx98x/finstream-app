using System;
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
        // Empty, not DefaultSlots. XmlSerializer appends file items onto whatever is
        // already in the list, so pre-filled defaults were duplicated on every server start.
        HomeSlots = [];
        MoviesSlots = [];
        SeriesSlots = [];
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
    public BrowseTabConfigurationDto ToBrowseConfig()
    {
        CollapseRepeatedSlotCopies();
        return new BrowseTabConfigurationDto
        {
            HomeSlots = CoalesceSlots(HomeSlots, DefaultSlots.Home()),
            MoviesSlots = CoalesceSlots(MoviesSlots, DefaultSlots.Movies()),
            SeriesSlots = CoalesceSlots(SeriesSlots, DefaultSlots.Series()),
        };
    }

    /// <summary>
    /// Drops a slot list that is the same sequence repeated 2, 3, 4, … times.
    /// Restart used to prepend defaults onto the saved list; saving that wrote the copy into XML.
    /// Two different rows of the same kind (two genres, two countries) are left alone.
    /// </summary>
    public void CollapseRepeatedSlotCopies()
    {
        HomeSlots = CollapseRepeated(HomeSlots);
        MoviesSlots = CollapseRepeated(MoviesSlots);
        SeriesSlots = CollapseRepeated(SeriesSlots);
    }

    private static List<BrowseCategorySlot> CollapseRepeated(List<BrowseCategorySlot>? slots)
    {
        if (slots is null || slots.Count < 2)
        {
            return slots ?? [];
        }

        var count = slots.Count;
        for (var period = 1; period <= count / 2; period++)
        {
            if (count % period != 0)
            {
                continue;
            }

            var repeats = true;
            for (var i = period; i < count; i++)
            {
                if (!SameSlot(slots[i], slots[i % period]))
                {
                    repeats = false;
                    break;
                }
            }

            if (repeats)
            {
                return slots.GetRange(0, period);
            }
        }

        return slots;
    }

    private static bool SameSlot(BrowseCategorySlot a, BrowseCategorySlot b) =>
        a.Kind == b.Kind
        && string.Equals(a.GenreName, b.GenreName, StringComparison.Ordinal)
        && string.Equals(a.GenreKey, b.GenreKey, StringComparison.Ordinal)
        && string.Equals(a.CountryName, b.CountryName, StringComparison.Ordinal)
        && string.Equals(a.CollectionName, b.CollectionName, StringComparison.Ordinal)
        && string.Equals(a.CustomDisplayName, b.CustomDisplayName, StringComparison.Ordinal);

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
