package com.finstream.ui.player.audio

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.finstream.shared.settings.AudioLeveling

/**
 * Routes decoded audio through [processor].
 *
 * With leveling on at creation time, bitstream passthrough (AC3 / E-AC3 / DTS to an HDMI
 * receiver) is disabled: encoded audio would bypass the processor entirely.
 */
@UnstableApi
class LevelingRenderersFactory(
    context: Context,
    private val processor: LoudnessLevelingAudioProcessor,
    initialMode: AudioLeveling,
) : DefaultRenderersFactory(context) {

    private val allowPassthrough = initialMode == AudioLeveling.OFF

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink {
        val builder = if (allowPassthrough) {
            DefaultAudioSink.Builder(context)
        } else {
            // The context-less builder is the only way to pin PCM-only capabilities; the
            // context-aware one always re-detects HDMI passthrough support.
            @Suppress("DEPRECATION")
            DefaultAudioSink.Builder().setAudioCapabilities(AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES)
        }
        return builder
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf(processor))
            .build()
    }
}
