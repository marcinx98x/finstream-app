package com.finstream.ui.player

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

private const val TAG = "FrameRateMatch"
private const val SWITCH_TIMEOUT_MS = 4_000L

/** HDMI sinks keep the picture blanked for a moment after reporting the new mode. */
private const val HDMI_SETTLE_MS = 500L
private const val MAX_MULTIPLIER = 4

/** Absolute tolerance per multiple, tight enough to tell 23.976 Hz from 24 Hz. */
private const val EXACT_TOLERANCE_HZ = 0.01f

/** Relative fallback that accepts the NTSC pair (23.976 vs 24, 59.94 vs 60) when no exact mode exists. */
private const val NEAR_TOLERANCE = 0.002f

/**
 * Switches the display refresh rate to a multiple of the video frame rate at the current
 * resolution, via the window's preferred display mode (the same mechanism Kodi uses).
 */
object DisplayModeMatcher {

    fun pickMode(display: Display, fps: Float): Display.Mode? {
        if (fps <= 0f) return null
        val current = display.mode
        val candidates = display.supportedModes.filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }
        Log.i(
            TAG,
            "fps=$fps current=${current.describe()} candidates=${candidates.joinToString { it.describe() }}",
        )
        if (exactMultiplier(current.refreshRate, fps) != null) {
            Log.i(TAG, "current mode already matches")
            return null
        }
        val chosen = candidates.bestBy { exactMultiplier(it.refreshRate, fps) }
            ?: candidates.bestBy { nearMultiplier(it.refreshRate, fps) }
        if (chosen == null || chosen.modeId == current.modeId) {
            Log.i(TAG, "no better mode")
            return null
        }
        Log.i(TAG, "chosen=${chosen.describe()}")
        return chosen
    }

    suspend fun applyAndAwait(activity: Activity, mode: Display.Mode) {
        val display = currentDisplay(activity) ?: return
        val displayManager = activity.getSystemService(DisplayManager::class.java) ?: return
        val switched = CompletableDeferred<Unit>()
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == display.displayId && display.mode.modeId == mode.modeId) {
                    switched.complete(Unit)
                }
            }

            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) = Unit
        }
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        try {
            setPreferredMode(activity, mode.modeId)
            if (display.mode.modeId == mode.modeId) switched.complete(Unit)
            val completed = withTimeoutOrNull(SWITCH_TIMEOUT_MS) { switched.await() } != null
            Log.i(TAG, "switch to ${mode.describe()} completed=$completed")
            if (completed) delay(HDMI_SETTLE_MS)
        } finally {
            displayManager.unregisterDisplayListener(listener)
        }
    }

    /** Hands the mode choice back to the system, i.e. the UI refresh rate. */
    fun restore(activity: Activity) {
        if (activity.window.attributes.preferredDisplayModeId == 0) return
        Log.i(TAG, "restore system mode")
        setPreferredMode(activity, 0)
    }

    fun currentDisplay(activity: Activity): Display? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }

    private fun setPreferredMode(activity: Activity, modeId: Int) {
        val window = activity.window
        window.attributes = window.attributes.also { it.preferredDisplayModeId = modeId }
    }

    private fun exactMultiplier(refreshRate: Float, fps: Float): Int? =
        (1..MAX_MULTIPLIER).firstOrNull { k -> abs(refreshRate - fps * k) <= EXACT_TOLERANCE_HZ * k }

    private fun nearMultiplier(refreshRate: Float, fps: Float): Int? =
        (1..MAX_MULTIPLIER).firstOrNull { k -> abs(refreshRate - fps * k) <= fps * k * NEAR_TOLERANCE }

    private fun List<Display.Mode>.bestBy(multiplier: (Display.Mode) -> Int?): Display.Mode? =
        mapNotNull { mode -> multiplier(mode)?.let { mode to it } }
            .minByOrNull { it.second }
            ?.first

    private fun Display.Mode.describe(): String =
        "#$modeId ${physicalWidth}x$physicalHeight@${"%.3f".format(refreshRate)}"
}
