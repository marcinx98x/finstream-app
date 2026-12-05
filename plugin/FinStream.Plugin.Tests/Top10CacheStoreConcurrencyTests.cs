using Jellyfin.Plugin.FinStream.Services;
using MediaBrowser.Common.Configuration;
using Microsoft.Extensions.Logging.Abstractions;
using Moq;
using Xunit;

namespace Jellyfin.Plugin.FinStream.Tests;

/// <summary>
/// Concurrent cache Set/Get must not deadlock or throw under sync disk I/O + lock.
/// </summary>
public sealed class Top10CacheStoreConcurrencyTests : IDisposable
{
    private readonly string _dataRoot;

    public Top10CacheStoreConcurrencyTests()
    {
        _dataRoot = Path.Combine(Path.GetTempPath(), "finstream-tests-" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(_dataRoot);
    }

    public void Dispose()
    {
        try
        {
            if (Directory.Exists(_dataRoot))
            {
                Directory.Delete(_dataRoot, recursive: true);
            }
        }
        catch
        {
            // best-effort cleanup
        }
    }

    [Fact]
    public async Task ConcurrentSetAndGet_CompletesWithoutDeadlock()
    {
        var paths = new Mock<IApplicationPaths>();
        paths.SetupGet(p => p.DataPath).Returns(_dataRoot);

        var store = new Top10CacheStore(paths.Object, NullLogger<Top10CacheStore>.Instance);
        var scopes = new[]
        {
            Top10CacheStore.Top10Scope.Home,
            Top10CacheStore.Top10Scope.Movies,
            Top10CacheStore.Top10Scope.Series,
        };

        var writers = Enumerable.Range(0, 40).Select(i => Task.Run(() =>
        {
            var scope = scopes[i % scopes.Length];
            var ids = Enumerable.Range(0, 10).Select(_ => Guid.NewGuid()).ToList();
            store.Set(scope, ids, DateTime.UtcNow);
        }));

        var readers = Enumerable.Range(0, 40).Select(i => Task.Run(() =>
        {
            var scope = scopes[i % scopes.Length];
            _ = store.Get(scope);
            _ = store.IsEmpty(scope);
        }));

        var all = Task.WhenAll(writers.Concat(readers));
        var completed = await Task.WhenAny(all, Task.Delay(TimeSpan.FromSeconds(30)));
        Assert.Same(all, completed);
        await all;

        foreach (var scope in scopes)
        {
            var snap = store.Get(scope);
            Assert.True(snap.ItemIds.Count is 0 or 10);
        }

        var cacheFile = Path.Combine(_dataRoot, "finstream", "top10-cache.json");
        Assert.True(File.Exists(cacheFile));
    }

    [Fact]
    public void TryParseScope_AcceptsKnownValues()
    {
        Assert.True(Top10CacheStore.TryParseScope("home", out var home));
        Assert.Equal(Top10CacheStore.Top10Scope.Home, home);
        Assert.True(Top10CacheStore.TryParseScope("Movies", out var movies));
        Assert.Equal(Top10CacheStore.Top10Scope.Movies, movies);
        Assert.True(Top10CacheStore.TryParseScope("SERIES", out var series));
        Assert.Equal(Top10CacheStore.Top10Scope.Series, series);
        Assert.False(Top10CacheStore.TryParseScope("invalid", out _));
        Assert.False(Top10CacheStore.TryParseScope(null, out _));
    }
}
