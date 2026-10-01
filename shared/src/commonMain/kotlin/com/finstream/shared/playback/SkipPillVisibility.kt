package com.finstream.shared.playback

/**
 * streaming-style visibility for Skip Intro / Recap / Credits pills.
 *
 * On zone entry the pill is shown for [visibleMs], then auto-hidden until the viewer
 * leaves the zone. While player controls are open it can reappear even after auto-hide.
 */
object SkipPillVisibility {
    const val VISIBLE_MS = 8_000L

    fun shouldShow(
        inZone: Boolean,
        autoHiddenForCurrentEntry: Boolean,
        showControls: Boolean,
    ): Boolean {
        if (!inZone) return false
        return !autoHiddenForCurrentEntry || showControls
    }
}
