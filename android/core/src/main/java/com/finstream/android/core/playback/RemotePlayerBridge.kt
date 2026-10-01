package com.finstream.android.core.playback

/**
 * Lets the TV nav host apply remote Playstate commands to the active [PlayerViewModel]
 * without holding a Compose reference.
 */
class RemotePlayerBridge {
    @Volatile
    var controller: Controller? = null

    interface Controller {
        fun pausePlayback()
        fun resumePlayback()
        fun seekToTicks(ticks: Long)
    }
}
