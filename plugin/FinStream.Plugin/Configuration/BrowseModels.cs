using System;
using System.Collections.Generic;
using System.Text.Json.Serialization;

namespace Jellyfin.Plugin.FinStream.Configuration;

/// <summary>
/// Row kind identifiers — must match FinStream Kotlin <c>AppBrowseRowKind</c> names.
/// </summary>
[JsonConverter(typeof(JsonStringEnumConverter))]
public enum AppBrowseRowKind
{
    None,
    ContinueWatching,
    MyList,
    BecauseYouWatched,
    Popular,
    Top10,
    TopRated,
    Uhd,
    New,
    NewMovies,
    NewSeries,
    RecentlyAdded,
    Polish,
    Country,
    Documentaries,
    GenreAuto,
    Genre,
    Collection,
    MovieCollections,
    AllMovies,
    AllSeries,
}

/// <summary>
/// Single browse row slot — must match FinStream Kotlin <c>BrowseCategorySlot</c>.
/// </summary>
public class BrowseCategorySlot
{
    /// <summary>
    /// Gets or sets the row kind.
    /// </summary>
    [JsonPropertyName("kind")]
    public AppBrowseRowKind Kind { get; set; } = AppBrowseRowKind.None;

    /// <summary>
    /// Gets or sets an explicit genre name when <see cref="Kind"/> is <see cref="AppBrowseRowKind.Genre"/>.
    /// </summary>
    [JsonPropertyName("genreName")]
    public string? GenreName { get; set; }

    /// <summary>
    /// Gets or sets the merged genre group key from <c>GET /FinStream/Genres</c> (e.g. <c>tmdb:35</c>).
    /// <see cref="GenreName"/> stays filled for clients that predate genre groups.
    /// </summary>
    [JsonPropertyName("genreKey")]
    public string? GenreKey { get; set; }

    /// <summary>
    /// Gets or sets a canonical country id when <see cref="Kind"/> is <see cref="AppBrowseRowKind.Country"/>
    /// (e.g. poland, united_kingdom).
    /// </summary>
    [JsonPropertyName("countryName")]
    public string? CountryName { get; set; }

    /// <summary>
    /// Gets or sets a Jellyfin BoxSet name when <see cref="Kind"/> is <see cref="AppBrowseRowKind.Collection"/>.
    /// </summary>
    [JsonPropertyName("collectionName")]
    public string? CollectionName { get; set; }

    /// <summary>
    /// Gets or sets an optional custom display name for the row.
    /// </summary>
    [JsonPropertyName("customDisplayName")]
    public string? CustomDisplayName { get; set; }
}

/// <summary>
/// Admin override: put a Jellyfin genre name into another genre group.
/// </summary>
public class GenreMerge
{
    /// <summary>
    /// Gets or sets the Jellyfin genre name as it appears in the library.
    /// </summary>
    [JsonPropertyName("name")]
    public string Name { get; set; } = string.Empty;

    /// <summary>
    /// Gets or sets the target group key (e.g. <c>tmdb:35</c>).
    /// </summary>
    [JsonPropertyName("targetKey")]
    public string TargetKey { get; set; } = string.Empty;
}

/// <summary>
/// Browse layout for Home / Movies / Series — must match FinStream Kotlin client config.
/// </summary>
public class BrowseTabConfigurationDto
{
    /// <summary>
    /// Gets or sets Home tab slots.
    /// </summary>
    [JsonPropertyName("homeSlots")]
    public List<BrowseCategorySlot> HomeSlots { get; set; } = DefaultSlots.Home();

    /// <summary>
    /// Gets or sets Movies tab slots.
    /// </summary>
    [JsonPropertyName("moviesSlots")]
    public List<BrowseCategorySlot> MoviesSlots { get; set; } = DefaultSlots.Movies();

    /// <summary>
    /// Gets or sets Series tab slots.
    /// </summary>
    [JsonPropertyName("seriesSlots")]
    public List<BrowseCategorySlot> SeriesSlots { get; set; } = DefaultSlots.Series();
}

/// <summary>
/// Ordered Jellyfin item ids returned by Top10 / MovieSimilar endpoints.
/// </summary>
public class FinStreamIdListDto
{
    /// <summary>
    /// Gets or sets the scope (home / movies / series) when applicable.
    /// </summary>
    [JsonPropertyName("scope")]
    public string? Scope { get; set; }

    /// <summary>
    /// Gets or sets last cache update time (UTC).
    /// </summary>
    [JsonPropertyName("updatedAt")]
    public DateTime? UpdatedAt { get; set; }

    /// <summary>
    /// Gets or sets ordered Jellyfin item ids.
    /// </summary>
    [JsonPropertyName("itemIds")]
    public List<string> ItemIds { get; set; } = [];
}

/// <summary>
/// Default layouts matching FinStream client defaults.
/// </summary>
public static class DefaultSlots
{
    private static BrowseCategorySlot Poland() =>
        new() { Kind = AppBrowseRowKind.Country, CountryName = "poland" };

    /// <summary>
    /// Default Home slots.
    /// </summary>
    public static List<BrowseCategorySlot> Home() =>
    [
        new() { Kind = AppBrowseRowKind.ContinueWatching },
        new() { Kind = AppBrowseRowKind.None },
        new() { Kind = AppBrowseRowKind.BecauseYouWatched },
        new() { Kind = AppBrowseRowKind.Top10 },
        new() { Kind = AppBrowseRowKind.TopRated },
        new() { Kind = AppBrowseRowKind.Uhd },
        new() { Kind = AppBrowseRowKind.New },
        Poland(),
        new() { Kind = AppBrowseRowKind.Documentaries },
        new() { Kind = AppBrowseRowKind.GenreAuto },
    ];

    /// <summary>
    /// Default Movies slots.
    /// </summary>
    public static List<BrowseCategorySlot> Movies() =>
    [
        new() { Kind = AppBrowseRowKind.ContinueWatching },
        new() { Kind = AppBrowseRowKind.Top10 },
        new() { Kind = AppBrowseRowKind.NewMovies },
        new() { Kind = AppBrowseRowKind.RecentlyAdded },
        Poland(),
        new() { Kind = AppBrowseRowKind.Documentaries },
        new() { Kind = AppBrowseRowKind.GenreAuto },
    ];

    /// <summary>
    /// Default Series slots.
    /// </summary>
    public static List<BrowseCategorySlot> Series() =>
    [
        new() { Kind = AppBrowseRowKind.ContinueWatching },
        new() { Kind = AppBrowseRowKind.Top10 },
        new() { Kind = AppBrowseRowKind.NewSeries },
        new() { Kind = AppBrowseRowKind.RecentlyAdded },
        Poland(),
        new() { Kind = AppBrowseRowKind.Documentaries },
        new() { Kind = AppBrowseRowKind.GenreAuto },
    ];
}
