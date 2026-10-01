package com.finstream.shared.playback

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackBingePolicyTest {
    @Test
    fun noBreakBeforeFiveEpisodes() {
        assertFalse(PlaybackBingePolicy.shouldShowBingeBreak(4, hasNextEpisode = true))
    }

    @Test
    fun breakAfterFiveEpisodesWhenNextExists() {
        assertTrue(PlaybackBingePolicy.shouldShowBingeBreak(5, hasNextEpisode = true))
        assertTrue(PlaybackBingePolicy.shouldShowBingeBreak(6, hasNextEpisode = true))
    }

    @Test
    fun noBreakWithoutNextEpisode() {
        assertFalse(PlaybackBingePolicy.shouldShowBingeBreak(5, hasNextEpisode = false))
    }
}
