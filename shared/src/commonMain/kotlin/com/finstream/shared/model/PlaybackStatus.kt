package com.finstream.shared.model

fun MediaItem.playbackProgressFraction(): Float? {
    playedPercentage?.toFloat()?.div(100f)?.let { return it.coerceIn(0f, 1f) }
    val runtime = runTimeTicks ?: return null
    if (playbackPositionTicks <= 0 || runtime <= 0) return null
    return (playbackPositionTicks.toFloat() / runtime.toFloat()).coerceIn(0f, 1f)
}

fun MediaItem.isFullyWatched(): Boolean {
    if (played) return true
    return playbackProgressFraction()?.let { it >= 0.95f } == true
}

/**
 * True when Jellyfin Resume data shows mid-watch progress, including rewatch
 * of an item that still has UserData.Played == true from a prior completion.
 */
fun MediaItem.hasActiveResumeProgress(): Boolean {
    val fraction = playbackProgressFraction()
    if (fraction != null && fraction >= 0.95f) return false
    if (playbackPositionTicks > 0L) return true
    val pct = playedPercentage ?: return false
    return pct in 1.0..94.9
}

fun MediaItem.partialPlaybackProgress(): Float? {
    if (!hasActiveResumeProgress()) return null
    return playbackProgressFraction()?.takeIf { it in 0.01f..0.99f }
}

fun MediaItem.resumePlaybackTicks(): Long {
    if (!hasActiveResumeProgress()) return 0L
    if (playbackPositionTicks > 0) return playbackPositionTicks
    val runtime = runTimeTicks ?: return 0L
    val pct = playedPercentage ?: return 0L
    if (pct in 1.0..94.9) return (runtime * pct / 100.0).toLong()
    return 0L
}

/**
 * Start position for Android TV Watch Next / deep-link play.
 * Near-end positions (≥90% runtime or fully watched) become 0 so the launcher
 * does not open a finished episode that ends immediately.
 */
fun MediaItem.watchNextLaunchTicks(): Long {
    val ticks = resumePlaybackTicks()
    return sanitizeLaunchTicks(ticks, this)
}

/** Clamps an explicit start position (e.g. deep-link ticks) against item runtime. */
fun sanitizeLaunchTicks(requestedTicks: Long, item: MediaItem): Long {
    if (requestedTicks <= 0L) return 0L
    if (!item.hasActiveResumeProgress() && item.isFullyWatched()) return 0L
    val runtime = item.runTimeTicks ?: return requestedTicks
    if (runtime <= 0L) return requestedTicks
    if (requestedTicks.toDouble() / runtime.toDouble() >= 0.90) return 0L
    return requestedTicks
}

fun MediaItem.shouldShowResume(): Boolean = resumePlaybackTicks() > 0
