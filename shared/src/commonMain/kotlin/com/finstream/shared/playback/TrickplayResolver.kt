package com.finstream.shared.playback

object TrickplayResolver {
    fun resolveFrame(
        manifest: TrickplayManifest,
        positionMs: Long,
        tileUrlBuilder: (tileIndex: Int) -> String,
    ): TrickplayFrame? {
        if (positionMs < 0L) return null
        val thumbIndex = (positionMs / manifest.intervalMs)
            .toInt()
            .coerceIn(0, manifest.thumbnailCount - 1)
        val cellsPerTile = manifest.cellsPerTile
        if (cellsPerTile <= 0) return null
        val tileIndex = thumbIndex / cellsPerTile
        val cellIndex = thumbIndex % cellsPerTile
        val col = cellIndex % manifest.tileGridWidth
        val row = cellIndex / manifest.tileGridWidth
        return TrickplayFrame(
            tileUrl = tileUrlBuilder(tileIndex),
            cropXPx = col * manifest.thumbWidthPx,
            cropYPx = row * manifest.thumbHeightPx,
            thumbWidthPx = manifest.thumbWidthPx,
            thumbHeightPx = manifest.thumbHeightPx,
            tileImageWidthPx = manifest.tileImageWidthPx,
            tileImageHeightPx = manifest.tileImageHeightPx,
        )
    }
}
