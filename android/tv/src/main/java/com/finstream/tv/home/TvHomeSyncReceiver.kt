package com.finstream.tv.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.tvprovider.media.tv.TvContractCompat
import com.finstream.android.core.homescreen.TvHomeScreenBridge
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class TvHomeSyncReceiver : BroadcastReceiver(), KoinComponent {
    private val bridge: TvHomeScreenBridge by inject()
    private val tvHomeSync: TvHomeSync by inject()

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> bridge.requestSync()
            TvContractCompat.ACTION_INITIALIZE_PROGRAMS,
            -> tvHomeSync.ensureDefaultChannel()
        }
    }
}
