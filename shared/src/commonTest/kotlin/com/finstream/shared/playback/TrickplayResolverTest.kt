package com.finstream.shared.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TrickplayResolverTest {

    private val manifest = TrickplayManifest(
        resolutionWidth = 320,
        thumbWidthPx = 320,
        thumbHeightPx = 180,
        tileGridWidth = 10,
        tileGridHeight = 10,
        thumbnailCount = 150,
        intervalMs = 10_000,
    )

    @Test
    fun resolvesFirstThumbnailAtStart() {
        val frame = TrickplayResolver.resolveFrame(manifest, positionMs = 0L) { "tile-$it" }
        assertNotNull(frame)
        assertEquals("tile-0", frame.tileUrl)
        assertEquals(0, frame.cropXPx)
        assertEquals(0, frame.cropYPx)
    }

    @Test
    fun resolvesSecondColumnAtInterval() {
        val frame = TrickplayResolver.resolveFrame(manifest, positionMs = 10_000L) { "tile-$it" }
        assertNotNull(frame)
        assertEquals(320, frame.cropXPx)
        assertEquals(0, frame.cropYPx)
    }

    @Test
    fun resolvesNextTileAfterGridFilled() {
        val frame = TrickplayResolver.resolveFrame(manifest, positionMs = 100 * 10_000L) { "tile-$it" }
        assertNotNull(frame)
        assertEquals("tile-1", frame.tileUrl)
        assertEquals(0, frame.cropXPx)
        assertEquals(0, frame.cropYPx)
    }

    @Test
    fun clampsBeyondThumbnailCount() {
        val frame = TrickplayResolver.resolveFrame(manifest, positionMs = 9_999_999_999L) { "tile-$it" }
        assertNotNull(frame)
        val lastThumbIndex = manifest.thumbnailCount - 1
        val expectedTile = lastThumbIndex / manifest.cellsPerTile
        assertEquals("tile-$expectedTile", frame.tileUrl)
    }

    @Test
    fun pickBestWidthPrefersClosest() {
        assertEquals(320, pickBestTrickplayWidth(listOf(160, 320, 640), preferredWidthPx = 300))
        assertEquals(640, pickBestTrickplayWidth(listOf(160, 320, 640), preferredWidthPx = 500))
    }

    @Test
    fun parseManifestReturnsNullWhenMissing() {
        assertNull(parseTrickplayManifest(null, "source-id"))
        assertNull(parseTrickplayManifest(emptyMap(), "source-id"))
    }

    @Test
    fun resolveManifestSourcePrefersPlaybackMediaSourceId() {
        val playbackId = "playback-source"
        val otherId = "other-source"
        val source = resolveTrickplayManifestSource(
            manifests = mapOf(
                otherId to manifest,
                playbackId to manifest.copy(resolutionWidth = 640),
            ),
            playbackMediaSourceId = playbackId,
        )
        assertNotNull(source)
        assertEquals(playbackId, source.mediaSourceId)
        assertEquals(640, source.manifest.resolutionWidth)
    }

    @Test
    fun resolveManifestSourceFallsBackToFirstAvailable() {
        val fallbackId = "file-source"
        val source = resolveTrickplayManifestSource(
            manifests = mapOf(fallbackId to manifest),
            playbackMediaSourceId = "transcoded-source",
        )
        assertNotNull(source)
        assertEquals(fallbackId, source.mediaSourceId)
        assertEquals(manifest, source.manifest)
    }

    @Test
    fun resolveManifestSourceReturnsNullWhenEmpty() {
        assertNull(resolveTrickplayManifestSource(emptyMap(), "any"))
    }
}
