package com.finstream.android.core.pip

import android.util.Rational

/**
 * Phone-only gate for auto Picture-in-Picture when the user leaves the app
 * (Home / Recents) while playback is active. Back navigation must clear [active]
 * so leaving the player does not enter PiP.
 */
object PhonePipSession {
    @Volatile
    var active: Boolean = false

    @Volatile
    var aspectRatio: Rational = Rational(16, 9)

    val shouldEnterPip: Boolean
        get() = active
}
