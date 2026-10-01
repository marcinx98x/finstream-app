package com.finstream.shared.playback

import com.finstream.shared.model.TrickplayManifestDto
import kotlinx.serialization.Serializable

@Serializable
data class TrickplayManifest(
    val resolutionWidth: Int,
    val thumbWidthPx: Int,
    val thumbHeightPx: Int,
    val tileGridWidth: Int,
    val tileGridHeight: Int,
    val thumbnailCount: Int,
    val intervalMs: Int,
) {
    val cellsPerTile: Int get() = tileGridWidth * tileGridHeight
    val tileImageWidthPx: Int get() = tileGridWidth * thumbWidthPx
    val tileImageHeightPx: Int get() = tileGridHeight * thumbHeightPx
}

data class TrickplayFrame(
    val tileUrl: String,
    val cropXPx: Int,
    val cropYPx: Int,
    val thumbWidthPx: Int,
    val thumbHeightPx: Int,
    val tileImageWidthPx: Int,
    val tileImageHeightPx: Int,
)

data class TrickplaySource(
    val mediaSourceId: String,
    val manifest: TrickplayManifest,
)

fun resolveTrickplayManifestSource(
    manifests: Map<String, TrickplayManifest>,
    playbackMediaSourceId: String,
): TrickplaySource? {
    manifests[playbackMediaSourceId]?.let { manifest ->
        return TrickplaySource(playbackMediaSourceId, manifest)
    }
    return manifests.entries.firstOrNull()?.let { (sourceId, manifest) ->
        TrickplaySource(sourceId, manifest)
    }
}

fun parseTrickplayManifest(
    trickplayBySource: Map<String, Map<String, TrickplayManifestDto>>?,
    mediaSourceId: String,
    preferredWidthPx: Int = 320,
): TrickplayManifest? {
    val resolutions = trickplayBySource?.get(mediaSourceId) ?: return null
    if (resolutions.isEmpty()) return null
    val selectedKey = pickBestTrickplayWidth(resolutions.keys.mapNotNull { it.toIntOrNull() }, preferredWidthPx)
        ?.toString()
        ?: return null
    val dto = resolutions[selectedKey] ?: return null
    if (dto.width <= 0 || dto.height <= 0 || dto.interval <= 0) return null
    if (dto.tileWidth <= 0 || dto.tileHeight <= 0) return null
    return TrickplayManifest(
        resolutionWidth = dto.width,
        thumbWidthPx = dto.width,
        thumbHeightPx = dto.height,
        tileGridWidth = dto.tileWidth,
        tileGridHeight = dto.tileHeight,
        thumbnailCount = dto.thumbnailCount.coerceAtLeast(1),
        intervalMs = dto.interval,
    )
}

fun pickBestTrickplayWidth(availableWidths: List<Int>, preferredWidthPx: Int): Int? {
    if (availableWidths.isEmpty()) return null
    return availableWidths.minByOrNull { kotlin.math.abs(it - preferredWidthPx) }
}
