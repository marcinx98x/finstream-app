package com.finstream.shared.playback

object PlaybackBingePolicy {
    const val EPISODES_BEFORE_BREAK = 5

    fun shouldShowBingeBreak(completedEpisodes: Int, hasNextEpisode: Boolean): Boolean =
        hasNextEpisode && completedEpisodes >= EPISODES_BEFORE_BREAK
}
