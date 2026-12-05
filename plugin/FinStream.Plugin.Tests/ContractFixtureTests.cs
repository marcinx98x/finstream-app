using System.Text.Json;
using Jellyfin.Plugin.FinStream.Api;
using Jellyfin.Plugin.FinStream.Configuration;
using Jellyfin.Plugin.FinStream.Services;
using Xunit;

namespace Jellyfin.Plugin.FinStream.Tests;

/// <summary>
/// Deserializes golden JSON into plugin DTOs — contract lock between server and clients.
/// </summary>
public sealed class ContractFixtureTests
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true,
    };

    [Fact]
    public void Top10Home_Deserializes()
    {
        var dto = Read<FinStreamController.Top10Response>("finstream", "top10-home.json");
        Assert.Equal("home", dto.Scope);
        Assert.Equal(10, dto.ItemIds.Count);
        Assert.NotNull(dto.UpdatedAt);
    }

    [Fact]
    public void Top10Movies_Deserializes()
    {
        var dto = Read<FinStreamController.Top10Response>("finstream", "top10-movies.json");
        Assert.Equal("movies", dto.Scope);
        Assert.Equal(2, dto.ItemIds.Count);
    }

    [Fact]
    public void Top10Series_Deserializes()
    {
        var dto = Read<FinStreamController.Top10Response>("finstream", "top10-series.json");
        Assert.Equal("series", dto.Scope);
        Assert.Equal(3, dto.ItemIds.Count);
    }

    [Fact]
    public void BrowseConfig_Deserializes()
    {
        var dto = Read<BrowseTabConfigurationDto>("finstream", "browse-config.json");
        Assert.Contains(dto.HomeSlots, s => s.Kind == AppBrowseRowKind.Top10);
        Assert.Contains(dto.HomeSlots, s => s.Kind == AppBrowseRowKind.Country && s.CountryName == "poland");
        Assert.Contains(dto.MoviesSlots, s => s.Kind == AppBrowseRowKind.NewMovies);
        Assert.Contains(dto.SeriesSlots, s => s.Kind == AppBrowseRowKind.NewSeries);
    }

    [Fact]
    public void Genres_Deserializes()
    {
        var dto = Read<GenreCatalogResponse>("finstream", "genres-pl.json");
        Assert.Equal(2, dto.Genres.Count);
        Assert.Equal("tmdb:35", dto.Genres[0].Key);
        Assert.True(dto.Genres[0].Matched);
        Assert.Contains("Komedia", dto.Genres[0].Names);
    }

    [Fact]
    public void MovieSimilar_Deserializes()
    {
        var dto = Read<FinStreamController.MovieSimilarResponse>("finstream", "movie-similar.json");
        Assert.Equal(3, dto.ItemIds.Count);
    }

    [Fact]
    public void MovieCollection_Deserializes()
    {
        var dto = Read<FinStreamController.MovieCollectionResponse>("finstream", "movie-collection.json");
        Assert.Equal("The Matrix Collection", dto.Title);
        Assert.Equal(3, dto.ItemIds.Count);
    }

    [Fact]
    public void SeriesCollection_Deserializes()
    {
        var dto = Read<FinStreamController.MovieCollectionResponse>("finstream", "series-collection.json");
        Assert.Equal("Star Wars Universe", dto.Title);
        Assert.Equal(2, dto.ItemIds.Count);
    }

    [Fact]
    public void Top10StatusAdmin_Deserializes_WithoutRawSecrets()
    {
        var dto = Read<FinStreamController.Top10AdminStatusResponse>("finstream", "top10-status-admin.json");
        Assert.True(dto.Ok);
        Assert.True(dto.HasTmdbKey);
        Assert.True(dto.HasTvdbKey);
        Assert.Equal(10, dto.HomeCount);

        var raw = File.ReadAllText(FixturePaths.Resolve("finstream", "top10-status-admin.json"));
        Assert.DoesNotContain("api_key", raw, StringComparison.OrdinalIgnoreCase);
        Assert.DoesNotContain("secret", raw, StringComparison.OrdinalIgnoreCase);
    }

    [Fact]
    public void SoftFailEmptySimilar_Deserializes()
    {
        var dto = Read<FinStreamController.MovieSimilarResponse>("errors", "movie-similar-empty.json");
        Assert.Empty(dto.ItemIds);
    }

    private static T Read<T>(params string[] parts)
    {
        var json = File.ReadAllText(FixturePaths.Resolve(parts));
        var dto = JsonSerializer.Deserialize<T>(json, JsonOptions);
        Assert.NotNull(dto);
        return dto!;
    }
}
