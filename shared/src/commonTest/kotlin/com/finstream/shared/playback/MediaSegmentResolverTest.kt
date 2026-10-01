package com.finstream.shared.playback

import com.finstream.shared.model.MediaSegment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MediaSegmentResolverTest {
    private val ticksPerSecond = 10_000_000L
    private val durationTicks = 60L * 60L * ticksPerSecond // 60 min

    @Test
    fun fallbackWithoutMarkerUsesLastNinetySecondsToEof() {
        val window = resolveOutroWindow(segments = emptyList(), durationTicks = durationTicks)
        assertNotNull(window)
        assertEquals(durationTicks - 90L * ticksPerSecond, window.startTicks)
        assertEquals(durationTicks, window.endTicks)
    }

    @Test
    fun credibleCreditsMarkerKeepsEndBeforeEofForPostCredits() {
        val creditsStart = durationTicks - 5L * 60L * ticksPerSecond
        val creditsEnd = durationTicks - 2L * 60L * ticksPerSecond
        val window = resolveOutroWindow(
            segments = listOf(
                MediaSegment(type = "Credits", startTicks = creditsStart, endTicks = creditsEnd),
            ),
            durationTicks = durationTicks,
        )
        assertNotNull(window)
        assertEquals(creditsStart, window.startTicks)
        assertEquals(creditsEnd, window.endTicks)
    }

    @Test
    fun suspiciousShortMarkerFallsBackTowardEof() {
        val lateStart = durationTicks - 10L * ticksPerSecond
        val lateEnd = durationTicks - 5L * ticksPerSecond
        val window = resolveOutroWindow(
            segments = listOf(
                MediaSegment(type = "Outro", startTicks = lateStart, endTicks = lateEnd),
            ),
            durationTicks = durationTicks,
        )
        assertNotNull(window)
        assertEquals(durationTicks, window.endTicks)
    }

    @Test
    fun zeroDurationReturnsNull() {
        assertNull(resolveOutroWindow(segments = emptyList(), durationTicks = 0L))
    }
}
