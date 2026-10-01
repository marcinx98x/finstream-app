using System;
using System.Collections.Generic;
using System.Globalization;
using System.Linq;
using System.Net.Http;
using System.Text;
using System.Text.Json.Serialization;
using System.Threading;
using System.Threading.Tasks;
using Jellyfin.Data.Enums;
using Jellyfin.Plugin.FinStream.Configuration;
using MediaBrowser.Common.Configuration;
using MediaBrowser.Controller.Configuration;
using MediaBrowser.Controller.Entities;
using MediaBrowser.Controller.Library;
using Microsoft.Extensions.Logging;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Builds one genre catalog from the genres that exist in the Jellyfin library.
/// Names that mean the same thing (any language, plurals, provider variants) share a group.
/// External data (TMDB genre lists, <see cref="GenreBuiltinTable"/>, admin merges) only decides
/// grouping — a group is listed only when the library has items with one of its names.
/// </summary>
public sealed class GenreCatalogService
{
    private const string NamePrefix = "name:";

    private static readonly string[] FixedLanguages =
        ["en", "pl", "es", "ru", "de", "fr", "it", "pt", "nl", "cs", "uk", "sv", "tr", "ja"];

    private static readonly TimeSpan ResponseTtl = TimeSpan.FromMinutes(5);
    private static readonly TimeSpan MissingLanguageRetry = TimeSpan.FromHours(6);
    private static readonly object Gate = new();
    private static readonly Dictionary<string, CachedResponse> ResponseCache = new(StringComparer.Ordinal);
    private static readonly Dictionary<string, DateTime> LastFetchAttempt = new(StringComparer.Ordinal);
    private static readonly SemaphoreSlim FetchLock = new(1, 1);
    private static GenreTranslationCacheStore? SharedStore;

    private readonly ILibraryManager _library;
    private readonly IServerConfigurationManager? _serverConfig;
    private readonly TmdbHttpClient _tmdb;
    private readonly GenreTranslationCacheStore _store;
    private readonly ILogger _logger;

    private GenreCatalogService(
        ILibraryManager library,
        IServerConfigurationManager? serverConfig,
        TmdbHttpClient tmdb,
        GenreTranslationCacheStore store,
        ILogger logger)
    {
        _library = library;
        _serverConfig = serverConfig;
        _tmdb = tmdb;
        _store = store;
        _logger = logger;
    }

    /// <summary>
    /// Creates the service from Jellyfin host services (no plugin DI).
    /// </summary>
    public static bool TryCreate(
        IApplicationPaths? paths,
        ILibraryManager? library,
        IHttpClientFactory? httpFactory,
        ILoggerFactory? loggerFactory,
        IServerConfigurationManager? serverConfig,
        out GenreCatalogService service)
    {
        service = null!;
        if (paths is null || library is null || httpFactory is null || loggerFactory is null)
        {
            return false;
        }

        GenreTranslationCacheStore store;
        lock (Gate)
        {
            SharedStore ??= new GenreTranslationCacheStore(paths, loggerFactory.CreateLogger<GenreTranslationCacheStore>());
            store = SharedStore;
        }

        service = new GenreCatalogService(
            library,
            serverConfig,
            new TmdbHttpClient(httpFactory, loggerFactory.CreateLogger<TmdbHttpClient>()),
            store,
            loggerFactory.CreateLogger("Jellyfin.Plugin.FinStream.Genres"));
        return true;
    }

    /// <summary>
    /// Drops cached catalog responses (e.g. after the configuration is saved).
    /// </summary>
    public static void InvalidateCache()
    {
        lock (Gate)
        {
            ResponseCache.Clear();
        }
    }

    /// <summary>
    /// Normalizes a genre name for matching: lowercase, no diacritics, <c>&amp;</c> as "and",
    /// letters and digits only.
    /// </summary>
    public static string Normalize(string? value)
    {
        if (string.IsNullOrWhiteSpace(value))
        {
            return string.Empty;
        }

        var lower = value.Trim().ToLowerInvariant()
            .Replace("ł", "l", StringComparison.Ordinal)
            .Replace("ß", "ss", StringComparison.Ordinal)
            .Replace("&", " and ", StringComparison.Ordinal);
        var decomposed = lower.Normalize(NormalizationForm.FormD);
        var sb = new StringBuilder(decomposed.Length);
        foreach (var c in decomposed)
        {
            if (CharUnicodeInfo.GetUnicodeCategory(c) == UnicodeCategory.NonSpacingMark)
            {
                continue;
            }

            if (char.IsLetterOrDigit(c))
            {
                sb.Append(c);
            }
        }

        return sb.ToString();
    }

    /// <summary>
    /// Returns the catalog, labelled for <paramref name="lang"/> (ISO 639-1; defaults to English).
    /// </summary>
    public async Task<GenreCatalogResponse> GetCatalogAsync(string? lang, CancellationToken cancellationToken)
    {
        var language = NormalizeLanguage(lang) ?? "en";
        var merges = (Plugin.Instance?.Configuration.GenreMerges ?? [])
            .Where(m => !string.IsNullOrWhiteSpace(m.Name) && !string.IsNullOrWhiteSpace(m.TargetKey))
            .ToList();
        var fingerprint = string.Join('\n', merges.Select(m => m.Name.Trim() + "\t" + m.TargetKey.Trim()));

        lock (Gate)
        {
            if (ResponseCache.TryGetValue(language, out var cached)
                && cached.Fingerprint == fingerprint
                && DateTime.UtcNow - cached.CreatedAt < ResponseTtl)
            {
                return cached.Response;
            }
        }

        try
        {
            await EnsureTranslationsAsync(RequiredLanguages(language), force: false, cancellationToken).ConfigureAwait(false);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "FinStream genre translations unavailable; using cached and built-in names");
        }

        var response = Build(language, merges);
        lock (Gate)
        {
            ResponseCache[language] = new CachedResponse(DateTime.UtcNow, fingerprint, response);
        }

        return response;
    }

    /// <summary>
    /// Re-fetches TMDB genre lists for every language the server uses (scheduled task).
    /// </summary>
    public async Task RefreshTranslationsAsync(CancellationToken cancellationToken)
    {
        await EnsureTranslationsAsync(RequiredLanguages(null), force: true, cancellationToken).ConfigureAwait(false);
        InvalidateCache();
    }

    private async Task EnsureTranslationsAsync(IReadOnlyCollection<string> languages, bool force, CancellationToken cancellationToken)
    {
        var apiKey = Plugin.Instance?.Configuration.TmdbApiKey?.Trim();
        if (string.IsNullOrEmpty(apiKey))
        {
            return;
        }

        await FetchLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            var fetched = _store.FetchedLanguages();
            var now = DateTime.UtcNow;
            List<string> toFetch;
            lock (Gate)
            {
                toFetch = languages
                    .Where(l => force
                        || (!fetched.ContainsKey(l)
                            && (!LastFetchAttempt.TryGetValue(l, out var at) || now - at > MissingLanguageRetry)))
                    .ToList();
                foreach (var language in toFetch)
                {
                    LastFetchAttempt[language] = now;
                }
            }

            foreach (var language in toFetch)
            {
                var movie = await _tmdb.GetGenreListAsync(apiKey, "movie", language, cancellationToken).ConfigureAwait(false);
                var tv = await _tmdb.GetGenreListAsync(apiKey, "tv", language, cancellationToken).ConfigureAwait(false);
                _store.Set(language, movie, tv, DateTime.UtcNow);
            }
        }
        finally
        {
            FetchLock.Release();
        }
    }

    private IReadOnlyCollection<string> RequiredLanguages(string? requested)
    {
        var languages = new HashSet<string>(FixedLanguages, StringComparer.Ordinal);
        AddLanguage(languages, requested);
        try
        {
            AddLanguage(languages, _serverConfig?.Configuration?.PreferredMetadataLanguage);
            foreach (var folder in _library.GetVirtualFolders())
            {
                AddLanguage(languages, folder.LibraryOptions?.PreferredMetadataLanguage);
            }
        }
        catch (Exception ex)
        {
            _logger.LogDebug(ex, "FinStream genres: could not read library metadata languages");
        }

        return languages;
    }

    private static void AddLanguage(HashSet<string> languages, string? value)
    {
        var normalized = NormalizeLanguage(value);
        if (normalized is not null)
        {
            languages.Add(normalized);
        }
    }

    private static string? NormalizeLanguage(string? value)
    {
        if (string.IsNullOrWhiteSpace(value))
        {
            return null;
        }

        var code = value.Trim().Split('-', '_')[0].ToLowerInvariant();
        return code.Length is 2 or 3 && code.All(char.IsLetter) ? code : null;
    }

    private GenreCatalogResponse Build(string language, IReadOnlyList<GenreMerge> merges)
    {
        var nameToKey = new Dictionary<string, string>(StringComparer.Ordinal);
        var known = new Dictionary<string, KnownGroup>(StringComparer.Ordinal);

        KnownGroup Known(string key)
        {
            if (!known.TryGetValue(key, out var group))
            {
                group = new KnownGroup();
                known[key] = group;
            }

            return group;
        }

        void Register(string key, string name)
        {
            var normalized = Normalize(name);
            if (normalized.Length == 0)
            {
                return;
            }

            nameToKey.TryAdd(normalized, key);
            Known(key).Aliases.Add(name.Trim());
        }

        foreach (var merge in merges)
        {
            Register(merge.TargetKey.Trim(), merge.Name);
        }

        var translations = _store.Snapshot();
        var orderedLanguages = translations.Keys
            .OrderBy(l => l == "en" ? 0 : l == "pl" ? 1 : 2)
            .ThenBy(l => l, StringComparer.Ordinal);
        foreach (var lang in orderedLanguages)
        {
            var lists = translations[lang];
            foreach (var (id, name) in lists.Movie.Concat(lists.Tv))
            {
                var key = TmdbKey(id);
                Register(key, name);
                Known(key).Labels.TryAdd(lang, name.Trim());
            }
        }

        foreach (var entry in GenreBuiltinTable.Entries)
        {
            Register(entry.Key, entry.English);
            Register(entry.Key, entry.Polish);
            foreach (var variant in entry.Variants)
            {
                Register(entry.Key, variant);
            }

            var group = Known(entry.Key);
            group.Labels.TryAdd("en", entry.English);
            group.Labels.TryAdd("pl", entry.Polish);
        }

        var library = new Dictionary<string, LibraryGroup>(StringComparer.Ordinal);
        CountItems(BaseItemKind.Movie, nameToKey, library, isMovie: true);
        CountItems(BaseItemKind.Series, nameToKey, library, isMovie: false);

        var comparer = StringComparer.Create(CultureInfo.InvariantCulture, ignoreCase: true);
        var genres = new List<GenreGroupDto>(library.Count);
        foreach (var (key, group) in library)
        {
            var names = group.NameCounts
                .OrderByDescending(p => p.Value)
                .ThenBy(p => p.Key, comparer)
                .Select(p => p.Key)
                .ToList();
            if (names.Count == 0)
            {
                continue;
            }

            known.TryGetValue(key, out var info);
            var labels = new Dictionary<string, string>(StringComparer.Ordinal);
            foreach (var lang in new[] { "en", "pl", language }.Distinct())
            {
                if (info is not null && info.Labels.TryGetValue(lang, out var label))
                {
                    labels[lang] = label;
                }
            }

            var aliases = new HashSet<string>(names, StringComparer.OrdinalIgnoreCase);
            if (info is not null)
            {
                aliases.UnionWith(info.Aliases);
                aliases.UnionWith(info.Labels.Values);
            }

            genres.Add(new GenreGroupDto
            {
                Key = key,
                DisplayName = labels.TryGetValue(language, out var display) ? display : names[0],
                Labels = labels,
                Names = names,
                Aliases = aliases.OrderBy(a => a, comparer).ToList(),
                MovieCount = group.MovieCount,
                SeriesCount = group.SeriesCount,
                Matched = !key.StartsWith(NamePrefix, StringComparison.Ordinal),
            });
        }

        genres.Sort((a, b) => comparer.Compare(a.DisplayName, b.DisplayName));
        return new GenreCatalogResponse { Genres = genres };
    }

    private void CountItems(
        BaseItemKind kind,
        IReadOnlyDictionary<string, string> nameToKey,
        Dictionary<string, LibraryGroup> library,
        bool isMovie)
    {
        IReadOnlyList<BaseItem> items;
        try
        {
            items = _library.GetItemList(new InternalItemsQuery
            {
                IncludeItemTypes = [kind],
                Recursive = true,
                IsVirtualItem = false,
            });
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "FinStream genres: library query failed for {Kind}", kind);
            return;
        }

        var itemKeys = new HashSet<string>(StringComparer.Ordinal);
        foreach (var item in items)
        {
            if (item.Genres is null || item.Genres.Length == 0)
            {
                continue;
            }

            itemKeys.Clear();
            foreach (var raw in item.Genres)
            {
                var name = raw?.Trim();
                var normalized = Normalize(name);
                if (string.IsNullOrEmpty(name) || normalized.Length == 0)
                {
                    continue;
                }

                var key = nameToKey.TryGetValue(normalized, out var mapped) ? mapped : NamePrefix + normalized;
                if (!library.TryGetValue(key, out var group))
                {
                    group = new LibraryGroup();
                    library[key] = group;
                }

                group.NameCounts[name] = group.NameCounts.TryGetValue(name, out var count) ? count + 1 : 1;
                itemKeys.Add(key);
            }

            foreach (var key in itemKeys)
            {
                if (isMovie)
                {
                    library[key].MovieCount++;
                }
                else
                {
                    library[key].SeriesCount++;
                }
            }
        }
    }

    private static string TmdbKey(int id) =>
        "tmdb:" + (GenreBuiltinTable.TmdbIdAliases.TryGetValue(id, out var target) ? target : id)
            .ToString(CultureInfo.InvariantCulture);

    private sealed record CachedResponse(DateTime CreatedAt, string Fingerprint, GenreCatalogResponse Response);

    private sealed class KnownGroup
    {
        public Dictionary<string, string> Labels { get; } = new(StringComparer.Ordinal);

        public HashSet<string> Aliases { get; } = new(StringComparer.OrdinalIgnoreCase);
    }

    private sealed class LibraryGroup
    {
        public Dictionary<string, int> NameCounts { get; } = new(StringComparer.OrdinalIgnoreCase);

        public int MovieCount { get; set; }

        public int SeriesCount { get; set; }
    }
}

/// <summary>
/// <c>GET /FinStream/Genres</c> body.
/// </summary>
public sealed class GenreCatalogResponse
{
    /// <summary>
    /// Gets or sets genre groups present in the library, sorted by display name.
    /// </summary>
    [JsonPropertyName("genres")]
    public List<GenreGroupDto> Genres { get; set; } = [];
}

/// <summary>
/// One merged genre.
/// </summary>
public sealed class GenreGroupDto
{
    /// <summary>
    /// Gets or sets the stable group key (<c>tmdb:35</c>, <c>x:sport</c>, or <c>name:…</c> when unmatched).
    /// </summary>
    [JsonPropertyName("key")]
    public string Key { get; set; } = string.Empty;

    /// <summary>
    /// Gets or sets the label in the requested language, else the most-used library name.
    /// </summary>
    [JsonPropertyName("displayName")]
    public string DisplayName { get; set; } = string.Empty;

    /// <summary>
    /// Gets or sets labels by language (en, pl and the requested language when known).
    /// </summary>
    [JsonPropertyName("labels")]
    public Dictionary<string, string> Labels { get; set; } = [];

    /// <summary>
    /// Gets or sets Jellyfin genre names in this group that exist in the library (most items first).
    /// Clients query only these.
    /// </summary>
    [JsonPropertyName("names")]
    public List<string> Names { get; set; } = [];

    /// <summary>
    /// Gets or sets every known spelling of this genre (for matching saved names; may include names absent from the library).
    /// </summary>
    [JsonPropertyName("aliases")]
    public List<string> Aliases { get; set; } = [];

    /// <summary>
    /// Gets or sets the number of movies with this genre.
    /// </summary>
    [JsonPropertyName("movieCount")]
    public int MovieCount { get; set; }

    /// <summary>
    /// Gets or sets the number of series with this genre.
    /// </summary>
    [JsonPropertyName("seriesCount")]
    public int SeriesCount { get; set; }

    /// <summary>
    /// Gets or sets a value indicating whether the genre matched a known group (false = standalone name).
    /// </summary>
    [JsonPropertyName("matched")]
    public bool Matched { get; set; }
}
