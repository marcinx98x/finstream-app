package com.finstream.shared.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackOutroPolicyTest {

    private val durationMs = 3_600_000L // 60 min
    private val outroWindow = TimeRangeTicks(
        startTicks = (durationMs - 90_000L) * 10_000L,
        endTicks = durationMs * 10_000L,
    )

    @Test
    fun outroZoneStartsAtFallbackWindow() {
        val earlyOutroMs = durationMs - 90_000L
        assertTrue(
            PlaybackOutroPolicy.isInOutroZone(
                positionTicks = earlyOutroMs * 10_000L,
                window = outroWindow,
            ),
        )
        assertFalse(
            PlaybackOutroPolicy.isInOutroZone(
                positionTicks = (earlyOutroMs - 1_000L) * 10_000L,
                window = outroWindow,
            ),
        )
    }

    @Test
    fun countdownZoneOnlyInLastFifteenSeconds() {
        val countdownStartMs = durationMs - 15_000L
        assertFalse(
            PlaybackOutroPolicy.isInAutoplayCountdownZone(
                positionMs = countdownStartMs - 1_000L,
                durationMs = durationMs,
            ),
        )
        assertTrue(
            PlaybackOutroPolicy.isInAutoplayCountdownZone(
                positionMs = countdownStartMs,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun outroZoneWithoutCountdownDoesNotShowNextEpisodeOverlay() {
        val positionMs = durationMs - 60_000L
        val inOutro = PlaybackOutroPolicy.isInOutroZone(positionMs * 10_000L, outroWindow)
        val inCountdown = PlaybackOutroPolicy.isInAutoplayCountdownZone(positionMs, durationMs)
        assertTrue(inOutro)
        assertFalse(inCountdown)
        assertFalse(
            PlaybackOutroPolicy.shouldShowNextEpisodeOverlay(
                inCountdownZone = inCountdown,
                hasNextEpisode = true,
                autoplayEnabled = true,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = false,
            ),
        )
    }

    @Test
    fun countdownZoneShowsNextEpisodeOverlayEvenOutsideCreditsMarker() {
        val positionMs = durationMs - 10_000L
        assertTrue(
            PlaybackOutroPolicy.shouldShowNextEpisodeOverlay(
                inCountdownZone = true,
                hasNextEpisode = true,
                autoplayEnabled = true,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = false,
            ),
        )
        assertEquals(
            10,
            PlaybackOutroPolicy.countdownSecondsRemaining(positionMs, durationMs),
        )
    }

    @Test
    fun watchCreditsModeHidesOverlayAndBlocksAutoNext() {
        assertFalse(
            PlaybackOutroPolicy.shouldShowNextEpisodeOverlay(
                inCountdownZone = true,
                hasNextEpisode = true,
                autoplayEnabled = true,
                watchCreditsMode = true,
                autoplayDismissedForEpisode = false,
            ),
        )
        assertFalse(
            PlaybackOutroPolicy.shouldAutoPlayNextOnEnded(
                hasNextEpisode = true,
                autoplayEnabled = true,
                watchCreditsMode = true,
                autoplayDismissedForEpisode = false,
            ),
        )
    }

    @Test
    fun autoplayOffShowsSkipCreditsInsteadOfOverlay() {
        assertFalse(
            PlaybackOutroPolicy.shouldShowNextEpisodeOverlay(
                inCountdownZone = true,
                hasNextEpisode = true,
                autoplayEnabled = false,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = false,
            ),
        )
        assertTrue(
            PlaybackOutroPolicy.shouldShowSkipCreditsPill(
                inOutroZone = true,
                hasNextEpisode = true,
                autoplayEnabled = false,
                showNextEpisodeOverlay = false,
            ),
        )
    }

    @Test
    fun dismissedAutoplayBlocksOverlayAndAutoNext() {
        assertFalse(
            PlaybackOutroPolicy.shouldShowNextEpisodeOverlay(
                inCountdownZone = true,
                hasNextEpisode = true,
                autoplayEnabled = true,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = true,
            ),
        )
        assertFalse(
            PlaybackOutroPolicy.shouldAutoPlayNextOnEnded(
                hasNextEpisode = true,
                autoplayEnabled = true,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = true,
            ),
        )
    }

    @Test
    fun noNextEpisodeShowsSkipCreditsOnly() {
        assertTrue(
            PlaybackOutroPolicy.shouldShowSkipCreditsPill(
                inOutroZone = true,
                hasNextEpisode = false,
                autoplayEnabled = true,
                showNextEpisodeOverlay = false,
            ),
        )
        assertFalse(
            PlaybackOutroPolicy.shouldAutoPlayNextOnEnded(
                hasNextEpisode = false,
                autoplayEnabled = true,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = false,
            ),
        )
    }

    @Test
    fun exitPlayerWhenNoNextEpisode() {
        assertTrue(
            PlaybackOutroPolicy.shouldExitPlayerOnEnded(
                hasNextEpisode = false,
                autoplayEnabled = true,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = false,
            ),
        )
    }

    @Test
    fun doNotExitWhenAutoplayNextIsPending() {
        assertFalse(
            PlaybackOutroPolicy.shouldExitPlayerOnEnded(
                hasNextEpisode = true,
                autoplayEnabled = true,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = false,
            ),
        )
    }

    @Test
    fun exitPlayerForDirectStream() {
        assertTrue(
            PlaybackOutroPolicy.shouldExitPlayerOnEnded(
                hasNextEpisode = true,
                autoplayEnabled = true,
                watchCreditsMode = false,
                autoplayDismissedForEpisode = false,
                isDirectStream = true,
            ),
        )
    }
}
