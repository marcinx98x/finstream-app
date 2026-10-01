package com.finstream.android.core.homescreen

/**
 * Bridge so TV can publish Continue Watching / Newly Added to the system home screen
 * without coupling PlayerViewModel to TV-only APIs. Mobile uses [NoOpTvHomeScreenBridge].
 */
interface TvHomeScreenBridge {
    fun requestSync()
    fun requestClear()
}

object NoOpTvHomeScreenBridge : TvHomeScreenBridge {
    override fun requestSync() = Unit
    override fun requestClear() = Unit
}
