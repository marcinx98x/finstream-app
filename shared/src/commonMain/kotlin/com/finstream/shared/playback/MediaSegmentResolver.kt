package com.finstream.shared.playback

import com.finstream.shared.model.MediaSegment

data class TimeRangeTicks(
    val startTicks: Long,
    val endTicks: Long,
)

/**
 * Resolves the time window that should be treated as "credits/outro" on the streaming-style UI.
 *
 * Jellyfin may return wrong `startTicks/endTicks` for Outro/Credits, so we also apply
 * conservative corrections and fall back to the last ~90 seconds of the file.
 *
 * When a credible Credits/Outro marker ends before EOF, [TimeRangeTicks.endTicks] keeps that
 * marker end so Skip Credits can land on a post-credits scene.
 */
fun resolveOutroWindow(
    segments: List<MediaSegment>,
    durationTicks: Long,
    fallbackOutroTicks: Long = 90 * 10_000_000L, // 90s in Jellyfin ticks (100ns)
): TimeRangeTicks? {
    if (durationTicks <= 0L) return null

    val fallbackStartTicks = (durationTicks - fallbackOutroTicks).coerceAtLeast(0L)
    val relevantSegments = segments.filter {
        it.type.equals("Outro", ignoreCase = true) || it.type.equals("Credits", ignoreCase = true)
    }
        .filter { it.endTicks > 0L && it.endTicks > it.startTicks }

    if (relevantSegments.isEmpty()) {
        return TimeRangeTicks(
            startTicks = fallbackStartTicks,
            endTicks = durationTicks,
        )
    }

    val rawStartTicks = relevantSegments.minOf { it.startTicks }.coerceAtLeast(0L)
    var startTicks = rawStartTicks
    val rawEndTicks = relevantSegments.maxOf { it.endTicks }.coerceAtMost(durationTicks)
    // Keep marker end when it ends before EOF so Skip Credits preserves post-credits content.
    var endTicks = rawEndTicks

    // Short/bogus Jellyfin Outro windows are untrustworthy — fall back toward last ~90s → EOF.
    val minCredibleWindowTicks = 30 * 10_000_000L // 30s
    val rawWindowTicks = (rawEndTicks - rawStartTicks).coerceAtLeast(0L)
    val ninetyPercentTicks = durationTicks * 9 / 10
    if (rawWindowTicks < minCredibleWindowTicks) {
        startTicks = minOf(rawStartTicks, fallbackStartTicks)
        endTicks = durationTicks
    } else if (rawStartTicks > ninetyPercentTicks) {
        // Late but long enough credits marker: still trust endTicks for post-credits.
        startTicks = minOf(rawStartTicks, fallbackStartTicks)
    }

    // Ensure the resulting window is valid.
    if (endTicks <= startTicks) {
        startTicks = fallbackStartTicks
        endTicks = durationTicks
    }

    return TimeRangeTicks(startTicks = startTicks, endTicks = endTicks)
}
