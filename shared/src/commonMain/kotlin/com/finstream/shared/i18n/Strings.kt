package com.finstream.shared.i18n

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val code: String) {
    POLISH("pl"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

object Strings {
    private val _language = MutableStateFlow(AppLanguage.ENGLISH)
    val languageFlow: StateFlow<AppLanguage> = _language.asStateFlow()

    var language: AppLanguage
        get() = _language.value
        set(value) {
            _language.value = value
        }

    fun get(key: StringKey, lang: AppLanguage = language): String = when (lang) {
        AppLanguage.POLISH -> polish[key] ?: key.name
        AppLanguage.ENGLISH -> english[key] ?: key.name
    }

    enum class StringKey {
        APP_NAME,
        PLAY,
        MORE_INFO,
        SEARCH,
        MY_LIST,
        RATE,
        I_LIKE_THIS,
        MARK_WATCHED,
        MARK_UNWATCHED,
        HOME,
        SERIES,
        MOVIES,
        LOGIN,
        USERNAME,
        PASSWORD,
        PASSWORD_OPTIONAL,
        SERVER_URL,
        CONNECT,
        TEST_CONNECTION,
        CONNECTION_WORKS,
        CONNECTION_FAILED,
        WHO_IS_WATCHING,
        CHOOSE_YOUR_PROFILE,
        ADD,
        EDIT,
        ADD_PROFILE,
        ADD_ACCOUNT,
        ALREADY_ADDED,
        NO_PUBLIC_ACCOUNTS,
        ADD_ACCOUNT_MANUAL_HINT,
        SWITCH_PROFILE,
        GET_HELP,
        EXIT_APP,
        TV_HELP_MESSAGE,
        CONTINUE_WATCHING,
        NEXT_UP,
        RECENTLY_ADDED,
        NEW_EPISODE,
        BADGE_NEW_SERIES,
        BADGE_NEW_SEASON,
        RECENTLY_WATCHED,
        SIMILAR,
        COLLECTION,
        EPISODES,
        SEASON,
        TYPE_SERIES,
        TYPE_MOVIE,
        SEASON_COUNT_ONE,
        SEASON_COUNT_FEW,
        SEASON_COUNT_MANY,
        NO_EPISODES,
        NO_RESULTS,
        LOADING,
        ERROR_GENERIC,
        RETRY,
        ALLOW_INSECURE,
        LOGOUT,
        RESUME,
        PLAY_FROM_START,
        WATCH_TRAILER,
        SKIP_INTRO,
        SKIP_RECAP,
        SKIP_CREDITS,
        NEXT_EPISODE_IN,
        BINGE_BREAK_TITLE,
        BINGE_BREAK_MESSAGE,
        BINGE_CONTINUE,
        AUDIO_SUBTITLES,
        AUDIO,
        SUBTITLES,
        OK,
        SUBTITLES_OFF,
        PAUSE,
        REWIND,
        FORWARD,
        SEASON_EPISODE,
        GO_TO_SERIES,
        OPEN_IN_PLAYER,
        SEARCH_HINT,
        SEARCH_RECOMMENDATIONS_SUBTITLE,
        BACK,
        CANCEL,
        EXIT_APP_TITLE,
        EXIT_APP_MESSAGE,
        EXIT_APP_CONFIRM,
        FAVORITE_ADD,
        FAVORITE_REMOVE,
        SESSION_EXPIRED,
        REMOVE_PROFILE,
        REMOVE_PROFILE_CONFIRM,
        REMOVE_PROFILE_MESSAGE,
        HD,
        SD,
        FULL_HD,
        CAST,
        TIME_LEFT,
        EPISODE_COUNT,
        PLAY_EPISODE,
        RESUME_EPISODE,
        EPISODES_AND_MORE,
        SIMILAR_AND_MORE,
        TRAILERS_AND_MORE,
        TRAILERS_AND_MORE_ENTRY,
        TRAILERS_COUNT,
        SEASON_EPISODE_COUNT,
        COLLECTION_COUNT,
        SERIES_COLLECTION_COUNT,
        SIMILAR_COUNT,
        POPULAR,
        TOP_RATED,
        TOP_10,
        TOP_10_MOVIES,
        TOP_10_SERIES,
        TOP_10_RANK_MOVIES,
        TOP_10_RANK_SERIES,
        NEW,
        NEW_MOVIES,
        NEW_SERIES,
        BECAUSE_YOU_WATCHED,
        YOU_WILL_LOVE,
        YOU_WILL_LIKE,
        STELLAR_CAST,
        AWARD_WINNING,
        WATCH_AGAIN,
        POLISH,
        DOCUMENTARIES,
        UHD,
        ROW_ALL_MOVIES,
        ROW_ALL_SERIES,
        VIEW_ALL,
        LOADING_MORE,
        CATALOG_COUNT,
        SETTINGS,
        SETTINGS_TAB_SERVER,
        SETTINGS_TAB_API_KEY,
        SETTINGS_TAB_UPDATE,
        TMDB_API_KEY,
        TMDB_API_KEY_HINT,
        TMDB_API_KEY_HELP,
        SAVE,
        SERVER_UPDATED_RELOGIN,
        SETTINGS_SAVED,
        PLAYBACK_SETTINGS,
        STREAMING_QUALITY,
        PLAYBACK_MODE,
        STREAMING_QUALITY_AUTO,
        STREAMING_QUALITY_4K,
        STREAMING_QUALITY_1440,
        STREAMING_QUALITY_1080,
        STREAMING_QUALITY_720,
        STREAMING_QUALITY_480,
        PLAYBACK_MODE_AUTO,
        PLAYBACK_MODE_DIRECT,
        PLAYBACK_MODE_TRANSCODE,
        DEFAULT_AUDIO_LANGUAGE,
        DEFAULT_SUBTITLE_PREFERENCE,
        AUDIO_LANGUAGE_POLISH,
        AUDIO_LANGUAGE_ENGLISH,
        PLAYBACK_SETTINGS_HELP,
        AUTOPLAY_NEXT_EPISODE,
        AUTOPLAY_NEXT_EPISODE_HELP,
        STARTUP_INTRO,
        VIDEO_ENGINE,
        VIDEO_ENGINE_HELP,
        VIDEO_ENGINE_AUTO,
        VIDEO_ENGINE_EXOPLAYER,
        VIDEO_ENGINE_MPV,
        AUDIO_LEVELING,
        AUDIO_LEVELING_HELP,
        AUDIO_LEVELING_OFF,
        AUDIO_LEVELING_LIGHT,
        AUDIO_LEVELING_STRONG,
        FRAME_RATE_MATCHING,
        FRAME_RATE_MATCHING_HELP,
        SCREENSAVER,
        SCREENSAVER_HELP,
        SCREENSAVER_OFF,
        DECODER_MEMORY,
        DECODER_MEMORY_HELP,
        DECODER_MEMORY_VALUE,
        DECODER_MEMORY_CLEARED,
        PLAYBACK_ERROR_SERVER,
        PLAYBACK_ERROR_NETWORK,
        PLAYBACK_ERROR_DECODER,
        PLAYBACK_ERROR_DECODER_NO_FRAME,
        PLAYBACK_ERROR_DECODER_OVERLOAD,
        PLAYBACK_ERROR_DECODER_UNSUPPORTED,
        PLAYBACK_ERROR_MPV_START,
        PLAYBACK_ERROR_MPV_OPEN,
        PLAYBACK_ERROR_VLC_MISSING,
        PLAYBACK_ERROR_VLC_START,
        PLAYBACK_ERROR_HTTP_STATUS,
        PLAYBACK_ERROR_ATTEMPTS,
        LOGIN_FAILED,
        SAVE_FAILED,
        CONNECTION_ERROR,
        PLAYBACK_ATTEMPT_EXOPLAYER,
        PLAYBACK_ATTEMPT_MPV,
        PLAYBACK_ATTEMPT_TRANSCODE,
        SETTINGS_TAB_CATEGORIES,
        CATEGORIES_SERVER_MANAGED,
        TMDB_SERVER_MANAGED,
        CATEGORY_NONE,
        CATEGORY_GENRE_AUTO,
        CATEGORY_GENRE,
        CATEGORY_COUNTRY,
        CATEGORY_COUNTRY_VALUE_LABEL,
        CATEGORY_COLLECTION,
        CATEGORY_COLLECTION_VALUE_LABEL,
        CATEGORY_MOVIE_COLLECTIONS,
        BECAUSE_YOU_WATCHED_LABEL,
        CATEGORY_ROW_NAME_LABEL,
        CATEGORY_TYPE_LABEL,
        CATEGORY_GENRE_VALUE_LABEL,
        ADD_CATEGORY,
        MOVE_UP,
        MOVE_DOWN,
        PICKER_GROUP_DISABLED,
        PICKER_GROUP_ROWS,
        PICKER_GROUP_GENRES,
        SETTING_ON,
        SETTING_OFF,
        EDIT_PROFILES,
        EDIT_PROFILE,
        DONE_EDITING,
        CHILD_PROFILE,
        AGE_RATING,
        AGE_RATING_ALL,
        AGE_RATING_2,
        AGE_RATING_7,
        AGE_RATING_10,
        AGE_RATING_12,
        AGE_RATING_16,
        AGE_RATING_18,
        BLOCK_UNRATED,
        PARENTAL_ADMIN_REQUIRED,
        PROFILE_SAVED,
        PLAY_METHOD_DIRECT_PLAY,
        PLAY_METHOD_DIRECT_STREAM,
        PLAY_METHOD_TRANSCODE,
        NEW_AND_HOT,
        NEW_AND_HOT_ADDED,
        NEW_AND_HOT_EPISODES,
        CLIPS,
        CATEGORIES,
        DOWNLOAD,
        SHARE,
        DOWNLOADS,
        REMOVE_DOWNLOAD,
        NOTIFICATIONS,
        MANAGE_PROFILES,
        APP_SETTINGS,
        APP_LANGUAGE,
        LANGUAGE_POLISH,
        LANGUAGE_ENGLISH,
        SIGN_OUT,
        ACCOUNT,
        PROFILE_LIMIT_REACHED,
        DOWNLOADS_SUBTITLE,
        DOWNLOADS_FOR_YOU_TITLE,
        DOWNLOADS_FOR_YOU_SUBTITLE,
        SET_UP,
        CLIPS_PLACEHOLDER,
        PROFILE,
        RECENTLY_ADDED_MOVIES,
        RECENTLY_ADDED_SERIES,
        RECOMMENDED_MOVIES,
        RECOMMENDED_SERIES,
        TOP_RATED_MOVIES,
        TOP_RATED_SERIES,
        CAST_TO_DEVICE,
        CASTING_TO,
        NO_CAST_TARGETS,
        CAST_SELECT_PROFILE_ON_TV,
        CAST_FAILED,
        CAST_STOP,
        UPDATE_CURRENT,
        UPDATE_AVAILABLE,
        UPDATE_UP_TO_DATE,
        UPDATE_CHECK,
        UPDATE_INSTALL,
        UPDATE_DOWNLOADING,
        UPDATE_PERMISSION_NEEDED,
        UPDATE_CHECKING,
        UPDATE_FAILED,
        UPDATE_CHANGELOG,
        UPDATE_CHANNEL_MISSING,
        PLAYER_VOLUME,
        PLAYER_FULLSCREEN,
        PLAYER_EXIT_FULLSCREEN,
    }

    private val polish = mapOf(
        StringKey.APP_NAME to "FinStream",
        StringKey.PLAY to "Odtwórz",
        StringKey.MORE_INFO to "Więcej informacji",
        StringKey.SEARCH to "Szukaj",
        StringKey.MY_LIST to "Moja lista",
        StringKey.RATE to "Oceń",
        StringKey.I_LIKE_THIS to "Lubię to",
        StringKey.MARK_WATCHED to "Obejrzane",
        StringKey.MARK_UNWATCHED to "Nieobejrzane",
        StringKey.HOME to "Home",
        StringKey.SERIES to "Seriale",
        StringKey.MOVIES to "Filmy",
        StringKey.LOGIN to "Zaloguj się",
        StringKey.USERNAME to "Nazwa użytkownika",
        StringKey.PASSWORD to "Hasło",
        StringKey.PASSWORD_OPTIONAL to "Hasło (opcjonalne)",
        StringKey.SERVER_URL to "Adres serwera Jellyfin",
        StringKey.CONNECT to "Połącz",
        StringKey.TEST_CONNECTION to "Test",
        StringKey.CONNECTION_WORKS to "Działa",
        StringKey.CONNECTION_FAILED to "Nie działa",
        StringKey.WHO_IS_WATCHING to "Kto ogląda?",
        StringKey.CHOOSE_YOUR_PROFILE to "Wybierz profil",
        StringKey.ADD to "Dodaj",
        StringKey.EDIT to "Edytuj",
        StringKey.ADD_PROFILE to "Dodaj konto",
        StringKey.ADD_ACCOUNT to "Dodaj konto",
        StringKey.ALREADY_ADDED to "Już dodane",
        StringKey.NO_PUBLIC_ACCOUNTS to "Brak widocznych kont. W Jellyfin odznacz «Ukryj użytkownika na ekranie logowania» lub zaloguj się jako administrator. Możesz też dodać konto ręcznie (+).",
        StringKey.ADD_ACCOUNT_MANUAL_HINT to "Wpisz nazwę użytkownika i hasło",
        StringKey.SWITCH_PROFILE to "Przełącz profil",
        StringKey.GET_HELP to "Uzyskaj pomoc",
        StringKey.EXIT_APP to "Wyjdź z FinStream",
        StringKey.TV_HELP_MESSAGE to "FinStream to klient Jellyfin. Nawiguj pilotem, a profil zmienisz z menu u góry ekranu.",
        StringKey.CONTINUE_WATCHING to "Kontynuuj oglądanie",
        StringKey.NEXT_UP to "Następny odcinek",
        StringKey.RECENTLY_ADDED to "Ostatnio dodane",
        StringKey.NEW_EPISODE to "Nowy odcinek",
        StringKey.BADGE_NEW_SERIES to "Nowy serial",
        StringKey.BADGE_NEW_SEASON to "Nowy Sezon",
        StringKey.RECENTLY_WATCHED to "Ostatnio oglądane",
        StringKey.SIMILAR to "Podobne tytuły",
        StringKey.COLLECTION to "Kolekcja",
        StringKey.EPISODES to "Odcinki",
        StringKey.SEASON to "Sezon",
        StringKey.TYPE_SERIES to "Serial",
        StringKey.TYPE_MOVIE to "Film",
        StringKey.SEASON_COUNT_ONE to "%d Sezon",
        StringKey.SEASON_COUNT_FEW to "%d Sezony",
        StringKey.SEASON_COUNT_MANY to "%d Sezonów",
        StringKey.NO_EPISODES to "Brak odcinków",
        StringKey.NO_RESULTS to "Brak wyników",
        StringKey.LOADING to "Ładowanie...",
        StringKey.ERROR_GENERIC to "Coś poszło nie tak",
        StringKey.RETRY to "Spróbuj ponownie",
        StringKey.ALLOW_INSECURE to "Zezwól na niezaufane certyfikaty SSL",
        StringKey.LOGOUT to "Wyloguj",
        StringKey.RESUME to "Wznów Odtwarzanie",
        StringKey.PLAY_FROM_START to "Odtwórz od początku",
        StringKey.WATCH_TRAILER to "Zwiastun",
        StringKey.SKIP_INTRO to "Pomiń czołówkę",
        StringKey.SKIP_RECAP to "Pomiń podsumowanie",
        StringKey.SKIP_CREDITS to "Pomiń napisy końcowe",
        StringKey.NEXT_EPISODE_IN to "Następny odcinek za",
        StringKey.BINGE_BREAK_TITLE to "Nadal oglądasz?",
        StringKey.BINGE_BREAK_MESSAGE to "Obejrzałeś 5 odcinków z rzędu.",
        StringKey.BINGE_CONTINUE to "Oglądam dalej",
        StringKey.AUDIO_SUBTITLES to "Audio i napisy",
        StringKey.AUDIO to "Audio",
        StringKey.SUBTITLES to "Napisy",
        StringKey.OK to "OK",
        StringKey.SUBTITLES_OFF to "Wyłączone",
        StringKey.PAUSE to "Pauza",
        StringKey.REWIND to "Cofnij 10 s",
        StringKey.FORWARD to "Przewiń 10 s",
        StringKey.SEASON_EPISODE to "S%d:E%d",
        StringKey.GO_TO_SERIES to "Przejdź do serialu",
        StringKey.OPEN_IN_PLAYER to "Otwórz w odtwarzaczu",
        StringKey.SEARCH_HINT to "Filmy, seriale...",
        StringKey.SEARCH_RECOMMENDATIONS_SUBTITLE to "Twoje rekomendacje wyszukiwania",
        StringKey.BACK to "Wstecz",
        StringKey.CANCEL to "Anuluj",
        StringKey.EXIT_APP_TITLE to "Wyjdź z FinStream?",
        StringKey.EXIT_APP_MESSAGE to "Czy na pewno chcesz zamknąć aplikację?",
        StringKey.EXIT_APP_CONFIRM to "Wyjdź",
        StringKey.FAVORITE_ADD to "Dodaj Do Listy",
        StringKey.FAVORITE_REMOVE to "Usuń Z Listy",
        StringKey.SESSION_EXPIRED to "Sesja wygasła — zaloguj się ponownie",
        StringKey.REMOVE_PROFILE to "Usuń profil",
        StringKey.REMOVE_PROFILE_CONFIRM to "Usuń",
        StringKey.REMOVE_PROFILE_MESSAGE to "Profil zostanie usunięty z tego urządzenia. Konto na serwerze Jellyfin nie zostanie skasowane.",
        StringKey.HD to "HD",
        StringKey.SD to "SD",
        StringKey.FULL_HD to "FULL HD",
        StringKey.CAST to "Obsada",
        StringKey.TIME_LEFT to "%d min pozostało",
        StringKey.EPISODE_COUNT to "%d odcinków",
        StringKey.PLAY_EPISODE to "Odtwórz Sezon %d: Odcinek %d",
        StringKey.RESUME_EPISODE to "Wznów Sezon %d: Odcinek %d",
        StringKey.EPISODES_AND_MORE to "Odcinki I Więcej",
        StringKey.SIMILAR_AND_MORE to "Więcej Podobnych",
        StringKey.TRAILERS_AND_MORE to "Zwiastuny",
        StringKey.TRAILERS_AND_MORE_ENTRY to "Zwiastuny I Więcej",
        StringKey.TRAILERS_COUNT to "%d wideo",
        StringKey.SEASON_EPISODE_COUNT to "%d odcinków",
        StringKey.COLLECTION_COUNT to "%d filmów",
        StringKey.SERIES_COLLECTION_COUNT to "%d seriali",
        StringKey.SIMILAR_COUNT to "%d tytułów",
        StringKey.POPULAR to "Popularne u Ciebie",
        StringKey.TOP_RATED to "Najwyżej oceniane",
        StringKey.TOP_10 to "Top 10 dzisiaj",
        StringKey.TOP_10_MOVIES to "Top 10 filmów dzisiaj",
        StringKey.TOP_10_SERIES to "Top 10 seriali dzisiaj",
        StringKey.TOP_10_RANK_MOVIES to "nr.%d Filmy",
        StringKey.TOP_10_RANK_SERIES to "nr.%d Seriale",
        StringKey.NEW to "Nowe",
        StringKey.NEW_MOVIES to "Nowe filmy",
        StringKey.NEW_SERIES to "Nowe seriale",
        StringKey.BECAUSE_YOU_WATCHED to "Bo oglądałeś %s",
        StringKey.YOU_WILL_LOVE to "Pokochasz to",
        StringKey.YOU_WILL_LIKE to "Polubisz to",
        StringKey.STELLAR_CAST to "Gwiazdorska obsada",
        StringKey.AWARD_WINNING to "Nagrodzony",
        StringKey.WATCH_AGAIN to "Obejrzyj ponownie",
        StringKey.POLISH to "Polskie",
        StringKey.DOCUMENTARIES to "Dokumentalne",
        StringKey.UHD to "UHD",
        StringKey.ROW_ALL_MOVIES to "Wszystkie filmy",
        StringKey.ROW_ALL_SERIES to "Wszystkie seriale",
        StringKey.VIEW_ALL to "Zobacz wszystko",
        StringKey.LOADING_MORE to "Ładowanie...",
        StringKey.CATALOG_COUNT to "%d tytułów",
        StringKey.SETTINGS to "Ustawienia",
        StringKey.SETTINGS_TAB_SERVER to "Serwer",
        StringKey.SETTINGS_TAB_API_KEY to "API Key",
        StringKey.SETTINGS_TAB_UPDATE to "Aktualizacja",
        StringKey.TMDB_API_KEY to "Klucz TMDB API",
        StringKey.TMDB_API_KEY_HINT to "Wklej klucz z themoviedb.org",
        StringKey.TMDB_API_KEY_HELP to "Ranking Top 10 korzysta z TMDB. W bibliotece Jellyfin potrzebne są metadane z ID TMDB.",
        StringKey.SAVE to "Zapisz",
        StringKey.SERVER_UPDATED_RELOGIN to "Adres serwera zapisany. Zaloguj się ponownie.",
        StringKey.SETTINGS_SAVED to "Ustawienia zapisane",
        StringKey.PLAYBACK_SETTINGS to "Odtwarzanie",
        StringKey.STREAMING_QUALITY to "Maksymalna rozdzielczość",
        StringKey.PLAYBACK_MODE to "Tryb odtwarzania",
        StringKey.STREAMING_QUALITY_AUTO to "Auto (bez limitu)",
        StringKey.STREAMING_QUALITY_4K to "4K (2160p)",
        StringKey.STREAMING_QUALITY_1440 to "1440p",
        StringKey.STREAMING_QUALITY_1080 to "1080p",
        StringKey.STREAMING_QUALITY_720 to "720p",
        StringKey.STREAMING_QUALITY_480 to "480p",
        StringKey.PLAYBACK_MODE_AUTO to "Automatyczny",
        StringKey.PLAYBACK_MODE_DIRECT to "Bez transkodowania",
        StringKey.PLAYBACK_MODE_TRANSCODE to "Wymuś transkodowanie",
        StringKey.DEFAULT_AUDIO_LANGUAGE to "Domyślna ścieżka audio",
        StringKey.DEFAULT_SUBTITLE_PREFERENCE to "Domyślne napisy",
        StringKey.AUDIO_LANGUAGE_POLISH to "Polski",
        StringKey.AUDIO_LANGUAGE_ENGLISH to "Angielski",
        StringKey.PLAYBACK_SETTINGS_HELP to "Transkodowanie odbywa się na serwerze Jellyfin. Limit rozdzielczości obniża obciążenie NAS; Auto nie przycina jakości. Tryb automatyczny wybiera direct play, gdy urządzenie obsługuje format.",
        StringKey.AUTOPLAY_NEXT_EPISODE to "Autoodtwarzanie następnego odcinka",
        StringKey.AUTOPLAY_NEXT_EPISODE_HELP to "Po zakończeniu odcinka automatycznie odtwarzaj kolejny w serialu.",
        StringKey.STARTUP_INTRO to "Odtwarzaj intro przy uruchomieniu",
        StringKey.VIDEO_ENGINE to "Silnik odtwarzania",
        StringKey.VIDEO_ENGINE_HELP to
            "Tryb automatyczny startuje na ExoPlayerze i przechodzi na MPV, gdy dekoder telewizora " +
            "odmówi obsługi pliku. MPV wymaga Androida 8.0 lub nowszego.",
        StringKey.VIDEO_ENGINE_AUTO to "Automatyczny",
        StringKey.VIDEO_ENGINE_EXOPLAYER to "Zawsze ExoPlayer",
        StringKey.VIDEO_ENGINE_MPV to "Zawsze MPV",
        StringKey.AUDIO_LEVELING to "Wyrównanie głośności",
        StringKey.AUDIO_LEVELING_HELP to
            "Wyrównuje głośność filmów i zwiastunów do jednego poziomu. Tryb nocny dodatkowo " +
            "ścisza wybuchy i podgłaśnia dialogi. Gdy opcja jest włączona, dźwięk przestrzenny " +
            "jest dekodowany na urządzeniu zamiast trafiać bezpośrednio do amplitunera.",
        StringKey.AUDIO_LEVELING_OFF to "Wyłączone",
        StringKey.AUDIO_LEVELING_LIGHT to "Lekkie",
        StringKey.AUDIO_LEVELING_STRONG to "Mocne (tryb nocny)",
        StringKey.FRAME_RATE_MATCHING to "Dopasuj odświeżanie ekranu",
        StringKey.FRAME_RATE_MATCHING_HELP to
            "Przed startem filmu przełącza częstotliwość telewizora na zgodną z liczbą klatek " +
            "materiału (np. 24 Hz dla filmów kinowych), dzięki czemu obraz nie szarpie. Przy " +
            "przełączaniu ekran może zgasnąć na 1–3 sekundy.",
        StringKey.SCREENSAVER to "Wygaszacz ekranu",
        StringKey.SCREENSAVER_HELP to
            "Po wybranym czasie bez użycia pilota pokazuje pokaz teł filmów i seriali z Twojej " +
            "biblioteki. Dowolny przycisk wraca do aplikacji.",
        StringKey.SCREENSAVER_OFF to "Wyłączony",
        StringKey.DECODER_MEMORY to "Nieobsługiwane kodeki",
        StringKey.DECODER_MEMORY_HELP to
            "Formaty, których dekoder tego urządzenia nie przyjął. Takie pliki od razu trafiają " +
            "do transkodowania na serwerze, bez czekania na nieudaną próbę. Wyczyść listę, jeśli " +
            "coś jest transkodowane niepotrzebnie.",
        StringKey.DECODER_MEMORY_VALUE to "Zapamiętane formaty: %d",
        StringKey.DECODER_MEMORY_CLEARED to "Lista wyczyszczona",
        StringKey.PLAYBACK_ERROR_SERVER to "Serwer odrzucił strumień",
        StringKey.PLAYBACK_ERROR_NETWORK to "Nie udało się pobrać strumienia",
        StringKey.PLAYBACK_ERROR_DECODER to "Urządzenie nie odtworzyło tego pliku",
        StringKey.PLAYBACK_ERROR_DECODER_NO_FRAME to "Dekoder wideo nie wyświetlił obrazu",
        StringKey.PLAYBACK_ERROR_DECODER_OVERLOAD to "Strumień przekracza możliwości dekodera",
        StringKey.PLAYBACK_ERROR_DECODER_UNSUPPORTED to "Brak obsługiwanego dekodera wideo",
        StringKey.PLAYBACK_ERROR_MPV_START to "Nie udało się uruchomić silnika MPV",
        StringKey.PLAYBACK_ERROR_MPV_OPEN to "MPV nie zdołał otworzyć strumienia",
        StringKey.PLAYBACK_ERROR_VLC_MISSING to "Brak bibliotek odtwarzacza w instalacji",
        StringKey.PLAYBACK_ERROR_VLC_START to "Nie udało się uruchomić odtwarzacza",
        StringKey.PLAYBACK_ERROR_HTTP_STATUS to "HTTP %d",
        StringKey.PLAYBACK_ERROR_ATTEMPTS to "Próby: %s",
        StringKey.LOGIN_FAILED to "Logowanie nie powiodło się",
        StringKey.SAVE_FAILED to "Zapis nie powiódł się",
        StringKey.CONNECTION_ERROR to "Połączenie nie powiodło się",
        StringKey.PLAYBACK_ATTEMPT_EXOPLAYER to "ExoPlayer",
        StringKey.PLAYBACK_ATTEMPT_MPV to "MPV",
        StringKey.PLAYBACK_ATTEMPT_TRANSCODE to "transkodowanie",
        StringKey.SETTINGS_TAB_CATEGORIES to "Kategorie",
        StringKey.CATEGORIES_SERVER_MANAGED to
            "Zarządzane na serwerze Jellyfin (wtyczka FinStream). Edycja: Dashboard → Plugins → FinStream.",
        StringKey.TMDB_SERVER_MANAGED to
            "Klucz TMDB jest ustawiony na serwerze (Dashboard → Plugins → FinStream → API).",
        StringKey.CATEGORY_NONE to "Brak",
        StringKey.CATEGORY_GENRE_AUTO to "Gatunek (automatyczny)",
        StringKey.CATEGORY_GENRE to "Gatunek",
        StringKey.CATEGORY_COUNTRY to "Kraj produkcji",
        StringKey.CATEGORY_COUNTRY_VALUE_LABEL to "Kraj",
        StringKey.CATEGORY_COLLECTION to "Kolekcja",
        StringKey.CATEGORY_COLLECTION_VALUE_LABEL to "Nazwa kolekcji",
        StringKey.CATEGORY_MOVIE_COLLECTIONS to "Kolekcje",
        StringKey.BECAUSE_YOU_WATCHED_LABEL to "Bo oglądałeś",
        StringKey.CATEGORY_ROW_NAME_LABEL to "Nazwa rzędu",
        StringKey.CATEGORY_TYPE_LABEL to "Typ kategorii",
        StringKey.CATEGORY_GENRE_VALUE_LABEL to "Gatunek",
        StringKey.ADD_CATEGORY to "Dodaj kategorię",
        StringKey.MOVE_UP to "W górę",
        StringKey.MOVE_DOWN to "W dół",
        StringKey.PICKER_GROUP_DISABLED to "Wyłączone",
        StringKey.PICKER_GROUP_ROWS to "Rzędy",
        StringKey.PICKER_GROUP_GENRES to "Gatunki",
        StringKey.SETTING_ON to "Włączone",
        StringKey.SETTING_OFF to "Wyłączone",
        StringKey.EDIT_PROFILES to "Edytuj profile",
        StringKey.EDIT_PROFILE to "Edytuj profil",
        StringKey.DONE_EDITING to "Gotowe",
        StringKey.CHILD_PROFILE to "Profil dziecka",
        StringKey.AGE_RATING to "Dozwolona kategoria wiekowa",
        StringKey.AGE_RATING_ALL to "Wszystkie",
        StringKey.AGE_RATING_2 to "2+",
        StringKey.AGE_RATING_7 to "7+",
        StringKey.AGE_RATING_10 to "10+",
        StringKey.AGE_RATING_12 to "12+",
        StringKey.AGE_RATING_16 to "16+",
        StringKey.AGE_RATING_18 to "18+",
        StringKey.BLOCK_UNRATED to "Blokuj treści bez ratingu",
        StringKey.PARENTAL_ADMIN_REQUIRED to "Tylko administrator Jellyfin może zmieniać limity wiekowe. Ustaw je w panelu Jellyfin.",
        StringKey.PROFILE_SAVED to "Profil zapisany",
        StringKey.PLAY_METHOD_DIRECT_PLAY to "Direct Play",
        StringKey.PLAY_METHOD_DIRECT_STREAM to "Direct Stream",
        StringKey.PLAY_METHOD_TRANSCODE to "Transkodowanie",
        StringKey.NEW_AND_HOT to "Nowe",
        StringKey.NEW_AND_HOT_ADDED to "Nowo dodane",
        StringKey.NEW_AND_HOT_EPISODES to "Nowe odcinki",
        StringKey.CLIPS to "Clips",
        StringKey.CATEGORIES to "Kategorie",
        StringKey.DOWNLOAD to "Pobierz",
        StringKey.SHARE to "Udostępnij",
        StringKey.DOWNLOADS to "Pobrane",
        StringKey.REMOVE_DOWNLOAD to "Usuń z pobranych",
        StringKey.NOTIFICATIONS to "Powiadomienia",
        StringKey.MANAGE_PROFILES to "Zarządzaj profilami",
        StringKey.APP_SETTINGS to "Ustawienia aplikacji",
        StringKey.APP_LANGUAGE to "Język aplikacji",
        StringKey.LANGUAGE_POLISH to "Polski",
        StringKey.LANGUAGE_ENGLISH to "Angielski",
        StringKey.SIGN_OUT to "Wyloguj się",
        StringKey.ACCOUNT to "Konto",
        StringKey.PROFILE_LIMIT_REACHED to "Możesz dodać maksymalnie 5 profili na tym urządzeniu.",
        StringKey.DOWNLOADS_SUBTITLE to "Filmy i seriale, które pobierzesz, pojawią się tutaj.",
        StringKey.DOWNLOADS_FOR_YOU_TITLE to "Włącz Pobrane dla Ciebie",
        StringKey.DOWNLOADS_FOR_YOU_SUBTITLE to "Będziemy pobierać filmy i seriale specjalnie dla Ciebie, żeby zawsze było co oglądać.",
        StringKey.SET_UP to "Skonfiguruj",
        StringKey.CLIPS_PLACEHOLDER to "Wkrótce",
        StringKey.PROFILE to "Profil",
        StringKey.RECENTLY_ADDED_MOVIES to "Ostatnio dodane filmy",
        StringKey.RECENTLY_ADDED_SERIES to "Ostatnio dodane seriale",
        StringKey.RECOMMENDED_MOVIES to "Polecane filmy",
        StringKey.RECOMMENDED_SERIES to "Polecane seriale",
        StringKey.TOP_RATED_MOVIES to "Najwyżej oceniane filmy",
        StringKey.TOP_RATED_SERIES to "Najwyżej oceniane seriale",
        StringKey.CAST_TO_DEVICE to "Odtwórz na TV",
        StringKey.CASTING_TO to "Odtwarzanie na %s",
        StringKey.NO_CAST_TARGETS to "Brak dostępnego TV. Uruchom FinStream na TV i upewnij się, że ten profil jest zapisany (Kto ogląda).",
        StringKey.CAST_SELECT_PROFILE_ON_TV to "Dodaj ten profil na TV (Kto ogląda), zostaw aplikację włączoną, potem spróbuj ponownie.",
        StringKey.CAST_FAILED to "Nie udało się rzutować na TV",
        StringKey.CAST_STOP to "Zakończ rzutowanie",
        StringKey.UPDATE_CURRENT to "Zainstalowana wersja: %s",
        StringKey.UPDATE_AVAILABLE to "Dostępna nowa wersja: %s",
        StringKey.UPDATE_UP_TO_DATE to "Masz najnowszą wersję",
        StringKey.UPDATE_CHECK to "Sprawdź aktualizację",
        StringKey.UPDATE_INSTALL to "Aktualizuj",
        StringKey.UPDATE_DOWNLOADING to "Pobieranie… %d%%",
        StringKey.UPDATE_PERMISSION_NEEDED to "Zezwól na instalację z nieznanych źródeł, a potem wróć i naciśnij Aktualizuj",
        StringKey.UPDATE_CHECKING to "Sprawdzanie aktualizacji…",
        StringKey.UPDATE_FAILED to "Nie udało się sprawdzić lub pobrać aktualizacji",
        StringKey.UPDATE_CHANGELOG to "Zmiany",
        StringKey.UPDATE_CHANNEL_MISSING to "W latest.json brakuje kanału aktualizacji dla tej aplikacji",
        StringKey.PLAYER_VOLUME to "Głośność",
        StringKey.PLAYER_FULLSCREEN to "Pełny ekran",
        StringKey.PLAYER_EXIT_FULLSCREEN to "Wyjdź z pełnego ekranu",
    )

    private val english = mapOf(
        StringKey.APP_NAME to "FinStream",
        StringKey.PLAY to "Play",
        StringKey.MORE_INFO to "More Info",
        StringKey.SEARCH to "Search",
        StringKey.MY_LIST to "My List",
        StringKey.RATE to "Rate",
        StringKey.I_LIKE_THIS to "I like this",
        StringKey.MARK_WATCHED to "Watched",
        StringKey.MARK_UNWATCHED to "Not watched",
        StringKey.HOME to "Home",
        StringKey.SERIES to "TV Shows",
        StringKey.MOVIES to "Movies",
        StringKey.LOGIN to "Sign In",
        StringKey.USERNAME to "Username",
        StringKey.PASSWORD to "Password",
        StringKey.PASSWORD_OPTIONAL to "Password (optional)",
        StringKey.SERVER_URL to "Jellyfin server URL",
        StringKey.CONNECT to "Connect",
        StringKey.TEST_CONNECTION to "Test",
        StringKey.CONNECTION_WORKS to "Works",
        StringKey.CONNECTION_FAILED to "Not working",
        StringKey.WHO_IS_WATCHING to "Who's watching?",
        StringKey.CHOOSE_YOUR_PROFILE to "Choose your profile",
        StringKey.ADD to "Add",
        StringKey.EDIT to "Edit",
        StringKey.ADD_PROFILE to "Add account",
        StringKey.ADD_ACCOUNT to "Add account",
        StringKey.ALREADY_ADDED to "Already added",
        StringKey.NO_PUBLIC_ACCOUNTS to "No visible accounts. In Jellyfin, uncheck \"Hide this user from login screens\" or sign in as an administrator. You can also add an account manually (+).",
        StringKey.ADD_ACCOUNT_MANUAL_HINT to "Enter username and password",
        StringKey.SWITCH_PROFILE to "Switch profiles",
        StringKey.GET_HELP to "Get Help",
        StringKey.EXIT_APP to "Exit FinStream",
        StringKey.TV_HELP_MESSAGE to "FinStream is a Jellyfin client. Use your remote to navigate; switch profiles from the menu at the top of the screen.",
        StringKey.CONTINUE_WATCHING to "Continue Watching",
        StringKey.NEXT_UP to "Next Up",
        StringKey.RECENTLY_ADDED to "Recently Added",
        StringKey.NEW_EPISODE to "New Episode",
        StringKey.BADGE_NEW_SERIES to "New Series",
        StringKey.BADGE_NEW_SEASON to "New Season",
        StringKey.RECENTLY_WATCHED to "Recently Watched",
        StringKey.SIMILAR to "More Like This",
        StringKey.COLLECTION to "Collection",
        StringKey.EPISODES to "Episodes",
        StringKey.SEASON to "Season",
        StringKey.TYPE_SERIES to "Series",
        StringKey.TYPE_MOVIE to "Movie",
        StringKey.SEASON_COUNT_ONE to "%d Season",
        StringKey.SEASON_COUNT_FEW to "%d Seasons",
        StringKey.SEASON_COUNT_MANY to "%d Seasons",
        StringKey.NO_EPISODES to "No episodes",
        StringKey.NO_RESULTS to "No results",
        StringKey.LOADING to "Loading...",
        StringKey.ERROR_GENERIC to "Something went wrong",
        StringKey.RETRY to "Try again",
        StringKey.ALLOW_INSECURE to "Allow untrusted SSL certificates",
        StringKey.LOGOUT to "Sign out",
        StringKey.RESUME to "Resume Playback",
        StringKey.PLAY_FROM_START to "Play from beginning",
        StringKey.WATCH_TRAILER to "Trailer",
        StringKey.SKIP_INTRO to "Skip Intro",
        StringKey.SKIP_RECAP to "Skip Recap",
        StringKey.SKIP_CREDITS to "Skip Credits",
        StringKey.NEXT_EPISODE_IN to "Next episode in",
        StringKey.BINGE_BREAK_TITLE to "Are you still watching?",
        StringKey.BINGE_BREAK_MESSAGE to "You've watched 5 episodes in a row.",
        StringKey.BINGE_CONTINUE to "Continue watching",
        StringKey.AUDIO_SUBTITLES to "Audio & Subtitles",
        StringKey.AUDIO to "Audio",
        StringKey.SUBTITLES to "Subtitles",
        StringKey.OK to "OK",
        StringKey.SUBTITLES_OFF to "Off",
        StringKey.PAUSE to "Pause",
        StringKey.REWIND to "Rewind 10s",
        StringKey.FORWARD to "Forward 10s",
        StringKey.SEASON_EPISODE to "S%d:E%d",
        StringKey.GO_TO_SERIES to "Go to series",
        StringKey.OPEN_IN_PLAYER to "Open in player",
        StringKey.SEARCH_HINT to "Movies, series...",
        StringKey.SEARCH_RECOMMENDATIONS_SUBTITLE to "Your Search Recommendations",
        StringKey.BACK to "Back",
        StringKey.CANCEL to "Cancel",
        StringKey.EXIT_APP_TITLE to "Exit FinStream?",
        StringKey.EXIT_APP_MESSAGE to "Are you sure you want to exit?",
        StringKey.EXIT_APP_CONFIRM to "Exit",
        StringKey.FAVORITE_ADD to "Add To My List",
        StringKey.FAVORITE_REMOVE to "Remove From My List",
        StringKey.SESSION_EXPIRED to "Session expired — sign in again",
        StringKey.REMOVE_PROFILE to "Remove profile",
        StringKey.REMOVE_PROFILE_CONFIRM to "Remove",
        StringKey.REMOVE_PROFILE_MESSAGE to "Profile will be removed from this device. The Jellyfin account on the server will not be deleted.",
        StringKey.HD to "HD",
        StringKey.SD to "SD",
        StringKey.FULL_HD to "FULL HD",
        StringKey.CAST to "Cast",
        StringKey.TIME_LEFT to "%d min left",
        StringKey.EPISODE_COUNT to "%d Episodes",
        StringKey.PLAY_EPISODE to "Play Season %d: Episode %d",
        StringKey.RESUME_EPISODE to "Resume Season %d: Episode %d",
        StringKey.EPISODES_AND_MORE to "Episodes & More",
        StringKey.SIMILAR_AND_MORE to "More Like This",
        StringKey.TRAILERS_AND_MORE to "Trailers & More",
        StringKey.TRAILERS_AND_MORE_ENTRY to "Trailers & More",
        StringKey.TRAILERS_COUNT to "%d video",
        StringKey.SEASON_EPISODE_COUNT to "%d episodes",
        StringKey.COLLECTION_COUNT to "%d movies",
        StringKey.SERIES_COLLECTION_COUNT to "%d series",
        StringKey.SIMILAR_COUNT to "%d titles",
        StringKey.POPULAR to "Popular on Your Server",
        StringKey.TOP_RATED to "Top Rated",
        StringKey.TOP_10 to "Top 10 Today",
        StringKey.TOP_10_MOVIES to "Top 10 Movies Today",
        StringKey.TOP_10_SERIES to "Top 10 TV Shows Today",
        StringKey.TOP_10_RANK_MOVIES to "No. %d in Movies",
        StringKey.TOP_10_RANK_SERIES to "No. %d in TV Shows",
        StringKey.NEW to "New",
        StringKey.NEW_MOVIES to "New Movies",
        StringKey.NEW_SERIES to "New TV Shows",
        StringKey.BECAUSE_YOU_WATCHED to "Because you watched %s",
        StringKey.YOU_WILL_LOVE to "You'll Love This",
        StringKey.YOU_WILL_LIKE to "You'll Like This",
        StringKey.STELLAR_CAST to "Stellar Cast",
        StringKey.AWARD_WINNING to "Award-Winning",
        StringKey.WATCH_AGAIN to "Watch Again",
        StringKey.POLISH to "Polish",
        StringKey.DOCUMENTARIES to "Documentaries",
        StringKey.UHD to "UHD",
        StringKey.ROW_ALL_MOVIES to "All Movies",
        StringKey.ROW_ALL_SERIES to "All TV Shows",
        StringKey.VIEW_ALL to "View All",
        StringKey.LOADING_MORE to "Loading...",
        StringKey.CATALOG_COUNT to "%d titles",
        StringKey.SETTINGS to "Settings",
        StringKey.SETTINGS_TAB_SERVER to "Server",
        StringKey.SETTINGS_TAB_API_KEY to "API Key",
        StringKey.SETTINGS_TAB_UPDATE to "Update",
        StringKey.TMDB_API_KEY to "TMDB API key",
        StringKey.TMDB_API_KEY_HINT to "Paste key from themoviedb.org",
        StringKey.TMDB_API_KEY_HELP to "Top 10 uses TMDB rankings. Jellyfin library items need TMDB metadata IDs to match.",
        StringKey.SAVE to "Save",
        StringKey.SERVER_UPDATED_RELOGIN to "Server URL saved. Please sign in again.",
        StringKey.SETTINGS_SAVED to "Settings saved",
        StringKey.PLAYBACK_SETTINGS to "Playback",
        StringKey.STREAMING_QUALITY to "Max resolution",
        StringKey.PLAYBACK_MODE to "Playback mode",
        StringKey.STREAMING_QUALITY_AUTO to "Auto (no limit)",
        StringKey.STREAMING_QUALITY_4K to "4K (2160p)",
        StringKey.STREAMING_QUALITY_1440 to "1440p",
        StringKey.STREAMING_QUALITY_1080 to "1080p",
        StringKey.STREAMING_QUALITY_720 to "720p",
        StringKey.STREAMING_QUALITY_480 to "480p",
        StringKey.PLAYBACK_MODE_AUTO to "Automatic",
        StringKey.PLAYBACK_MODE_DIRECT to "Direct play only",
        StringKey.PLAYBACK_MODE_TRANSCODE to "Force transcoding",
        StringKey.DEFAULT_AUDIO_LANGUAGE to "Default audio track",
        StringKey.DEFAULT_SUBTITLE_PREFERENCE to "Default subtitles",
        StringKey.AUDIO_LANGUAGE_POLISH to "Polish",
        StringKey.AUDIO_LANGUAGE_ENGLISH to "English",
        StringKey.PLAYBACK_SETTINGS_HELP to "Transcoding runs on your Jellyfin server. Resolution limit reduces NAS load; Auto does not downscale. Automatic mode uses direct play when your device supports the format.",
        StringKey.AUTOPLAY_NEXT_EPISODE to "Autoplay next episode",
        StringKey.AUTOPLAY_NEXT_EPISODE_HELP to "Automatically play the next episode in a series when one finishes.",
        StringKey.STARTUP_INTRO to "Play intro on startup",
        StringKey.VIDEO_ENGINE to "Playback engine",
        StringKey.VIDEO_ENGINE_HELP to
            "Automatic starts on ExoPlayer and switches to MPV when the TV decoder refuses the " +
            "file. MPV requires Android 8.0 or newer.",
        StringKey.VIDEO_ENGINE_AUTO to "Automatic",
        StringKey.VIDEO_ENGINE_EXOPLAYER to "Always ExoPlayer",
        StringKey.VIDEO_ENGINE_MPV to "Always MPV",
        StringKey.AUDIO_LEVELING to "Volume leveling",
        StringKey.AUDIO_LEVELING_HELP to
            "Brings movies and trailers to one loudness level. Night mode also tames explosions " +
            "and lifts dialogue. While it is on, surround audio is decoded on this device instead " +
            "of being passed straight to an AV receiver.",
        StringKey.AUDIO_LEVELING_OFF to "Off",
        StringKey.AUDIO_LEVELING_LIGHT to "Light",
        StringKey.AUDIO_LEVELING_STRONG to "Strong (night mode)",
        StringKey.FRAME_RATE_MATCHING to "Match display refresh rate",
        StringKey.FRAME_RATE_MATCHING_HELP to
            "Before a video starts, switches the TV refresh rate to match its frame rate " +
            "(for example 24 Hz for films) so motion stays smooth. The screen may go black for " +
            "1–3 seconds while it switches.",
        StringKey.SCREENSAVER to "Screensaver",
        StringKey.SCREENSAVER_HELP to
            "After the selected time without remote input, shows a slideshow of movie and series " +
            "backdrops from your library. Any button returns to the app.",
        StringKey.SCREENSAVER_OFF to "Off",
        StringKey.DECODER_MEMORY to "Unsupported codecs",
        StringKey.DECODER_MEMORY_HELP to
            "Formats this device's decoder has refused. Such files go straight to server-side " +
            "transcoding instead of waiting for another failed attempt. Clear the list if " +
            "something is being transcoded needlessly.",
        StringKey.DECODER_MEMORY_VALUE to "Remembered formats: %d",
        StringKey.DECODER_MEMORY_CLEARED to "List cleared",
        StringKey.PLAYBACK_ERROR_SERVER to "The server refused the stream",
        StringKey.PLAYBACK_ERROR_NETWORK to "Could not fetch the stream",
        StringKey.PLAYBACK_ERROR_DECODER to "This device could not play the file",
        StringKey.PLAYBACK_ERROR_DECODER_NO_FRAME to "Video decoder did not display a frame",
        StringKey.PLAYBACK_ERROR_DECODER_OVERLOAD to "Stream exceeds decoder capabilities",
        StringKey.PLAYBACK_ERROR_DECODER_UNSUPPORTED to "No supported video decoder",
        StringKey.PLAYBACK_ERROR_MPV_START to "Could not start the MPV engine",
        StringKey.PLAYBACK_ERROR_MPV_OPEN to "MPV could not open the stream",
        StringKey.PLAYBACK_ERROR_VLC_MISSING to "Playback libraries are missing from the install",
        StringKey.PLAYBACK_ERROR_VLC_START to "Could not start the player",
        StringKey.PLAYBACK_ERROR_HTTP_STATUS to "HTTP %d",
        StringKey.PLAYBACK_ERROR_ATTEMPTS to "Attempts: %s",
        StringKey.LOGIN_FAILED to "Login failed",
        StringKey.SAVE_FAILED to "Save failed",
        StringKey.CONNECTION_ERROR to "Connection failed",
        StringKey.PLAYBACK_ATTEMPT_EXOPLAYER to "ExoPlayer",
        StringKey.PLAYBACK_ATTEMPT_MPV to "MPV",
        StringKey.PLAYBACK_ATTEMPT_TRANSCODE to "transcode",
        StringKey.SETTINGS_TAB_CATEGORIES to "Categories",
        StringKey.CATEGORIES_SERVER_MANAGED to
            "Managed on the Jellyfin server (FinStream plugin). Edit in Dashboard → Plugins → FinStream.",
        StringKey.TMDB_SERVER_MANAGED to
            "TMDB key is set on the server (Dashboard → Plugins → FinStream → API).",
        StringKey.CATEGORY_NONE to "None",
        StringKey.CATEGORY_GENRE_AUTO to "Genre (automatic)",
        StringKey.CATEGORY_GENRE to "Genre",
        StringKey.CATEGORY_COUNTRY to "Production country",
        StringKey.CATEGORY_COUNTRY_VALUE_LABEL to "Country",
        StringKey.CATEGORY_COLLECTION to "Collection",
        StringKey.CATEGORY_COLLECTION_VALUE_LABEL to "Collection name",
        StringKey.CATEGORY_MOVIE_COLLECTIONS to "Collections",
        StringKey.BECAUSE_YOU_WATCHED_LABEL to "Because you watched",
        StringKey.CATEGORY_ROW_NAME_LABEL to "Row name",
        StringKey.CATEGORY_TYPE_LABEL to "Category type",
        StringKey.CATEGORY_GENRE_VALUE_LABEL to "Genre",
        StringKey.ADD_CATEGORY to "Add category",
        StringKey.MOVE_UP to "Move up",
        StringKey.MOVE_DOWN to "Move down",
        StringKey.PICKER_GROUP_DISABLED to "Disabled",
        StringKey.PICKER_GROUP_ROWS to "Rows",
        StringKey.PICKER_GROUP_GENRES to "Genres",
        StringKey.SETTING_ON to "On",
        StringKey.SETTING_OFF to "Off",
        StringKey.EDIT_PROFILES to "Edit profiles",
        StringKey.EDIT_PROFILE to "Edit profile",
        StringKey.DONE_EDITING to "Done",
        StringKey.CHILD_PROFILE to "Kids profile",
        StringKey.AGE_RATING to "Allowed maturity rating",
        StringKey.AGE_RATING_ALL to "All",
        StringKey.AGE_RATING_2 to "2+",
        StringKey.AGE_RATING_7 to "7+",
        StringKey.AGE_RATING_10 to "10+",
        StringKey.AGE_RATING_12 to "12+",
        StringKey.AGE_RATING_16 to "16+",
        StringKey.AGE_RATING_18 to "18+",
        StringKey.BLOCK_UNRATED to "Block unrated content",
        StringKey.PARENTAL_ADMIN_REQUIRED to "Only a Jellyfin administrator can change age limits. Configure them in the Jellyfin dashboard.",
        StringKey.PROFILE_SAVED to "Profile saved",
        StringKey.PLAY_METHOD_DIRECT_PLAY to "Direct Play",
        StringKey.PLAY_METHOD_DIRECT_STREAM to "Direct Stream",
        StringKey.PLAY_METHOD_TRANSCODE to "Transcoding",
        StringKey.NEW_AND_HOT to "New & Hot",
        StringKey.NEW_AND_HOT_ADDED to "Recently Added",
        StringKey.NEW_AND_HOT_EPISODES to "New Episodes",
        StringKey.CLIPS to "Clips",
        StringKey.CATEGORIES to "Categories",
        StringKey.DOWNLOAD to "Download",
        StringKey.SHARE to "Share",
        StringKey.DOWNLOADS to "Downloads",
        StringKey.REMOVE_DOWNLOAD to "Remove download",
        StringKey.NOTIFICATIONS to "Notifications",
        StringKey.MANAGE_PROFILES to "Manage Profiles",
        StringKey.APP_SETTINGS to "App Settings",
        StringKey.APP_LANGUAGE to "App language",
        StringKey.LANGUAGE_POLISH to "Polish",
        StringKey.LANGUAGE_ENGLISH to "English",
        StringKey.SIGN_OUT to "Sign Out",
        StringKey.ACCOUNT to "Account",
        StringKey.PROFILE_LIMIT_REACHED to "You can add up to 5 profiles on this device.",
        StringKey.DOWNLOADS_SUBTITLE to "Movies and shows that you download appear here.",
        StringKey.DOWNLOADS_FOR_YOU_TITLE to "Turn on Downloads for You",
        StringKey.DOWNLOADS_FOR_YOU_SUBTITLE to "We'll download films and series just for you, so you'll always have something to watch.",
        StringKey.SET_UP to "Set up",
        StringKey.CLIPS_PLACEHOLDER to "Coming soon",
        StringKey.PROFILE to "Profile",
        StringKey.RECENTLY_ADDED_MOVIES to "Recently Added Movies",
        StringKey.RECENTLY_ADDED_SERIES to "Recently Added TV Shows",
        StringKey.RECOMMENDED_MOVIES to "Recommended Movies",
        StringKey.RECOMMENDED_SERIES to "Recommended TV Shows",
        StringKey.TOP_RATED_MOVIES to "Top Rated Movies",
        StringKey.TOP_RATED_SERIES to "Top Rated TV Shows",
        StringKey.CAST_TO_DEVICE to "Play on TV",
        StringKey.CASTING_TO to "Playing on %s",
        StringKey.NO_CAST_TARGETS to "No TV available. Open FinStream on your TV and make sure this profile is saved (Who's Watching).",
        StringKey.CAST_SELECT_PROFILE_ON_TV to "Add this profile on the TV (Who's Watching), leave the app open, then try again.",
        StringKey.CAST_FAILED to "Could not cast to TV",
        StringKey.CAST_STOP to "Stop casting",
        StringKey.UPDATE_CURRENT to "Installed version: %s",
        StringKey.UPDATE_AVAILABLE to "New version available: %s",
        StringKey.UPDATE_UP_TO_DATE to "You are up to date",
        StringKey.UPDATE_CHECK to "Check for update",
        StringKey.UPDATE_INSTALL to "Update",
        StringKey.UPDATE_DOWNLOADING to "Downloading… %d%%",
        StringKey.UPDATE_PERMISSION_NEEDED to "Allow installs from unknown sources, then return and tap Update",
        StringKey.UPDATE_CHECKING to "Checking for updates…",
        StringKey.UPDATE_FAILED to "Could not check or download the update",
        StringKey.UPDATE_CHANGELOG to "Changelog",
        StringKey.UPDATE_CHANNEL_MISSING to "latest.json is missing the update channel for this app",
        StringKey.PLAYER_VOLUME to "Volume",
        StringKey.PLAYER_FULLSCREEN to "Full screen",
        StringKey.PLAYER_EXIT_FULLSCREEN to "Exit full screen",
    )

    fun rowTitle(titleKey: String, lang: AppLanguage = language): String = when (titleKey) {
        "row_continue_watching" -> get(StringKey.CONTINUE_WATCHING, lang)
        "row_next_up" -> get(StringKey.NEXT_UP, lang)
        "row_recently_added" -> get(StringKey.RECENTLY_ADDED, lang)
        "row_recently_watched" -> get(StringKey.RECENTLY_WATCHED, lang)
        "row_my_list" -> get(StringKey.MY_LIST, lang)
        "row_popular" -> get(StringKey.POPULAR, lang)
        "row_top_rated" -> get(StringKey.TOP_RATED, lang)
        "row_top_10" -> get(StringKey.TOP_10, lang)
        "row_top_10_movies" -> get(StringKey.TOP_10_MOVIES, lang)
        "row_top_10_series" -> get(StringKey.TOP_10_SERIES, lang)
        "row_new" -> get(StringKey.NEW, lang)
        "row_new_movies" -> get(StringKey.NEW_MOVIES, lang)
        "row_new_series" -> get(StringKey.NEW_SERIES, lang)
        "row_polish" -> get(StringKey.POLISH, lang)
        "row_documentaries" -> get(StringKey.DOCUMENTARIES, lang)
        "row_uhd" -> get(StringKey.UHD, lang)
        "row_all_movies" -> get(StringKey.ROW_ALL_MOVIES, lang)
        "row_all_series" -> get(StringKey.ROW_ALL_SERIES, lang)
        "row_new_and_hot_added" -> get(StringKey.NEW_MOVIES, lang)
        "row_new_and_hot_episodes" -> get(StringKey.NEW_AND_HOT_EPISODES, lang)
        "row_genre_new_movies" -> get(StringKey.NEW_MOVIES, lang)
        "row_genre_new_series" -> get(StringKey.NEW_SERIES, lang)
        "row_genre_recently_added_movies" -> get(StringKey.RECENTLY_ADDED_MOVIES, lang)
        "row_genre_recently_added_series" -> get(StringKey.RECENTLY_ADDED_SERIES, lang)
        "row_genre_recommended_movies" -> get(StringKey.RECOMMENDED_MOVIES, lang)
        "row_genre_recommended_series" -> get(StringKey.RECOMMENDED_SERIES, lang)
        "row_genre_top_rated_movies" -> get(StringKey.TOP_RATED_MOVIES, lang)
        "row_genre_top_rated_series" -> get(StringKey.TOP_RATED_SERIES, lang)
        "row_genre_auto" -> get(StringKey.CATEGORY_GENRE_AUTO, lang)
        "row_movie_collections" -> get(StringKey.CATEGORY_MOVIE_COLLECTIONS, lang)
        "row_because_watched" -> get(StringKey.BECAUSE_YOU_WATCHED_LABEL, lang)
        else -> {
            if (titleKey.startsWith("row_country_")) {
                val id = titleKey.removePrefix("row_country_")
                com.finstream.shared.model.CountryAliases.displayName(id, lang)
            } else {
                titleKey
            }
        }
    }

    /**
     * Resolves a row header for the current [language].
     * Stock catalog labels frozen into [com.finstream.shared.model.ContentRow.displayTitle]
     * (from an older language) are ignored so titles follow language changes without restart.
     * Custom plugin names and dynamic titles (e.g. Because you watched + seed) are kept.
     */
    fun rowDisplayTitle(row: com.finstream.shared.model.ContentRow): String {
        val live = rowTitle(row.titleKey)
        if (row.displayTitle == null && live == row.titleKey && row.id.startsWith("genre_")) {
            return com.finstream.shared.model.GenreAliases.displayName(row.titleKey, language)
        }
        val display = row.displayTitle ?: return live
        if (live == row.titleKey) return display
        if (isFrozenStockRowTitle(row.titleKey, display)) return live
        return display
    }

    private fun isFrozenStockRowTitle(titleKey: String, displayTitle: String): Boolean =
        displayTitle == rowTitle(titleKey, AppLanguage.POLISH) ||
            displayTitle == rowTitle(titleKey, AppLanguage.ENGLISH)

    fun maxPlaybackResolutionLabel(resolution: com.finstream.shared.settings.MaxPlaybackResolution): String =
        when (resolution) {
            com.finstream.shared.settings.MaxPlaybackResolution.AUTO -> get(StringKey.STREAMING_QUALITY_AUTO)
            com.finstream.shared.settings.MaxPlaybackResolution.P2160 -> get(StringKey.STREAMING_QUALITY_4K)
            com.finstream.shared.settings.MaxPlaybackResolution.P1440 -> get(StringKey.STREAMING_QUALITY_1440)
            com.finstream.shared.settings.MaxPlaybackResolution.P1080 -> get(StringKey.STREAMING_QUALITY_1080)
            com.finstream.shared.settings.MaxPlaybackResolution.P720 -> get(StringKey.STREAMING_QUALITY_720)
            com.finstream.shared.settings.MaxPlaybackResolution.P480 -> get(StringKey.STREAMING_QUALITY_480)
        }

    fun playbackModeLabel(mode: com.finstream.shared.settings.PlaybackMode): String = when (mode) {
        com.finstream.shared.settings.PlaybackMode.AUTO -> get(StringKey.PLAYBACK_MODE_AUTO)
        com.finstream.shared.settings.PlaybackMode.DIRECT_ONLY -> get(StringKey.PLAYBACK_MODE_DIRECT)
        com.finstream.shared.settings.PlaybackMode.FORCE_TRANSCODE -> get(StringKey.PLAYBACK_MODE_TRANSCODE)
    }

    fun defaultAudioLanguageLabel(language: com.finstream.shared.settings.DefaultAudioLanguage): String = when (language) {
        com.finstream.shared.settings.DefaultAudioLanguage.POLISH -> get(StringKey.AUDIO_LANGUAGE_POLISH)
        com.finstream.shared.settings.DefaultAudioLanguage.ENGLISH -> get(StringKey.AUDIO_LANGUAGE_ENGLISH)
    }

    fun defaultSubtitlePreferenceLabel(
        preference: com.finstream.shared.settings.DefaultSubtitlePreference,
    ): String = when (preference) {
        com.finstream.shared.settings.DefaultSubtitlePreference.OFF -> get(StringKey.SUBTITLES_OFF)
        com.finstream.shared.settings.DefaultSubtitlePreference.POLISH -> get(StringKey.AUDIO_LANGUAGE_POLISH)
        com.finstream.shared.settings.DefaultSubtitlePreference.ENGLISH -> get(StringKey.AUDIO_LANGUAGE_ENGLISH)
    }

    fun autoplayNextEpisodeLabel(enabled: Boolean): String =
        if (enabled) get(StringKey.SETTING_ON) else get(StringKey.SETTING_OFF)

    fun videoEngineLabel(engine: com.finstream.shared.settings.VideoEngine): String = when (engine) {
        com.finstream.shared.settings.VideoEngine.AUTO -> get(StringKey.VIDEO_ENGINE_AUTO)
        com.finstream.shared.settings.VideoEngine.EXOPLAYER -> get(StringKey.VIDEO_ENGINE_EXOPLAYER)
        com.finstream.shared.settings.VideoEngine.MPV -> get(StringKey.VIDEO_ENGINE_MPV)
    }

    fun audioLevelingLabel(mode: com.finstream.shared.settings.AudioLeveling): String = when (mode) {
        com.finstream.shared.settings.AudioLeveling.OFF -> get(StringKey.AUDIO_LEVELING_OFF)
        com.finstream.shared.settings.AudioLeveling.LIGHT -> get(StringKey.AUDIO_LEVELING_LIGHT)
        com.finstream.shared.settings.AudioLeveling.STRONG -> get(StringKey.AUDIO_LEVELING_STRONG)
    }

    fun screensaverTimeoutLabel(minutes: Int): String =
        if (minutes <= 0) get(StringKey.SCREENSAVER_OFF) else "$minutes min"

    fun settingToggleLabel(enabled: Boolean): String =
        if (enabled) get(StringKey.SETTING_ON) else get(StringKey.SETTING_OFF)

    fun playMethodLabel(method: com.finstream.shared.model.PlayMethod): String = when (method) {
        com.finstream.shared.model.PlayMethod.DirectPlay -> get(StringKey.PLAY_METHOD_DIRECT_PLAY)
        com.finstream.shared.model.PlayMethod.DirectStream -> get(StringKey.PLAY_METHOD_DIRECT_STREAM)
        com.finstream.shared.model.PlayMethod.Transcode -> get(StringKey.PLAY_METHOD_TRANSCODE)
    }

    fun top10RankLabel(rank: Int, itemType: com.finstream.shared.model.JellyfinItemType): String {
        val format = when (itemType) {
            com.finstream.shared.model.JellyfinItemType.Series -> get(StringKey.TOP_10_RANK_SERIES)
            else -> get(StringKey.TOP_10_RANK_MOVIES)
        }
        return format.format(rank)
    }

    fun top10RankLabelForRow(rank: Int, rowTitleKey: String, itemType: com.finstream.shared.model.JellyfinItemType): String? {
        val format = when (rowTitleKey) {
            com.finstream.shared.model.ROW_TOP_10_MOVIES -> get(StringKey.TOP_10_RANK_MOVIES)
            com.finstream.shared.model.ROW_TOP_10_SERIES -> get(StringKey.TOP_10_RANK_SERIES)
            com.finstream.shared.model.ROW_TOP_10 -> return top10RankLabel(rank, itemType)
            else -> return null
        }
        return format.format(rank)
    }

    fun tileFocusBadgeLabel(kind: com.finstream.shared.model.TileFocusBadgeKind): String = when (kind) {
        com.finstream.shared.model.TileFocusBadgeKind.NewEpisode -> get(StringKey.NEW_EPISODE)
        com.finstream.shared.model.TileFocusBadgeKind.RecentlyAdded -> get(StringKey.RECENTLY_ADDED)
        com.finstream.shared.model.TileFocusBadgeKind.Top10 -> get(StringKey.TOP_10)
        com.finstream.shared.model.TileFocusBadgeKind.YouWillLove -> get(StringKey.YOU_WILL_LOVE)
        com.finstream.shared.model.TileFocusBadgeKind.YouWillLike -> get(StringKey.YOU_WILL_LIKE)
        com.finstream.shared.model.TileFocusBadgeKind.StellarCast -> get(StringKey.STELLAR_CAST)
        com.finstream.shared.model.TileFocusBadgeKind.AwardWinning -> get(StringKey.AWARD_WINNING)
        com.finstream.shared.model.TileFocusBadgeKind.WatchAgain -> get(StringKey.WATCH_AGAIN)
    }

    fun compactTileRibbonLabels(): com.finstream.shared.model.CompactTileRibbonLabels =
        com.finstream.shared.model.CompactTileRibbonLabels(
            newEpisode = get(StringKey.NEW_EPISODE),
            newSeason = get(StringKey.BADGE_NEW_SEASON),
            newSeries = get(StringKey.BADGE_NEW_SERIES),
            top10MoviesFormat = get(StringKey.TOP_10_RANK_MOVIES),
            top10SeriesFormat = get(StringKey.TOP_10_RANK_SERIES),
        )
}

fun S(key: Strings.StringKey): String = Strings.get(key)
