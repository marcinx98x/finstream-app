package com.finstream.tv

import android.content.Context
import com.finstream.shared.session.JellyfinClientConfig

object JellyfinClientConfigFactory {
    fun create(context: Context): JellyfinClientConfig {
        val model = android.os.Build.MODEL
        return JellyfinClientConfig(
            clientName = com.finstream.shared.session.FinStreamClients.ANDROID_TV,
            deviceName = "$model (TV)",
            clientVersion = BuildConfig.VERSION_NAME,
        )
    }
}
