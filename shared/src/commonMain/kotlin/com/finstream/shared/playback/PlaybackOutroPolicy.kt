package com.finstream.shared.playback

object PlaybackOutroPolicy {
    const val OUTRO_FALLBACK_SECONDS = 90
    const val AUTOPLAY_COUNTDOWN_SECONDS = 15
    const val AUTOPLAY_COUNTDOWN_LEAD_MS = 15_000L

    fun isInOutroZone(positionTicks: Long, window: TimeRangeTicks?): Boolean {
        if (window == null) return false
        return positionTicks in window.startTicks until window.endTicks
    }

    fun isInAutoplayCountdownZone(
        positionMs: Long,
        durationMs: Long,
        leadMs: Long = AUTOPLAY_COUNTDOWN_LEAD_MS,
    ): Boolean {
        if (durationMs <= 0L) return false
        return positionMs >= durationMs - leadMs
    }

    fun countdownSecondsRemaining(
        positionMs: Long,
        durationMs: Long,
        maxSeconds: Int = AUTOPLAY_COUNTDOWN_SECONDS,
    ): Int? {
        if (durationMs <= 0L) return null
        val remainingMs = durationMs - positionMs
        if (remainingMs <= 0L) return null
        return ((remainingMs + 999) / 1_000).toInt().coerceIn(1, maxSeconds)
    }

    fun shouldShowNextEpisodeOverlay(
        inCountdownZone: Boolean,
        hasNextEpisode: Boolean,
        autoplayEnabled: Boolean,
        watchCreditsMode: Boolean,
        autoplayDismissedForEpisode: Boolean,
    ): Boolean {
        // Countdown is tied to EOF (last 15s), independent of the credits marker window,
        // so post-credits content can still show next-episode UI.
        return inCountdownZone &&
            hasNextEpisode &&
            autoplayEnabled &&
            !watchCreditsMode &&
            !autoplayDismissedForEpisode
    }

    fun shouldShowSkipCreditsPill(
        inOutroZone: Boolean,
        hasNextEpisode: Boolean,
        autoplayEnabled: Boolean,
        showNextEpisodeOverlay: Boolean,
    ): Boolean {
        if (!inOutroZone) return false
        if (showNextEpisodeOverlay) return false
        return !hasNextEpisode || !autoplayEnabled
    }

    fun shouldAutoPlayNextOnEnded(
        hasNextEpisode: Boolean,
        autoplayEnabled: Boolean,
        watchCreditsMode: Boolean,
        autoplayDismissedForEpisode: Boolean,
    ): Boolean {
        return hasNextEpisode &&
            autoplayEnabled &&
            !watchCreditsMode &&
            !autoplayDismissedForEpisode
    }

    /**
     * When true, the player should leave (back to detail) instead of staying on a black
     * [Player.STATE_ENDED] frame. Binge-break UI is handled separately by the ViewModel.
     */
    fun shouldExitPlayerOnEnded(
        hasNextEpisode: Boolean,
        autoplayEnabled: Boolean,
        watchCreditsMode: Boolean,
        autoplayDismissedForEpisode: Boolean,
        isDirectStream: Boolean = false,
    ): Boolean {
        if (isDirectStream) return true
        return !shouldAutoPlayNextOnEnded(
            hasNextEpisode = hasNextEpisode,
            autoplayEnabled = autoplayEnabled,
            watchCreditsMode = watchCreditsMode,
            autoplayDismissedForEpisode = autoplayDismissedForEpisode,
        )
    }
}
