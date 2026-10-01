package com.finstream.tv

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.tvprovider.media.tv.TvContractCompat
import com.finstream.android.core.homescreen.TvHomeScreenBridge
import com.finstream.designsystem.theme.FinStreamTheme
import com.finstream.tv.home.TvHomeSync
import com.finstream.tv.screensaver.TvIdleTracker
import com.finstream.tv.ui.TvNavHost
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val tvHomeScreenBridge: TvHomeScreenBridge by inject()
    private val tvHomeSync: TvHomeSync by inject()
    private val idleTracker: TvIdleTracker by inject()
    private var wakeKeyCode: Int? = null
    private var deepLinkUri by mutableStateOf<Uri?>(null)
    private var lastBrowsablePromptChannelId: Long = -1L

    private val requestBrowsableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        Log.i(TAG, "ACTION_REQUEST_CHANNEL_BROWSABLE result=${result.resultCode}")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deepLinkUri = intent?.data

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                tvHomeSync.browsableApprovalRequests.collect { channelId ->
                    promptChannelBrowsable(channelId)
                }
            }
        }

        setContent {
            val pendingDeepLink = deepLinkUri
            FinStreamTheme {
                TvNavHost(
                    deepLinkUri = pendingDeepLink,
                    onDeepLinkConsumed = { deepLinkUri = null },
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        idleTracker.onUserInput()
        if (idleTracker.screensaverVisible.value) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                wakeKeyCode = event.keyCode
                idleTracker.hide()
            }
            return true
        }
        // The wake key's ACTION_UP arrives after the overlay is gone; swallow it so it does
        // not trigger OK / Back on the screen underneath.
        if (event.keyCode == wakeKeyCode) {
            if (event.action == KeyEvent.ACTION_UP) wakeKeyCode = null
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkUri = intent.data
    }

    override fun onResume() {
        super.onResume()
        tvHomeScreenBridge.requestSync()
    }

    private fun promptChannelBrowsable(channelId: Long) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (channelId <= 0L) return
        if (channelId == lastBrowsablePromptChannelId) return
        lastBrowsablePromptChannelId = channelId
        val intent = Intent(TvContractCompat.ACTION_REQUEST_CHANNEL_BROWSABLE).apply {
            putExtra(TvContractCompat.EXTRA_CHANNEL_ID, channelId)
        }
        runCatching {
            requestBrowsableLauncher.launch(intent)
            Log.i(TAG, "Launched browsable approval for channelId=$channelId")
        }.onFailure {
            Log.w(TAG, "Failed to launch browsable approval for channelId=$channelId", it)
            lastBrowsablePromptChannelId = -1L
        }
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}
