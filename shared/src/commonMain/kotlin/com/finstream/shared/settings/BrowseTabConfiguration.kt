package com.finstream.shared.settings

import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.CountryAliases
import com.finstream.shared.model.GenreAliases
import com.finstream.shared.presentation.BrowseSection
import kotlinx.serialization.Serializable

const val MAX_BROWSE_CATEGORY_SLOTS = 30

@Serializable
enum class AppBrowseRowKind {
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
    /** @deprecated Prefer [Country] with countryName=poland; kept for config deserialization. */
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

enum class BrowseCategoryPickerGroup {
    Disabled,
    Rows,
    Genres,
    Countries,
}

data class BrowseCategoryPickerOption(
    val kind: AppBrowseRowKind,
    val label: String,
    val group: BrowseCategoryPickerGroup,
)

@Serializable
data class BrowseCategorySlot(
    val kind: AppBrowseRowKind = AppBrowseRowKind.None,
    val genreName: String? = null,
    val countryName: String? = null,
    val collectionName: String? = null,
    val customDisplayName: String? = null,
    /** Merged genre group key from the plugin (e.g. `tmdb:35`); preferred over [genreName]. */
    val genreKey: String? = null,
)

@Serializable
data class BrowseTabConfiguration(
    val homeSlots: List<BrowseCategorySlot> = defaultHomeSlots(),
    val moviesSlots: List<BrowseCategorySlot> = defaultMoviesSlots(),
    val seriesSlots: List<BrowseCategorySlot> = defaultSeriesSlots(),
) {
    fun slotsFor(section: BrowseSection): List<BrowseCategorySlot> = when (section) {
        BrowseSection.Home -> homeSlots
        BrowseSection.Movies -> moviesSlots
        BrowseSection.Series -> seriesSlots
        BrowseSection.MyList -> emptyList()
        BrowseSection.NewAndHot -> emptyList()
    }

    fun withSlots(section: BrowseSection, slots: List<BrowseCategorySlot>): BrowseTabConfiguration =
        when (section) {
            BrowseSection.Home -> copy(homeSlots = slots.take(MAX_BROWSE_CATEGORY_SLOTS))
            BrowseSection.Movies -> copy(moviesSlots = slots.take(MAX_BROWSE_CATEGORY_SLOTS))
            BrowseSection.Series -> copy(seriesSlots = slots.take(MAX_BROWSE_CATEGORY_SLOTS))
            BrowseSection.MyList -> this
            BrowseSection.NewAndHot -> this
        }
}

fun defaultHomeSlots(): List<BrowseCategorySlot> = listOf(
    BrowseCategorySlot(AppBrowseRowKind.ContinueWatching),
    BrowseCategorySlot(AppBrowseRowKind.None),
    BrowseCategorySlot(AppBrowseRowKind.BecauseYouWatched),
    BrowseCategorySlot(AppBrowseRowKind.Top10),
    BrowseCategorySlot(AppBrowseRowKind.TopRated),
    BrowseCategorySlot(AppBrowseRowKind.Uhd),
    BrowseCategorySlot(AppBrowseRowKind.New),
    BrowseCategorySlot(AppBrowseRowKind.Country, countryName = "poland"),
    BrowseCategorySlot(AppBrowseRowKind.Documentaries),
    BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
)

fun defaultMoviesSlots(): List<BrowseCategorySlot> = listOf(
    BrowseCategorySlot(AppBrowseRowKind.ContinueWatching),
    BrowseCategorySlot(AppBrowseRowKind.Top10),
    BrowseCategorySlot(AppBrowseRowKind.NewMovies),
    BrowseCategorySlot(AppBrowseRowKind.RecentlyAdded),
    BrowseCategorySlot(AppBrowseRowKind.Country, countryName = "poland"),
    BrowseCategorySlot(AppBrowseRowKind.Documentaries),
    BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
)

fun defaultSeriesSlots(): List<BrowseCategorySlot> = listOf(
    BrowseCategorySlot(AppBrowseRowKind.ContinueWatching),
    BrowseCategorySlot(AppBrowseRowKind.Top10),
    BrowseCategorySlot(AppBrowseRowKind.NewSeries),
    BrowseCategorySlot(AppBrowseRowKind.RecentlyAdded),
    BrowseCategorySlot(AppBrowseRowKind.Country, countryName = "poland"),
    BrowseCategorySlot(AppBrowseRowKind.Documentaries),
    BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
)

fun defaultBrowseTabConfiguration(): BrowseTabConfiguration = BrowseTabConfiguration()

private val RETIRED_ROW_KINDS = setOf(
    AppBrowseRowKind.AllMovies,
    AppBrowseRowKind.AllSeries,
    AppBrowseRowKind.MovieCollections,
)

private fun List<BrowseCategorySlot>.dropRetiredKinds(): List<BrowseCategorySlot> =
    filterNot { it.kind in RETIRED_ROW_KINDS }

private fun List<BrowseCategorySlot>.migratePolishToCountry(): List<BrowseCategorySlot> =
    map { slot ->
        if (slot.kind == AppBrowseRowKind.Polish) {
            BrowseCategorySlot(
                kind = AppBrowseRowKind.Country,
                countryName = "poland",
                customDisplayName = slot.customDisplayName,
            )
        } else {
            slot
        }
    }

/** Align saved configs with Nowe / Nowe filmy / Nowe seriale + keep RecentlyAdded. */
fun migrateBrowseTabConfiguration(config: BrowseTabConfiguration): BrowseTabConfiguration =
    config.copy(
        homeSlots = migrateHomeSlots(config.homeSlots).orDefaultIfEmpty(defaultHomeSlots()),
        moviesSlots = migrateTypeSlots(config.moviesSlots, AppBrowseRowKind.NewMovies)
            .orDefaultIfEmpty(defaultMoviesSlots()),
        seriesSlots = migrateTypeSlots(config.seriesSlots, AppBrowseRowKind.NewSeries)
            .orDefaultIfEmpty(defaultSeriesSlots()),
    ).let { migrated ->
        migrated.copy(
            homeSlots = migrated.homeSlots.migratePolishToCountry()
                .dropRetiredKinds()
                .take(MAX_BROWSE_CATEGORY_SLOTS)
                .orDefaultIfEmpty(defaultHomeSlots()),
            moviesSlots = migrated.moviesSlots.migratePolishToCountry()
                .dropRetiredKinds()
                .take(MAX_BROWSE_CATEGORY_SLOTS)
                .orDefaultIfEmpty(defaultMoviesSlots()),
            seriesSlots = migrated.seriesSlots.migratePolishToCountry()
                .dropRetiredKinds()
                .take(MAX_BROWSE_CATEGORY_SLOTS)
                .orDefaultIfEmpty(defaultSeriesSlots()),
        )
    }

/** Empty or all-None layouts from a broken plugin config fall back to app defaults. */
private fun List<BrowseCategorySlot>.orDefaultIfEmpty(defaults: List<BrowseCategorySlot>): List<BrowseCategorySlot> =
    if (isEmpty() || all { it.kind == AppBrowseRowKind.None }) defaults else this

private fun migrateHomeSlots(slots: List<BrowseCategorySlot>): List<BrowseCategorySlot> {
    if (slots.any { it.kind == AppBrowseRowKind.New }) {
        // Drop legacy separate new rows if combined New already present.
        return slots.filterNot {
            it.kind == AppBrowseRowKind.NewMovies || it.kind == AppBrowseRowKind.NewSeries
        }
    }
    val firstNewIndex = slots.indexOfFirst {
        it.kind == AppBrowseRowKind.NewMovies || it.kind == AppBrowseRowKind.NewSeries
    }
    if (firstNewIndex < 0) return slots
    val result = mutableListOf<BrowseCategorySlot>()
    var insertedNew = false
    for (slot in slots) {
        when (slot.kind) {
            AppBrowseRowKind.NewMovies, AppBrowseRowKind.NewSeries -> {
                if (!insertedNew) {
                    result.add(BrowseCategorySlot(AppBrowseRowKind.New))
                    insertedNew = true
                }
            }
            else -> result.add(slot)
        }
    }
    return result
}

/** Preserve Movies/Series layout from plugin; do not invent NewMovies/NewSeries. */
private fun migrateTypeSlots(
    slots: List<BrowseCategorySlot>,
    @Suppress("UNUSED_PARAMETER") newKind: AppBrowseRowKind,
): List<BrowseCategorySlot> = slots

/** Resolved country id for Country / legacy Polish slots. */
fun BrowseCategorySlot.effectiveCountryId(): String? = when (kind) {
    AppBrowseRowKind.Country -> CountryAliases.normalizeId(countryName)
    AppBrowseRowKind.Polish -> "poland"
    else -> null
}

/**
 * Genre to resolve for a Genre slot: the plugin group key when the current catalog knows it,
 * otherwise the saved name (older plugin versions and the built-in alias table).
 */
fun BrowseCategorySlot.genreLookup(): String? {
    val key = genreKey?.trim()?.takeIf { it.isNotEmpty() }
    val name = genreName?.trim()?.takeIf { it.isNotEmpty() }
    if (key != null && GenreAliases.currentCatalog()?.find(key) != null) return key
    return name ?: key
}

fun BrowseCategorySlot.displayLabel(section: BrowseSection? = null): String {
    if (kind == AppBrowseRowKind.None) {
        return AppBrowseCategoryCatalog.label(AppBrowseRowKind.None)
    }
    if (kind == AppBrowseRowKind.Genre) {
        val genre = genreLookup()
        if (genre != null) return GenreAliases.displayName(genre, Strings.language)
    }
    if (kind == AppBrowseRowKind.Collection && !collectionName.isNullOrBlank()) {
        return collectionName
    }
    if (kind == AppBrowseRowKind.Country || kind == AppBrowseRowKind.Polish) {
        val id = effectiveCountryId()
        if (id != null) return CountryAliases.displayName(id, Strings.language)
    }
    return AppBrowseCategoryCatalog.label(kind, section)
}

fun BrowseCategorySlot.isComplete(): Boolean = isBrowseCategorySlotComplete()

fun BrowseCategorySlot.isBrowseCategorySlotComplete(): Boolean =
    when (kind) {
        AppBrowseRowKind.None -> true
        AppBrowseRowKind.Genre -> genreLookup() != null
        AppBrowseRowKind.Country -> effectiveCountryId() != null
        AppBrowseRowKind.Collection -> !collectionName.isNullOrBlank()
        else -> true
    }

object AppBrowseCategoryCatalog {
    private val homeRowKinds = listOf(
        AppBrowseRowKind.ContinueWatching,
        AppBrowseRowKind.MyList,
        AppBrowseRowKind.BecauseYouWatched,
        AppBrowseRowKind.Top10,
        AppBrowseRowKind.TopRated,
        AppBrowseRowKind.Uhd,
        AppBrowseRowKind.New,
        AppBrowseRowKind.Country,
        AppBrowseRowKind.Documentaries,
        AppBrowseRowKind.Collection,
    )

    private val moviesRowKinds = listOf(
        AppBrowseRowKind.ContinueWatching,
        AppBrowseRowKind.Top10,
        AppBrowseRowKind.NewMovies,
        AppBrowseRowKind.RecentlyAdded,
        AppBrowseRowKind.Country,
        AppBrowseRowKind.Documentaries,
        AppBrowseRowKind.Collection,
    )

    private val seriesRowKinds = listOf(
        AppBrowseRowKind.ContinueWatching,
        AppBrowseRowKind.Top10,
        AppBrowseRowKind.NewSeries,
        AppBrowseRowKind.RecentlyAdded,
        AppBrowseRowKind.Country,
        AppBrowseRowKind.Documentaries,
        AppBrowseRowKind.Collection,
    )

    private val genreKinds = listOf(
        AppBrowseRowKind.GenreAuto,
        AppBrowseRowKind.Genre,
    )

    fun pickerOptions(section: BrowseSection): List<BrowseCategoryPickerOption> = buildList {
        add(
            BrowseCategoryPickerOption(
                kind = AppBrowseRowKind.None,
                label = label(AppBrowseRowKind.None),
                group = BrowseCategoryPickerGroup.Disabled,
            ),
        )
        rowKindsFor(section).forEach { kind ->
            add(
                BrowseCategoryPickerOption(
                    kind = kind,
                    label = label(kind, section),
                    group = if (kind == AppBrowseRowKind.Country) {
                        BrowseCategoryPickerGroup.Countries
                    } else {
                        BrowseCategoryPickerGroup.Rows
                    },
                ),
            )
        }
        genreKinds.forEach { kind ->
            add(
                BrowseCategoryPickerOption(
                    kind = kind,
                    label = label(kind, section),
                    group = BrowseCategoryPickerGroup.Genres,
                ),
            )
        }
    }

    fun rowKindsFor(section: BrowseSection): List<AppBrowseRowKind> = when (section) {
        BrowseSection.Home -> homeRowKinds
        BrowseSection.Movies -> moviesRowKinds
        BrowseSection.Series -> seriesRowKinds
        BrowseSection.MyList -> emptyList()
        BrowseSection.NewAndHot -> emptyList()
    }

    fun requiresGenreValue(kind: AppBrowseRowKind): Boolean = kind == AppBrowseRowKind.Genre

    fun requiresCountryValue(kind: AppBrowseRowKind): Boolean = kind == AppBrowseRowKind.Country

    fun requiresCollectionValue(kind: AppBrowseRowKind): Boolean = kind == AppBrowseRowKind.Collection

    fun label(kind: AppBrowseRowKind, section: BrowseSection? = null): String = when (kind) {
        AppBrowseRowKind.None -> Strings.get(Strings.StringKey.CATEGORY_NONE)
        AppBrowseRowKind.ContinueWatching -> Strings.get(Strings.StringKey.CONTINUE_WATCHING)
        AppBrowseRowKind.MyList -> Strings.get(Strings.StringKey.MY_LIST)
        AppBrowseRowKind.BecauseYouWatched -> Strings.get(Strings.StringKey.BECAUSE_YOU_WATCHED_LABEL)
        AppBrowseRowKind.Popular -> Strings.get(Strings.StringKey.POPULAR)
        AppBrowseRowKind.Top10 -> when (section) {
            BrowseSection.Movies -> Strings.get(Strings.StringKey.TOP_10_MOVIES)
            BrowseSection.Series -> Strings.get(Strings.StringKey.TOP_10_SERIES)
            else -> Strings.get(Strings.StringKey.TOP_10)
        }
        AppBrowseRowKind.TopRated -> Strings.get(Strings.StringKey.TOP_RATED)
        AppBrowseRowKind.Uhd -> Strings.get(Strings.StringKey.UHD)
        AppBrowseRowKind.New -> Strings.get(Strings.StringKey.NEW)
        AppBrowseRowKind.NewMovies -> Strings.get(Strings.StringKey.NEW_MOVIES)
        AppBrowseRowKind.NewSeries -> Strings.get(Strings.StringKey.NEW_SERIES)
        AppBrowseRowKind.RecentlyAdded -> Strings.get(Strings.StringKey.RECENTLY_ADDED)
        AppBrowseRowKind.Polish -> Strings.get(Strings.StringKey.POLISH)
        AppBrowseRowKind.Country -> Strings.get(Strings.StringKey.CATEGORY_COUNTRY)
        AppBrowseRowKind.Documentaries -> Strings.get(Strings.StringKey.DOCUMENTARIES)
        AppBrowseRowKind.GenreAuto -> Strings.get(Strings.StringKey.CATEGORY_GENRE_AUTO)
        AppBrowseRowKind.Genre -> Strings.get(Strings.StringKey.CATEGORY_GENRE)
        AppBrowseRowKind.Collection -> Strings.get(Strings.StringKey.CATEGORY_COLLECTION)
        AppBrowseRowKind.MovieCollections -> Strings.get(Strings.StringKey.CATEGORY_NONE)
        AppBrowseRowKind.AllMovies -> Strings.get(Strings.StringKey.ROW_ALL_MOVIES)
        AppBrowseRowKind.AllSeries -> Strings.get(Strings.StringKey.ROW_ALL_SERIES)
    }

    fun includeItemTypesForGenres(section: BrowseSection): String = when (section) {
        BrowseSection.Movies -> "Movie"
        BrowseSection.Series -> "Series"
        BrowseSection.Home -> "Movie,Series"
        BrowseSection.MyList -> "Movie,Series"
        BrowseSection.NewAndHot -> "Movie,Series"
    }
}
