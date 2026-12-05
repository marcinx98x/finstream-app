namespace Jellyfin.Plugin.FinStream.Tests;

internal static class FixturePaths
{
    public static string Resolve(params string[] relativeParts)
    {
        var baseDir = AppContext.BaseDirectory;
        var candidates = new[]
        {
            Path.Combine(new[] { baseDir, "fixtures" }.Concat(relativeParts).ToArray()),
            Path.GetFullPath(Path.Combine(
                new[] { baseDir, "..", "..", "..", "..", "..", "tests", "contracts", "fixtures" }
                    .Concat(relativeParts)
                    .ToArray())),
            Path.GetFullPath(Path.Combine(
                new[] { Directory.GetCurrentDirectory(), "tests", "contracts", "fixtures" }
                    .Concat(relativeParts)
                    .ToArray())),
        };

        foreach (var candidate in candidates)
        {
            if (File.Exists(candidate))
            {
                return candidate;
            }
        }

        throw new FileNotFoundException(
            "Contract fixture not found. Tried: " + string.Join(" | ", candidates));
    }
}
