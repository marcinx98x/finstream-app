package com.finstream.shared.model

/**
 * Bottom-centered ribbon on compact TV tiles.
 * [Top10] includes the rank label (UI adds the Top 10 icon).
 * [Text] is plain copy such as "Nowy odcinek".
 */
sealed class CompactTileRibbon {
    data class Top10(val label: String) : CompactTileRibbon()
    data class Text(val label: String) : CompactTileRibbon()
}

data class Top10RankInfo(
    val rank: Int,
    val listKind: JellyfinItemType,
)

/**
 * Lookup of Top 10 ranks by movie/series item id (built from browse Top 10 rows).
 */
fun interface Top10RankLookup {
    fun rankFor(itemId: String): Top10RankInfo?
}

data class CompactTileRibbonLabels(
    val newEpisode: String,
    val newSeason: String,
    val newSeries: String,
    val top10MoviesFormat: String,
    val top10SeriesFormat: String,
)

/**
 * Priority: Top 10 (movie/series, or episode via seriesId) > Nowy odcinek > Nowy Sezon > Nowy serial.
 * When Top 10 applies, "Nowy…" is suppressed.
 */
fun resolveCompactTileRibbon(
    item: MediaItem,
    top10: Top10RankLookup?,
    newEpisodeSeriesIds: Set<String>,
    labels: CompactTileRibbonLabels,
    showNewContentBadges: Boolean = true,
): CompactTileRibbon? {
    val top10Info = resolveTop10RankInfo(item, top10)
    if (top10Info != null) {
        val format = when (top10Info.listKind) {
            JellyfinItemType.Series -> labels.top10SeriesFormat
            else -> labels.top10MoviesFormat
        }
        return CompactTileRibbon.Top10(format.format(top10Info.rank))
    }

    if (!showNewContentBadges) return null

    if (item.type == JellyfinItemType.Episode && item.isNewEpisode()) {
        return CompactTileRibbon.Text(labels.newEpisode)
    }
    if (item.type == JellyfinItemType.Series && item.id in newEpisodeSeriesIds) {
        return CompactTileRibbon.Text(labels.newSeason)
    }
    if (item.type == JellyfinItemType.Series && item.isNewSeriesForBadge()) {
        return CompactTileRibbon.Text(labels.newSeries)
    }
    return null
}

fun resolveTop10RankInfo(item: MediaItem, top10: Top10RankLookup?): Top10RankInfo? {
    if (top10 == null) return null
    top10.rankFor(item.id)?.let { return it }
    if (item.type == JellyfinItemType.Episode) {
        val seriesId = item.seriesId?.takeIf { it.isNotBlank() } ?: return null
        return top10.rankFor(seriesId)
    }
    return null
}

/**
 * Build a Top 10 lookup from already-loaded browse rows.
 * Only typed lists ([ROW_TOP_10_MOVIES] / [ROW_TOP_10_SERIES]) — never Home mixed [ROW_TOP_10].
 */
fun buildTop10RankLookup(rows: List<ContentRow>): Top10RankLookup {
    val map = linkedMapOf<String, Top10RankInfo>()
    for (row in rows) {
        val listKind = when (row.titleKey) {
            ROW_TOP_10_SERIES -> JellyfinItemType.Series
            ROW_TOP_10_MOVIES -> JellyfinItemType.Movie
            else -> continue
        }
        row.items.forEachIndexed { index, item ->
            val rank = index + 1
            if (rank !in 1..10) return@forEachIndexed
            map.putIfAbsent(item.id, Top10RankInfo(rank = rank, listKind = listKind))
        }
    }
    return Top10RankLookup { id -> map[id] }
}
