package com.finstream.ui.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.finstream.android.core.playback.PlaybackFailure
import com.finstream.android.core.playback.PlaybackFailureKind
import com.finstream.shared.i18n.Strings
import com.finstream.shared.settings.AudioLeveling
import com.finstream.ui.player.audio.LevelingRenderersFactory
import com.finstream.ui.player.audio.LoudnessLevelingAudioProcessor
import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

private const val TAG = "ExoPlaybackEngine"

/**
 * Time allowed between playback starting and the first video frame. Some TV decoders accept an
 * unsupported bitstream, emit no frames and never raise an error, which shows up as a black
 * screen with working audio.
 */
private const val FIRST_FRAME_TIMEOUT_MS = 4_000L

/**
 * Jellyfin holds the HLS playlist open while ffmpeg produces the first segment. The Media3
 * default of 8s cuts that cold-start short and surfaces as NETWORK_CONNECTION_TIMEOUT.
 */
private const val HTTP_TIMEOUT_MS = 30_000

@UnstableApi
class ExoPlaybackEngine(
    context: Context,
    audioLeveling: AudioLeveling = AudioLeveling.OFF,
    allowInsecureCertificates: Boolean = false,
) : PlaybackEngine {

    override var listener: PlaybackEngineListener? = null

    private val levelingProcessor = LoudnessLevelingAudioProcessor(audioLeveling)

    private val trackSelector = DefaultTrackSelector(context)
    private val trackApplyState = TrackApplyState()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var hasVideoTrack = false
    private var renderedFirstFrame = false
    private var firstFrameTimeoutPosted = false
    private var failureReported = false

    private val firstFrameWatchdog = Runnable {
        if (renderedFirstFrame || !hasVideoTrack) return@Runnable
        reportFailure(
            PlaybackFailure(
                kind = PlaybackFailureKind.Decoder,
                message = Strings.get(Strings.StringKey.PLAYBACK_ERROR_DECODER_NO_FRAME),
                blocklistCodec = false,
            ),
        )
    }

    private val okHttpClient = buildPlaybackOkHttpClient(allowInsecureCertificates)
    private val httpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)

    private val player: ExoPlayer = ExoPlayer.Builder(
        context,
        LevelingRenderersFactory(context, levelingProcessor, audioLeveling)
            // Old TV decoders frequently fail to configure; without this ExoPlayer gives up
            // instead of trying the next decoder for the same MIME type.
            .setEnableDecoderFallback(true),
    )
        .setTrackSelector(trackSelector)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(
                DefaultDataSource.Factory(context, httpDataSourceFactory),
            ),
        )
        .build()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_READY -> {
                    if (hasVideoTrack && !renderedFirstFrame) scheduleFirstFrameWatchdog()
                    listener?.onReady()
                }
                Player.STATE_ENDED -> {
                    cancelFirstFrameWatchdog()
                    listener?.onEnded()
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            listener?.onPlayingChanged(player.playWhenReady)
        }

        override fun onRenderedFirstFrame() {
            renderedFirstFrame = true
            cancelFirstFrameWatchdog()
        }

        override fun onTracksChanged(tracks: Tracks) {
            val videoGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
            hasVideoTrack = videoGroups.isNotEmpty()
            if (hasVideoTrack && videoGroups.none { group -> group.hasSupportedTrack() }) {
                val decoderExists = videoGroups.any { group -> group.hasTrackExceedingCapabilities() }
                Log.w(TAG, "no playable video track, decoderExists=$decoderExists")
                reportFailure(
                    if (decoderExists) {
                        PlaybackFailure(
                            kind = PlaybackFailureKind.DecoderOverload,
                            message = Strings.get(Strings.StringKey.PLAYBACK_ERROR_DECODER_OVERLOAD),
                        )
                    } else {
                        PlaybackFailure(
                            kind = PlaybackFailureKind.Decoder,
                            message = Strings.get(Strings.StringKey.PLAYBACK_ERROR_DECODER_UNSUPPORTED),
                        )
                    },
                )
                return
            }
            listener?.onTracksAvailable()
        }

        override fun onPlayerError(error: PlaybackException) {
            val failure = error.toPlaybackFailure()
            Log.e(
                TAG,
                "playerError code=${error.errorCodeName} kind=${failure.kind} " +
                    "http=${failure.httpStatus} message=${error.message}",
                error,
            )
            reportFailure(failure)
        }
    }

    init {
        player.addListener(playerListener)
    }

    override fun attach(container: ViewGroup) {
        container.removeAllViews()
        val view = PlayerView(container.context).apply {
            keepScreenOn = true
            player = this@ExoPlaybackEngine.player
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            useController = false
            setShutterBackgroundColor(android.graphics.Color.BLACK)
            isFocusable = false
            isFocusableInTouchMode = false
        }
        container.addView(view)
    }

    override fun load(
        url: String,
        startPositionMs: Long,
        subtitleVttUrl: String?,
        authorizationHeader: String?,
    ) {
        renderedFirstFrame = false
        failureReported = false
        cancelFirstFrameWatchdog()
        trackApplyState.reset()
        httpDataSourceFactory.setDefaultRequestProperties(
            if (authorizationHeader.isNullOrBlank()) {
                emptyMap()
            } else {
                mapOf("Authorization" to authorizationHeader)
            },
        )

        val mediaItem = buildMediaItem(url, subtitleVttUrl)
        player.stop()
        player.clearMediaItems()
        // Always pass an explicit start (including 0) so a prior STATE_ENDED position
        // cannot carry over onto the next media item.
        player.setMediaItem(mediaItem, startPositionMs.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = true
    }

    override fun play() {
        player.play()
    }

    override fun pause() {
        player.pause()
    }

    override fun seekTo(positionMs: Long) {
        player.seekTo(positionMs)
    }

    override fun setAudioLeveling(mode: AudioLeveling) {
        levelingProcessor.mode = mode
    }

    override fun release() {
        cancelFirstFrameWatchdog()
        listener = null
        player.removeListener(playerListener)
        player.release()
    }

    override val currentPositionMs: Long
        get() = player.currentPosition.coerceAtLeast(0L)

    override val durationMs: Long
        get() = player.duration.takeIf { it > 0L } ?: 0L

    override val bufferedPositionMs: Long
        get() = player.bufferedPosition.coerceAtLeast(0L)

    override fun applyTracks(selection: EngineTrackSelection, force: Boolean) {
        applyJellyfinTracks(
            state = trackApplyState,
            player = player,
            trackSelector = trackSelector,
            audioTracks = selection.audioTracks,
            subtitleTracks = selection.subtitleTracks,
            selectedAudioIndex = selection.selectedAudioIndex,
            selectedSubtitleIndex = selection.selectedSubtitleIndex,
            subtitlesDisabled = selection.subtitlesDisabled,
            hasSidecarSubtitles = selection.hasSidecarSubtitles,
            force = force,
        )
    }

    private fun buildMediaItem(url: String, subtitleVttUrl: String?): MediaItem {
        val subtitleConfigurations = subtitleVttUrl?.let { vttUrl ->
            listOf(
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(vttUrl))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build(),
            )
        } ?: emptyList()
        return MediaItem.Builder()
            .setUri(url)
            .setSubtitleConfigurations(subtitleConfigurations)
            .build()
    }

    private fun Tracks.Group.hasSupportedTrack(): Boolean =
        (0 until length).any { isTrackSupported(it) }

    private fun Tracks.Group.hasTrackExceedingCapabilities(): Boolean =
        (0 until length).any { isTrackSupported(it, /* allowExceedsCapabilities= */ true) }

    private fun scheduleFirstFrameWatchdog() {
        if (firstFrameTimeoutPosted) return
        firstFrameTimeoutPosted = true
        mainHandler.postDelayed(firstFrameWatchdog, FIRST_FRAME_TIMEOUT_MS)
    }

    private fun cancelFirstFrameWatchdog() {
        firstFrameTimeoutPosted = false
        mainHandler.removeCallbacks(firstFrameWatchdog)
    }

    private fun reportFailure(failure: PlaybackFailure) {
        if (failureReported) return
        failureReported = true
        cancelFirstFrameWatchdog()
        player.pause()
        listener?.onError(failure)
    }

    /**
     * Splits transport problems from decoder problems. Without this a rejected stream request
     * walks the whole decoder fallback ladder before the real HTTP status ever reaches the user.
     */
    private fun PlaybackException.toPlaybackFailure(): PlaybackFailure = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
            val status = findInvalidResponseCode()
            PlaybackFailure(
                kind = PlaybackFailureKind.Server,
                message = errorCodeName,
                httpStatus = status,
            )
        }

        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        ->
            // A failed transcode commonly answers with an empty or truncated playlist.
            PlaybackFailure(PlaybackFailureKind.Server, errorCodeName)

        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
        -> PlaybackFailure(PlaybackFailureKind.Network, errorCodeName)

        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
            PlaybackFailure(PlaybackFailureKind.DecoderOverload, errorCodeName)

        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        -> PlaybackFailure(PlaybackFailureKind.Decoder, errorCodeName)

        else -> PlaybackFailure(PlaybackFailureKind.Other, errorCodeName)
    }

    private fun PlaybackException.findInvalidResponseCode(): Int? {
        var cause: Throwable? = this
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) return cause.responseCode
            cause = cause.cause
        }
        return null
    }

    companion object {
        private fun buildPlaybackOkHttpClient(allowInsecureCertificates: Boolean): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .connectTimeout(HTTP_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
                .readTimeout(HTTP_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
                .writeTimeout(HTTP_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
            if (!allowInsecureCertificates) {
                return builder.build()
            }
            val trustAllCerts = arrayOf<TrustManager>(
                object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                },
            )
            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(null, trustAllCerts, SecureRandom())
            return builder
                .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
                .hostnameVerifier { _, _ -> true }
                .build()
        }
    }
}
