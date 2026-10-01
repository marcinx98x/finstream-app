package com.finstream.app

import android.os.Build
import com.finstream.shared.session.JellyfinClientConfig

object JellyfinClientConfigFactory {
    fun create(): JellyfinClientConfig =
        JellyfinClientConfig(
            clientName = com.finstream.shared.session.FinStreamClients.ANDROID,
            deviceName = Build.MODEL,
            clientVersion = BuildConfig.VERSION_NAME,
        )
}
