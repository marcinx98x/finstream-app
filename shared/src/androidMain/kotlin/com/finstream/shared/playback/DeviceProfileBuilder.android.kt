package com.finstream.shared.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.finstream.shared.model.DeviceProfile

/** Must run before the profile is first built, otherwise audio passthrough cannot be probed. */
fun initAndroidPlaybackCapabilities(context: Context) {
    val app = context.applicationContext
    AndroidMediaCodecScanner.appContext = app
    registerPassthroughInvalidationCallback(app)
}

/** Drop cached codec/passthrough scan (e.g. after HDMI connect/disconnect). */
fun invalidateAndroidPlaybackCapabilities() {
    AndroidMediaCodecScanner.invalidate()
}

private var passthroughCallbackRegistered = false

private fun registerPassthroughInvalidationCallback(context: Context) {
    if (passthroughCallbackRegistered) return
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            invalidateAndroidPlaybackCapabilities()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            invalidateAndroidPlaybackCapabilities()
        }
    }
    runCatching {
        audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        passthroughCallbackRegistered = true
    }
}

actual fun createPlatformDeviceProfile(maxStreamingBitrate: Long): DeviceProfile {
    val scanned = AndroidMediaCodecScanner.getContainerCodecSets()
    return if (scanned.hasVideoSupport) {
        buildDeviceProfile(
            name = "FinStream Android",
            maxStreamingBitrate = maxStreamingBitrate,
            videoContainers = scanned.video,
            audioContainers = scanned.audio,
            codecProfiles = scanned.codecProfiles,
            preferredVideoCodecs = preferredTranscodeVideoCodecs(scanned.supportsHevc),
        )
    } else {
        conservativeH264FallbackProfile(
            name = "FinStream Android",
            maxStreamingBitrate = maxStreamingBitrate,
        )
    }
}
