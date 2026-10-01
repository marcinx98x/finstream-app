using System.Collections.Generic;

namespace Jellyfin.Plugin.FinStream.Services;

/// <summary>
/// Built-in genre variants keyed by TMDB genre id (or an <c>x:</c> key for genres TMDB lacks).
/// Covers plurals and provider-specific names (TVDB, NFO) that TMDB's official lists never return,
/// and keeps merging working when no TMDB key is configured.
/// </summary>
public static class GenreBuiltinTable
{
    /// <summary>
    /// TMDB TV genres that mean the same as a movie genre; mapped onto the movie key.
    /// </summary>
    public static readonly IReadOnlyDictionary<int, int> TmdbIdAliases = new Dictionary<int, int>
    {
        [10762] = 10751, // TV "Kids" → "Family"
    };

    /// <summary>
    /// Built-in groups.
    /// </summary>
    public static readonly IReadOnlyList<Entry> Entries =
    [
        new("tmdb:28", "Action", "Akcja", "Akcji", "Film akcji", "Filmy akcji", "Action Film", "Acción", "Aktion", "Боевик", "Боевики", "Azione", "Ação"),
        new("tmdb:12", "Adventure", "Przygodowy", "Przygodowe", "Przygoda", "Adventure Film", "Aventura", "Abenteuer", "Aventure", "Приключения", "Avventura"),
        new("tmdb:16", "Animation", "Animacja", "Animowany", "Animowane", "Animated", "Animación", "Мультфильм", "Мультфильмы", "Animazione", "Animação"),
        new("tmdb:35", "Comedy", "Komedia", "Komedie", "Komediowy", "Komediowe", "Comedia", "Komödie", "Comédie", "Комедия", "Комедии", "Commedia", "Comédia"),
        new("tmdb:80", "Crime", "Kryminał", "Kryminały", "Kryminalny", "Kryminalne", "Crime Film", "Crimen", "Krimi", "Policier", "Криминал", "Crimine"),
        new("tmdb:99", "Documentary", "Dokumentalny", "Dokumentalne", "Dokument", "Documentaries", "Documental", "Dokumentarfilm", "Documentaire", "Документальный", "Документальные", "Documentario", "Documentário"),
        new("tmdb:18", "Drama", "Dramat", "Dramaty", "Dramatyczny", "Drame", "Драма", "Dramma"),
        new("tmdb:10751", "Family", "Familijny", "Familijne", "Rodzinny", "Rodzinne", "Kids", "Children", "Dla dzieci", "Familia", "Familie", "Familial", "Семейный", "Famiglia", "Família"),
        new("tmdb:14", "Fantasy", "Fantasy", "Fantastyka", "Fantasía", "Fantastique", "Фэнтези", "Fantasia"),
        new("tmdb:36", "History", "Historyczny", "Historyczne", "Historia", "Historical", "Historie", "Histoire", "История", "Storia", "História"),
        new("tmdb:27", "Horror", "Horror", "Horrory", "Terror", "Épouvante", "Horreur", "Ужасы"),
        new("tmdb:10402", "Music", "Muzyczny", "Muzyczne", "Muzyka", "Musical", "Musical Film", "Música", "Musik", "Musikfilm", "Musique", "Музыка", "Мюзикл", "Musica"),
        new("tmdb:9648", "Mystery", "Tajemnica", "Zagadka", "Misterio", "Mystère", "Детектив", "Mistero", "Mistério"),
        new("tmdb:10749", "Romance", "Romans", "Romanse", "Romantyczny", "Romantic", "Liebesfilm", "Romantik", "Мелодрама", "Romantico"),
        new("tmdb:878", "Science Fiction", "Sci-Fi", "Fantastyka naukowa", "Science-Fiction", "SciFi", "SF", "Ciencia ficción", "Фантастика", "Fantascienza", "Ficção científica"),
        new("tmdb:10770", "TV Movie", "Film TV", "Film telewizyjny", "Película de TV", "TV-Film", "Téléfilm", "Телевизионный фильм"),
        new("tmdb:53", "Thriller", "Thriller", "Thrillery", "Suspense", "Триллер"),
        new("tmdb:10752", "War", "Wojenny", "Wojenne", "War Film", "Bélica", "Kriegsfilm", "Guerre", "Военный", "Guerra"),
        new("tmdb:37", "Western", "Western", "Westerny", "Вестерн"),
        new("tmdb:10759", "Action & Adventure", "Akcja i Przygoda", "Action/Adventure"),
        new("tmdb:10763", "News", "News", "Wiadomości", "Noticias", "Nachrichten", "Новости"),
        new("tmdb:10764", "Reality", "Reality", "Reality TV", "Reality-TV", "Reality Show", "Реалити-шоу"),
        new("tmdb:10765", "Sci-Fi & Fantasy", "Sci-Fi & Fantasy", "Science Fiction & Fantasy"),
        new("tmdb:10766", "Soap", "Opera mydlana", "Soap Opera", "Telenowela", "Telenovela", "Seifenoper", "Мыльная опера"),
        new("tmdb:10767", "Talk", "Talk-show", "Talk Show", "Talkshow"),
        new("tmdb:10768", "War & Politics", "Wojna i Polityka"),
        new("x:sport", "Sport", "Sportowy", "Sports", "Sportowe", "Deporte", "Deportes", "Спорт"),
        new("x:biography", "Biography", "Biograficzny", "Biographical", "Biograficzne", "Biografia", "Biografía", "Biographie", "Биография"),
        new("x:film_noir", "Film Noir", "Film noir", "Noir"),
        new("x:short", "Short", "Krótkometrażowy", "Short Film", "Krótkometrażowe", "Cortometraje", "Kurzfilm", "Court métrage", "Короткометражный"),
        new("x:superhero", "Superhero", "Superbohaterski", "Superbohaterowie", "Superhéroes"),
        new("x:mini_series", "Mini-Series", "Miniserial", "Miniseries", "Mini Series"),
    ];

    /// <summary>
    /// One built-in group: canonical key, English and Polish labels, extra variants.
    /// </summary>
    public sealed class Entry
    {
        /// <summary>
        /// Initializes a new instance of the <see cref="Entry"/> class.
        /// </summary>
        public Entry(string key, string english, string polish, params string[] variants)
        {
            Key = key;
            English = english;
            Polish = polish;
            Variants = variants;
        }

        /// <summary>
        /// Gets the canonical key.
        /// </summary>
        public string Key { get; }

        /// <summary>
        /// Gets the English label.
        /// </summary>
        public string English { get; }

        /// <summary>
        /// Gets the Polish label.
        /// </summary>
        public string Polish { get; }

        /// <summary>
        /// Gets extra variants in any language.
        /// </summary>
        public IReadOnlyList<string> Variants { get; }
    }
}
