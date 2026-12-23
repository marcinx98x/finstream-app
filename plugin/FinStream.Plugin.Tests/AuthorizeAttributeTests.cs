using System.Reflection;
using Jellyfin.Plugin.FinStream.Api;
using MediaBrowser.Common.Api;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Xunit;

namespace Jellyfin.Plugin.FinStream.Tests;

/// <summary>
/// Ensures companion endpoints stay authenticated and admin-only refresh/status stay elevated.
/// </summary>
public sealed class AuthorizeAttributeTests
{
    [Theory]
    [InlineData(nameof(FinStreamController.Ping))]
    [InlineData(nameof(FinStreamController.BrowseConfig))]
    [InlineData(nameof(FinStreamController.Genres))]
    [InlineData(nameof(FinStreamController.Top10))]
    [InlineData(nameof(FinStreamController.MovieSimilar))]
    [InlineData(nameof(FinStreamController.MovieCollection))]
    [InlineData(nameof(FinStreamController.SeriesCollection))]
    [InlineData(nameof(FinStreamController.MovieCollections))]
    public void CompanionEndpoints_RequireAuthorize_WithoutElevation(string methodName)
    {
        var method = typeof(FinStreamController).GetMethod(methodName);
        Assert.NotNull(method);

        var attrs = method!.GetCustomAttributes<AuthorizeAttribute>(inherit: true).ToList();
        Assert.NotEmpty(attrs);
        Assert.DoesNotContain(attrs, a => a.Policy == Policies.RequiresElevation);
        Assert.Empty(method.GetCustomAttributes<AllowAnonymousAttribute>(inherit: true));
    }

    [Theory]
    [InlineData(nameof(FinStreamController.RefreshTop10))]
    [InlineData(nameof(FinStreamController.Top10Status))]
    [InlineData(nameof(FinStreamController.PluginUpdate))]
    [InlineData(nameof(FinStreamController.InstallPluginUpdate))]
    public void AdminEndpoints_RequireElevationPolicy(string methodName)
    {
        var method = typeof(FinStreamController).GetMethod(methodName);
        Assert.NotNull(method);

        var attrs = method!.GetCustomAttributes<AuthorizeAttribute>(inherit: true).ToList();
        Assert.Contains(attrs, a => a.Policy == Policies.RequiresElevation);
    }

    [Fact]
    public void Controller_ProducesJsonOnly()
    {
        var produces = typeof(FinStreamController).GetCustomAttribute<ProducesAttribute>();
        Assert.NotNull(produces);
        Assert.Contains("application/json", produces!.ContentTypes);
    }
}
