package com.finstream.shared.repository

import com.finstream.shared.model.MediaItem

data class MovieCollectionRow(
    val title: String,
    val items: List<MediaItem>,
)

data class CollectionCandidate(
    val id: String,
    val title: String,
    val items: List<MediaItem>,
)

fun sortCollectionMovies(items: List<MediaItem>): List<MediaItem> =
    items.sortedWith(
        compareBy<MediaItem> { premiereSortKey(it.premiereDate) }
            .thenBy { it.productionYear ?: Int.MAX_VALUE }
            .thenBy { it.name.lowercase() },
    )

fun pickBestMovieCollection(candidates: List<CollectionCandidate>): MovieCollectionRow? =
    candidates
        .map { candidate ->
            val sortedItems = sortCollectionMovies(candidate.items)
            candidate.copy(items = sortedItems)
        }
        .filter { it.items.size >= 2 }
        .maxByOrNull { it.items.size }
        ?.let { MovieCollectionRow(title = it.title, items = it.items) }

fun filterBoxSetCandidatesContainingMovie(
    movieId: String,
    candidates: List<CollectionCandidate>,
): List<CollectionCandidate> =
    candidates.filter { candidate ->
        candidate.items.size >= 2 && candidate.items.any { it.id == movieId }
    }

fun buildBoxSetCollectionCandidates(
    movieId: String,
    boxSets: List<Pair<String, String>>,
    containsMovie: Set<String>,
    itemsByBoxSetId: Map<String, List<MediaItem>>,
): List<CollectionCandidate> =
    boxSets.mapNotNull { (boxSetId, title) ->
        if (boxSetId !in containsMovie) return@mapNotNull null
        val items = itemsByBoxSetId[boxSetId].orEmpty()
        if (items.size < 2 || items.none { it.id == movieId }) return@mapNotNull null
        CollectionCandidate(id = boxSetId, title = title, items = items)
    }

fun filterSimilarExcludingCollection(
    similar: List<MediaItem>,
    collectionItems: List<MediaItem>,
): List<MediaItem> {
    if (collectionItems.isEmpty()) return similar
    val collectionIds = collectionItems.map { it.id }.toSet()
    return similar.filter { it.id !in collectionIds }
}

/**
 * Builds a collection row from TMDB parts already matched to library movies.
 * Ensures the opened movie is included, sorts oldest-first, requires at least 2 titles.
 */
fun buildTmdbMovieCollectionRow(
    title: String,
    currentMovie: MediaItem,
    matchedParts: List<MediaItem>,
): MovieCollectionRow? {
    val withCurrent = buildList {
        addAll(matchedParts)
        if (none { it.id == currentMovie.id }) {
            add(currentMovie)
        }
    }.distinctBy { it.id }
    val sorted = sortCollectionMovies(withCurrent)
    if (sorted.size < 2) return null
    val resolvedTitle = title.trim().ifBlank { currentMovie.name }
    return MovieCollectionRow(title = resolvedTitle, items = sorted)
}

/**
 * Picks the official TVDB list with the most library hits (min 2), preferring a smaller
 * TVDB list when hit counts tie. Mirrors plugin series-collection resolve.
 */
data class OfficialSeriesList(
    val listId: Int,
    val title: String,
    val seriesTvdbIds: List<Int>,
)

data class OfficialSeriesListMatch(
    val listId: Int,
    val title: String,
    val itemIds: List<String>,
)

fun pickBestOfficialSeriesList(
    currentItemId: String,
    lists: List<OfficialSeriesList>,
    tvdbToItemId: Map<Int, String>,
): OfficialSeriesListMatch? {
    var best: OfficialSeriesListMatch? = null
    var bestTvdbSize = Int.MAX_VALUE
    for (list in lists) {
        val ids = linkedSetOf<String>()
        for (tvdbId in list.seriesTvdbIds) {
            tvdbToItemId[tvdbId]?.let { ids.add(it) }
        }
        ids.add(currentItemId)
        if (ids.size < 2) continue
        val candidate = OfficialSeriesListMatch(list.listId, list.title.trim(), ids.toList())
        if (best == null ||
            candidate.itemIds.size > best.itemIds.size ||
            (candidate.itemIds.size == best.itemIds.size && list.seriesTvdbIds.size < bestTvdbSize)
        ) {
            best = candidate
            bestTvdbSize = list.seriesTvdbIds.size
        }
    }
    return best
}

private fun premiereSortKey(premiereDate: String?): Long {
    if (premiereDate.isNullOrBlank()) return Long.MAX_VALUE
    val datePart = premiereDate.substringBefore('T')
    val parts = datePart.split('-').mapNotNull { it.toIntOrNull() }
    return when (parts.size) {
        3 -> parts[0] * 10_000L + parts[1] * 100L + parts[2]
        2 -> parts[0] * 10_000L + parts[1] * 100L
        1 -> parts[0] * 10_000L
        else -> Long.MAX_VALUE
    }
}
