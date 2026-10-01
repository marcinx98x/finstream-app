package com.finstream.shared.repository

import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.CountryAliases
import com.finstream.shared.model.GenreAliases
import com.finstream.shared.model.MediaItem
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.settings.AppBrowseRowKind
import com.finstream.shared.settings.BrowseCategorySlot
import com.finstream.shared.settings.effectiveCountryId
import com.finstream.shared.settings.genreLookup
import com.finstream.shared.settings.isComplete

internal data class HomeBrowseParts(
    val resume: List<MediaItem> = emptyList(),
    val favorites: List<MediaItem> = emptyList(),
    val becauseWatchedRow: ContentRow? = null,
    val popular: List<MediaItem> = emptyList(),
    val top10HomeRow: ContentRow? = null,
    val topRated: List<MediaItem> = emptyList(),
    val uhdRow: ContentRow? = null,
    val newMovies: List<MediaItem> = emptyList(),
    val newSeries: List<MediaItem> = emptyList(),
    val documentaryRow: ContentRow? = null,
    val genreRows: List<ContentRow> = emptyList(),
    val allMoviesRow: ContentRow? = null,
    val allSeriesRow: ContentRow? = null,
)

internal data class BrowseTypeRowParts(
    val resume: List<MediaItem> = emptyList(),
    val top10Row: ContentRow? = null,
    val latest: List<MediaItem> = emptyList(),
    val newByPremiere: List<MediaItem> = emptyList(),
    val documentaryRow: ContentRow? = null,
    val genreRows: List<ContentRow> = emptyList(),
    val catalogRow: ContentRow? = null,
)

internal object BrowseSlotAssembler {
    private const val NEW_ROW_LIMIT = 20

    fun rowsFromHomeSlots(
        slots: List<BrowseCategorySlot>,
        parts: HomeBrowseParts,
        resolvedGenreRows: Map<Int, ContentRow> = emptyMap(),
        resolvedCountryRows: Map<Int, ContentRow> = emptyMap(),
        resolvedCollectionRows: Map<Int, ContentRow> = emptyMap(),
        section: BrowseSection = BrowseSection.Home,
    ): List<ContentRow> = buildList {
        val explicitGenreKeys = explicitGenreCanonicalKeys(slots)
        val genreAutoQueue = ArrayDeque(filteredGenreAutoRows(parts.genreRows, explicitGenreKeys))
        val seenCollectionIds = mutableSetOf<String>()
        slots.forEachIndexed { index, slot ->
            if (!slot.isComplete() || slot.kind == AppBrowseRowKind.None) return@forEachIndexed
            when (slot.kind) {
                AppBrowseRowKind.ContinueWatching -> add(
                    rowOrShell(
                        filled = addContinueWatchingRow(parts.resume),
                        shellId = "continue_watching",
                        shellTitleKey = "row_continue_watching",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.MyList -> add(
                    ContentRow("my_list", "row_my_list", parts.favorites)
                        .withSlotPresentation(slot, section),
                )
                AppBrowseRowKind.BecauseYouWatched -> add(
                    rowOrShell(
                        filled = parts.becauseWatchedRow,
                        shellId = "because_watched",
                        shellTitleKey = "row_because_watched",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.Popular -> Unit
                AppBrowseRowKind.Top10 -> add(
                    rowOrShell(
                        filled = parts.top10HomeRow,
                        shellId = "top_10_home",
                        shellTitleKey = "row_top_10",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.TopRated -> add(
                    ContentRow("top_rated", "row_top_rated", parts.topRated)
                        .withSlotPresentation(slot, section),
                )
                AppBrowseRowKind.Uhd -> add(
                    rowOrShell(
                        filled = parts.uhdRow,
                        shellId = "uhd_home",
                        shellTitleKey = "row_uhd",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.New -> add(
                    ContentRow(
                        "new",
                        "row_new",
                        mergeNewByPremiere(parts.newMovies, parts.newSeries),
                    ).withSlotPresentation(slot, section),
                )
                AppBrowseRowKind.NewMovies -> add(
                    ContentRow("new_movies", "row_new_movies", parts.newMovies)
                        .withSlotPresentation(slot, section),
                )
                AppBrowseRowKind.NewSeries -> add(
                    ContentRow("new_series", "row_new_series", parts.newSeries)
                        .withSlotPresentation(slot, section),
                )
                AppBrowseRowKind.Polish,
                AppBrowseRowKind.Country,
                -> add(
                    rowOrShell(
                        filled = resolvedCountryRows[index],
                        shellId = countryShellId(slot, section, index),
                        shellTitleKey = countryTitleKey(slot),
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.Documentaries -> add(
                    rowOrShell(
                        filled = parts.documentaryRow,
                        shellId = "documentaries_home",
                        shellTitleKey = "row_documentaries",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.GenreAuto -> add(
                    takeNextGenreAutoRow(genreAutoQueue, slot, section, index),
                )
                AppBrowseRowKind.Genre -> add(
                    rowOrShell(
                        filled = resolvedGenreRows[index],
                        shellId = "genre_slot_$index",
                        shellTitleKey = slot.genreName ?: slot.genreLookup().orEmpty(),
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.Collection -> {
                    val row = resolvedCollectionRows[index]
                    if (row != null && !seenCollectionIds.add(row.id)) return@forEachIndexed
                    add(
                        rowOrShell(
                            filled = row,
                            shellId = "collection_slot_$index",
                            shellTitleKey = slot.collectionName.orEmpty(),
                            slot = slot,
                            section = section,
                        ),
                    )
                }
                AppBrowseRowKind.AllMovies -> add(
                    rowOrShell(
                        filled = parts.allMoviesRow,
                        shellId = "all_movies",
                        shellTitleKey = "row_all_movies",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.AllSeries -> add(
                    rowOrShell(
                        filled = parts.allSeriesRow,
                        shellId = "all_series",
                        shellTitleKey = "row_all_series",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.RecentlyAdded,
                AppBrowseRowKind.MovieCollections,
                AppBrowseRowKind.None,
                -> Unit
            }
        }
    }

    fun rowsFromTypeBrowseSlots(
        section: BrowseSection,
        slots: List<BrowseCategorySlot>,
        parts: BrowseTypeRowParts,
        resolvedGenreRows: Map<Int, ContentRow> = emptyMap(),
        resolvedCountryRows: Map<Int, ContentRow> = emptyMap(),
        resolvedCollectionRows: Map<Int, ContentRow> = emptyMap(),
    ): List<ContentRow> = buildList {
        val explicitGenreKeys = explicitGenreCanonicalKeys(slots)
        val genreAutoQueue = ArrayDeque(filteredGenreAutoRows(parts.genreRows, explicitGenreKeys))
        val seenCollectionIds = mutableSetOf<String>()
        slots.forEachIndexed { index, slot ->
            if (!slot.isComplete() || slot.kind == AppBrowseRowKind.None) return@forEachIndexed
            when (slot.kind) {
                AppBrowseRowKind.ContinueWatching -> add(
                    rowOrShell(
                        filled = addContinueWatchingRow(parts.resume),
                        shellId = "continue_watching",
                        shellTitleKey = "row_continue_watching",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.Top10 -> add(
                    rowOrShell(
                        filled = parts.top10Row,
                        shellId = if (section == BrowseSection.Movies) "top_10_movies" else "top_10_series",
                        shellTitleKey = if (section == BrowseSection.Movies) {
                            "row_top_10_movies"
                        } else {
                            "row_top_10_series"
                        },
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.NewMovies -> if (section == BrowseSection.Movies) {
                    add(
                        ContentRow("new_movies", "row_new_movies", parts.newByPremiere)
                            .withSlotPresentation(slot, section),
                    )
                }
                AppBrowseRowKind.NewSeries -> if (section == BrowseSection.Series) {
                    add(
                        ContentRow("new_series", "row_new_series", parts.newByPremiere)
                            .withSlotPresentation(slot, section),
                    )
                }
                AppBrowseRowKind.RecentlyAdded -> add(
                    ContentRow("recently_added", "row_recently_added", parts.latest)
                        .withSlotPresentation(slot, section),
                )
                AppBrowseRowKind.Polish,
                AppBrowseRowKind.Country,
                -> add(
                    rowOrShell(
                        filled = resolvedCountryRows[index],
                        shellId = countryShellId(slot, section, index),
                        shellTitleKey = countryTitleKey(slot),
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.Documentaries -> add(
                    rowOrShell(
                        filled = parts.documentaryRow,
                        shellId = typeBrowseDocumentaryRowId(section),
                        shellTitleKey = "row_documentaries",
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.GenreAuto -> add(
                    takeNextGenreAutoRow(genreAutoQueue, slot, section, index),
                )
                AppBrowseRowKind.Genre -> add(
                    rowOrShell(
                        filled = resolvedGenreRows[index],
                        shellId = "genre_slot_$index",
                        shellTitleKey = slot.genreName ?: slot.genreLookup().orEmpty(),
                        slot = slot,
                        section = section,
                    ),
                )
                AppBrowseRowKind.Collection -> {
                    val row = resolvedCollectionRows[index]
                    if (row != null && !seenCollectionIds.add(row.id)) return@forEachIndexed
                    add(
                        rowOrShell(
                            filled = row,
                            shellId = "collection_slot_$index",
                            shellTitleKey = slot.collectionName.orEmpty(),
                            slot = slot,
                            section = section,
                        ),
                    )
                }
                AppBrowseRowKind.AllMovies -> if (section == BrowseSection.Movies) {
                    add(
                        rowOrShell(
                            filled = parts.catalogRow,
                            shellId = "all_movies",
                            shellTitleKey = "row_all_movies",
                            slot = slot,
                            section = section,
                        ),
                    )
                }
                AppBrowseRowKind.AllSeries -> if (section == BrowseSection.Series) {
                    add(
                        rowOrShell(
                            filled = parts.catalogRow,
                            shellId = "all_series",
                            shellTitleKey = "row_all_series",
                            slot = slot,
                            section = section,
                        ),
                    )
                }
                else -> Unit
            }
        }
    }

    fun mergeNewByPremiere(
        newMovies: List<MediaItem>,
        newSeries: List<MediaItem>,
        limit: Int = NEW_ROW_LIMIT,
    ): List<MediaItem> =
        (newMovies + newSeries)
            .sortedWith(compareByDescending<MediaItem> { premiereSortKey(it.premiereDate) })
            .distinctBy { it.id }
            .take(limit)

    private fun explicitGenreCanonicalKeys(slots: List<BrowseCategorySlot>): Set<String> =
        slots.mapNotNull { slot ->
            if (slot.kind != AppBrowseRowKind.Genre) return@mapNotNull null
            GenreAliases.canonicalKey(slot.genreLookup() ?: return@mapNotNull null)
        }.toSet()

    private fun countryTitleKey(slot: BrowseCategorySlot): String {
        val id = slot.effectiveCountryId() ?: "poland"
        return CountryAliases.rowTitleKey(id)
    }

    private fun countryShellId(slot: BrowseCategorySlot, section: BrowseSection, index: Int): String {
        val id = slot.effectiveCountryId() ?: "unknown"
        val scope = when (section) {
            BrowseSection.Movies -> "Movie"
            BrowseSection.Series -> "Series"
            else -> "home"
        }
        return "country_${id}_${scope}_$index"
    }

    private fun filteredGenreAutoRows(
        genreRows: List<ContentRow>,
        excludedGenreKeys: Set<String>,
    ): List<ContentRow> =
        genreRows.filter { row ->
            val key = GenreAliases.canonicalKey(row.titleKey.ifBlank { row.displayTitle.orEmpty() })
            key.isNotEmpty() && key !in excludedGenreKeys
        }

    private fun takeNextGenreAutoRow(
        queue: ArrayDeque<ContentRow>,
        slot: BrowseCategorySlot,
        section: BrowseSection,
        index: Int,
    ): ContentRow {
        val next = queue.removeFirstOrNull()
        return rowOrShell(
            filled = next,
            shellId = "genre_auto_$index",
            shellTitleKey = next?.titleKey?.takeIf { it.isNotBlank() } ?: "row_genre_auto",
            slot = slot,
            section = section,
        )
    }

    private fun premiereSortKey(premiereDate: String?): Long {
        if (premiereDate.isNullOrBlank()) return Long.MIN_VALUE
        val datePart = premiereDate.substringBefore('T')
        return datePart.replace("-", "").toLongOrNull() ?: Long.MIN_VALUE
    }

    private fun addContinueWatchingRow(items: List<MediaItem>): ContentRow? {
        val deduped = items.distinctBy { it.id }
        if (deduped.isEmpty()) return null
        return ContentRow("continue_watching", "row_continue_watching", deduped)
    }

    private fun typeBrowseDocumentaryRowId(section: BrowseSection): String = when (section) {
        BrowseSection.Movies -> "documentaries_Movie"
        BrowseSection.Series -> "documentaries_Series"
        else -> "documentaries_home"
    }

    private fun rowOrShell(
        filled: ContentRow?,
        shellId: String,
        shellTitleKey: String,
        slot: BrowseCategorySlot,
        section: BrowseSection,
    ): ContentRow {
        val row = filled ?: ContentRow(shellId, shellTitleKey, emptyList())
        return row.withSlotPresentation(slot, section)
    }

    private fun ContentRow.withSlotPresentation(
        slot: BrowseCategorySlot,
        section: BrowseSection,
    ): ContentRow {
        val customTitle = slot.customDisplayName?.trim()?.takeIf { it.isNotBlank() }
        if (customTitle != null) return copy(displayTitle = customTitle)
        return this
    }

}
