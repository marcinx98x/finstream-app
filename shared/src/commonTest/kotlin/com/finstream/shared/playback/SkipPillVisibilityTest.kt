package com.finstream.shared.playback

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SkipPillVisibilityTest {

    @Test
    fun hiddenOutsideZone() {
        assertFalse(
            SkipPillVisibility.shouldShow(
                inZone = false,
                autoHiddenForCurrentEntry = false,
                showControls = true,
            ),
        )
    }

    @Test
    fun shownOnEntryBeforeAutoHide() {
        assertTrue(
            SkipPillVisibility.shouldShow(
                inZone = true,
                autoHiddenForCurrentEntry = false,
                showControls = false,
            ),
        )
    }

    @Test
    fun autoHiddenWithoutControls() {
        assertFalse(
            SkipPillVisibility.shouldShow(
                inZone = true,
                autoHiddenForCurrentEntry = true,
                showControls = false,
            ),
        )
    }

    @Test
    fun autoHiddenReappearsWithControls() {
        assertTrue(
            SkipPillVisibility.shouldShow(
                inZone = true,
                autoHiddenForCurrentEntry = true,
                showControls = true,
            ),
        )
    }
}
