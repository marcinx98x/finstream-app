package com.finstream.ui.player

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import com.finstream.android.core.playback.PlaybackFailure
import com.finstream.android.core.playback.PlaybackFailureKind
import com.finstream.shared.i18n.Strings
import com.finstream.shared.settings.AudioLeveling
import dev.jdtech.mpv.MPVLib

private const val TAG = "MpvPlaybackEngine"

/**
 * Give up if libmpv has not loaded the file by then; the ladder moves on to transcoding.
 * Matched to ExoPlayer's HTTP timeouts so a cold-start HLS playlist is not abandoned early.
 */
private const val LOAD_TIMEOUT_MS = 30_000L

/**
 * libmpv backend. Decodes in software through the bundled ffmpeg when the hardware decoder
 * refuses a stream, which is the case ExoPlayer cannot recover from on older TVs.
 *
 * All libmpv calls are serialized onto a dedicated looper because libmpv takes internal locks
 * that would otherwise stall the UI thread. Surface teardown is the one exception: it has to be
 * synchronous, or libmpv keeps rendering into a destroyed surface.
 */
class MpvPlaybackEngine(
    private val context: Context,
    audioLeveling: AudioLeveling = AudioLeveling.OFF,
) : PlaybackEngine {

    companion object {
        /** libmpv ships with minSdk 26; below that the engine is simply not offered. */
        val isSupported: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
    }

    override var listener: PlaybackEngineListener? = null

    private val commandThread = HandlerThread("mpv-commands").apply { start() }
    private val commandHandler = Handler(commandThread.looper)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile private var mpv: MPVLib? = null
    private var surfaceView: SurfaceView? = null
    private var pendingLoad: PendingLoad? = null

    @Volatile private var surfaceReady = false
    @Volatile private var fileLoaded = false
    @Volatile private var released = false
    @Volatile private var failureReported = false
    @Volatile private var positionMs = 0L
    @Volatile private var totalDurationMs = 0L
    @Volatile private var cachedUntilMs = 0L
    @Volatile private var paused = false
    @Volatile private var audioLeveling = audioLeveling
    @Volatile private var pausedForCache = false

    private var lastAppliedSelection: EngineTrackSelection? = null
    private var sidecarSubtitleUrl: String? = null

    /** Last transport problem libmpv logged, used to classify a failed open. */
    @Volatile private var lastStreamError: PlaybackFailure? = null

    private data class PendingLoad(
        val url: String,
        val startPositionMs: Long,
        val subtitleVttUrl: String?,
        val authorizationHeader: String?,
    )

    private val loadTimeout = Runnable {
        if (fileLoaded || released) return@Runnable
        reportOpenFailure()
    }

    /**
     * libmpv reports transport problems only through its log, so the HTTP status of a rejected
     * stream would otherwise be lost and a server error would look like a decoder error.
     */
    private val logObserver = object : MPVLib.LogObserver {
        override fun logMessage(prefix: String, level: Int, text: String) {
            if (level > MPVLib.MpvLogLevel.MPV_LOG_LEVEL_WARN) return
            Log.w(TAG, "mpv[$prefix] ${text.trimEnd()}")
            parseStreamError(text)?.let { lastStreamError = it }
        }
    }

    private val eventObserver = object : MPVLib.EventObserver {
        override fun eventProperty(property: String) = Unit

        override fun eventProperty(property: String, value: Long) = Unit

        override fun eventProperty(property: String, value: Double) {
            when (property) {
                "time-pos" -> positionMs = (value * 1000.0).toLong().coerceAtLeast(0L)
                "duration" -> totalDurationMs = (value * 1000.0).toLong().coerceAtLeast(0L)
                "demuxer-cache-time" -> cachedUntilMs = (value * 1000.0).toLong().coerceAtLeast(0L)
            }
        }

        override fun eventProperty(property: String, value: Boolean) {
            when (property) {
                "pause" -> {
                    paused = value
                    mainHandler.post { listener?.onPlayingChanged(!value) }
                }
                "paused-for-cache" -> {
                    pausedForCache = value
                }
                "eof-reached" -> if (value) {
                    // Mid-stream network drops must not look like a clean end (would mark watched
                    // and auto-advance). Prefer the last transport error from libmpv logs.
                    val streamError = lastStreamError
                    if (streamError != null &&
                        (streamError.kind == PlaybackFailureKind.Network ||
                            streamError.kind == PlaybackFailureKind.Server)
                    ) {
                        mainHandler.post { listener?.onError(streamError) }
                    } else {
                        mainHandler.post { listener?.onEnded() }
                    }
                }
            }
        }

        override fun eventProperty(property: String, value: String) = Unit

        override fun event(eventId: Int) {
            when (eventId) {
                MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED -> onFileLoaded()
                MPVLib.MpvEvent.MPV_EVENT_END_FILE -> {
                    if (!fileLoaded) {
                        reportOpenFailure()
                    } else {
                        val streamError = lastStreamError
                        if (streamError != null &&
                            (streamError.kind == PlaybackFailureKind.Network ||
                                streamError.kind == PlaybackFailureKind.Server)
                        ) {
                            mainHandler.post { listener?.onError(streamError) }
                        }
                    }
                }
            }
        }
    }

    override fun attach(container: ViewGroup) {
        container.removeAllViews()
        val view = SurfaceView(container.context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            keepScreenOn = true
            isFocusable = false
            isFocusableInTouchMode = false
        }
        view.holder.addCallback(surfaceCallback)
        surfaceView = view
        container.addView(view)
    }

    private val surfaceCallback = object : SurfaceHolder.Callback {
        override fun surfaceCreated(holder: SurfaceHolder) {
            commandHandler.post {
                if (released) return@post
                if (!ensureInitialized()) return@post
                runCatching {
                    mpv?.attachSurface(holder.surface)
                    mpv?.setOptionString("force-window", "yes")
                    mpv?.setOptionString("vo", "gpu")
                }.onFailure { Log.e(TAG, "attachSurface failed", it) }
                surfaceReady = true
                pendingLoad?.let { startPlayback(it) }
            }
        }

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            commandHandler.post {
                if (released) return@post
                runCatching { mpv?.setPropertyString("android-surface-size", "${width}x$height") }
            }
        }

        override fun surfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            val instance = mpv ?: return
            // Must not be deferred: libmpv would keep drawing into a dead surface.
            runCatching {
                instance.setPropertyString("vo", "null")
                instance.detachSurface()
            }.onFailure { Log.e(TAG, "detachSurface failed", it) }
        }
    }

    override fun load(
        url: String,
        startPositionMs: Long,
        subtitleVttUrl: String?,
        authorizationHeader: String?,
    ) {
        fileLoaded = false
        failureReported = false
        lastStreamError = null
        lastAppliedSelection = null
        sidecarSubtitleUrl = subtitleVttUrl
        positionMs = startPositionMs.coerceAtLeast(0L)
        totalDurationMs = 0L
        cachedUntilMs = 0L

        val request = PendingLoad(url, startPositionMs, subtitleVttUrl, authorizationHeader)
        pendingLoad = request
        mainHandler.removeCallbacks(loadTimeout)
        mainHandler.postDelayed(loadTimeout, LOAD_TIMEOUT_MS)

        commandHandler.post {
            if (released) return@post
            if (!ensureInitialized()) return@post
            if (surfaceReady) startPlayback(request)
        }
    }

    private fun startPlayback(request: PendingLoad) {
        val instance = mpv ?: return
        pendingLoad = null
        runCatching {
            val startSeconds = request.startPositionMs / 1000.0
            instance.setOptionString("start", if (startSeconds > 0) startSeconds.toString() else "0")
            val header = request.authorizationHeader
            if (header.isNullOrBlank()) {
                instance.setPropertyString("http-header-fields", "")
            } else {
                // mpv splits this list on commas, and the Jellyfin header contains them.
                val escaped = header.replace("\\", "\\\\").replace(",", "\\,")
                instance.setPropertyString("http-header-fields", "Authorization: $escaped")
            }
            instance.command(arrayOf("loadfile", request.url))
        }.onFailure {
            Log.e(TAG, "loadfile failed", it)
            reportOpenFailure()
        }
    }

    private fun onFileLoaded() {
        fileLoaded = true
        mainHandler.removeCallbacks(loadTimeout)
        commandHandler.post {
            if (released) return@post
            sidecarSubtitleUrl?.let { url ->
                runCatching { mpv?.command(arrayOf("sub-add", url, "select")) }
            }
            runCatching { mpv?.setPropertyBoolean("pause", false) }
        }
        mainHandler.post {
            listener?.onReady()
            listener?.onTracksAvailable()
        }
    }

    private fun ensureInitialized(): Boolean {
        mpv?.let { return true }
        val instance = runCatching { MPVLib.create(context) }
            .onFailure { Log.e(TAG, "MPVLib.create threw", it) }
            .getOrNull()
        if (instance == null) {
            reportFailure(
                PlaybackFailure(
                    PlaybackFailureKind.Other,
                    Strings.get(Strings.StringKey.PLAYBACK_ERROR_MPV_START),
                ),
            )
            return false
        }
        runCatching {
            instance.applyStartupOptions()
            instance.init()
            instance.observeProperties()
            instance.addObserver(eventObserver)
            instance.addLogObserver(logObserver)
        }.onFailure {
            Log.e(TAG, "mpv init failed", it)
            runCatching { instance.destroy() }
            reportFailure(
                PlaybackFailure(
                    PlaybackFailureKind.Other,
                    Strings.get(Strings.StringKey.PLAYBACK_ERROR_MPV_START),
                ),
            )
            return false
        }
        mpv = instance
        return true
    }

    private fun MPVLib.applyStartupOptions() {
        setOptionString("config", "no")
        setOptionString("vo", "gpu")
        setOptionString("gpu-context", "android")
        setOptionString("opengl-es", "yes")
        setOptionString("ao", "audiotrack")
        // Copy-back keeps hardware decoding where it works and lets libmpv drop to software
        // per-codec instead of failing the whole file, which is the point of this backend.
        setOptionString("hwdec", "mediacodec-copy")
        setOptionString("hwdec-codecs", "h264,hevc,vp8,vp9,av1,mpeg2video,mpeg4")
        setOptionString("hr-seek", "yes")
        setOptionString("keep-open", "always")
        setOptionString("save-position-on-quit", "no")
        setOptionString("cache", "yes")
        setOptionString("cache-pause-initial", "yes")
        setOptionString("demuxer-max-bytes", "48MiB")
        setOptionString("demuxer-max-back-bytes", "24MiB")
        setOptionString("force-window", "no")
        setOptionString("idle", "yes")
        setOptionString("af", audioFilterFor(audioLeveling))
        applySubtitleStyleOptions()
    }

    /** Same intent as the ExoPlayer processor, built from ffmpeg filters bundled with libmpv. */
    private fun audioFilterFor(mode: AudioLeveling): String = when (mode) {
        AudioLeveling.OFF -> ""
        AudioLeveling.LIGHT -> "lavfi=[dynaudnorm=f=500:g=31:m=2:p=0.89]"
        AudioLeveling.STRONG ->
            "lavfi=[acompressor=threshold=0.063:ratio=4:attack=5:release=150:makeup=2," +
                "dynaudnorm=f=250:g=15:m=4:p=0.89]"
    }

    /** Kept close to the ExoPlayer SubtitleView look; ASS/SSA styling is deliberately untouched. */
    private fun MPVLib.applySubtitleStyleOptions() {
        setOptionString("sub-ass-override", "no")
        setOptionString("sub-font-provider", "fontconfig")
        setOptionString("sub-fonts-dir", "/system/fonts")
        setOptionString("sub-font", "Roboto")
        setOptionString("sub-font-size", "42")
        setOptionString("sub-color", "#FFFFFFFF")
        setOptionString("sub-border-color", "#FF000000")
        setOptionString("sub-border-size", "2.5")
        setOptionString("sub-shadow-offset", "0")
        setOptionString("sub-margin-y", "44")
        setOptionString("sub-scale-with-window", "yes")
        setOptionString("sub-use-margins", "yes")
    }

    private fun MPVLib.observeProperties() {
        observeProperty("time-pos", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
        observeProperty("duration", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
        observeProperty("demuxer-cache-time", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
        observeProperty("pause", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
        observeProperty("paused-for-cache", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
        observeProperty("eof-reached", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
    }

    override fun play() {
        commandHandler.post { runCatching { mpv?.setPropertyBoolean("pause", false) } }
    }

    override fun pause() {
        commandHandler.post { runCatching { mpv?.setPropertyBoolean("pause", true) } }
    }

    override fun seekTo(positionMs: Long) {
        this.positionMs = positionMs.coerceAtLeast(0L)
        val seconds = positionMs.coerceAtLeast(0L) / 1000.0
        commandHandler.post {
            runCatching { mpv?.command(arrayOf("seek", seconds.toString(), "absolute")) }
        }
    }

    override fun setAudioLeveling(mode: AudioLeveling) {
        if (mode == audioLeveling) return
        audioLeveling = mode
        commandHandler.post {
            if (released) return@post
            runCatching { mpv?.setPropertyString("af", audioFilterFor(mode)) }
                .onFailure { Log.w(TAG, "af update failed", it) }
        }
    }

    override fun release() {
        if (released) return
        released = true
        listener = null
        mainHandler.removeCallbacks(loadTimeout)
        surfaceView?.holder?.removeCallback(surfaceCallback)
        surfaceView = null
        val instance = mpv
        mpv = null
        commandHandler.post {
            runCatching {
                instance?.removeObserver(eventObserver)
                instance?.removeLogObserver(logObserver)
                instance?.command(arrayOf("stop"))
                instance?.detachSurface()
                instance?.destroy()
            }.onFailure { Log.e(TAG, "mpv shutdown failed", it) }
            commandThread.quitSafely()
        }
    }

    override val currentPositionMs: Long
        get() = positionMs

    override val durationMs: Long
        get() = totalDurationMs

    override val bufferedPositionMs: Long
        get() = maxOf(cachedUntilMs, positionMs)

    override fun applyTracks(selection: EngineTrackSelection, force: Boolean) {
        if (!fileLoaded) return
        if (!force && selection == lastAppliedSelection) return
        lastAppliedSelection = selection
        commandHandler.post {
            val instance = mpv ?: return@post
            runCatching { instance.selectTracks(selection) }
                .onFailure { Log.e(TAG, "track selection failed", it) }
        }
    }

    private fun MPVLib.selectTracks(selection: EngineTrackSelection) {
        val tracks = readTrackList()

        selection.selectedAudioIndex?.let { jellyfinIndex ->
            tracks.firstOrNull { it.type == "audio" && it.ffIndex == jellyfinIndex }
                ?.let { setPropertyInt("aid", it.id) }
        }

        when {
            selection.subtitlesDisabled -> setPropertyString("sid", "no")
            selection.hasSidecarSubtitles -> {
                // sub-add appended it last, and external tracks carry no ffmpeg index.
                tracks.lastOrNull { it.type == "sub" && it.isExternal }
                    ?.let { setPropertyInt("sid", it.id) }
            }
            selection.selectedSubtitleIndex != null -> {
                tracks.firstOrNull { it.type == "sub" && it.ffIndex == selection.selectedSubtitleIndex }
                    ?.let { setPropertyInt("sid", it.id) }
                    ?: setPropertyString("sid", "no")
            }
            else -> setPropertyString("sid", "no")
        }
    }

    /**
     * libmpv exposes the track list as indexed sub-properties. `ff-index` is the ffmpeg stream
     * index, which is exactly what Jellyfin reports, so tracks map one to one.
     */
    private fun MPVLib.readTrackList(): List<MpvTrack> {
        val count = getPropertyInt("track-list/count") ?: return emptyList()
        return (0 until count).mapNotNull { index ->
            val id = getPropertyInt("track-list/$index/id") ?: return@mapNotNull null
            val type = getPropertyString("track-list/$index/type") ?: return@mapNotNull null
            MpvTrack(
                id = id,
                type = type,
                ffIndex = getPropertyInt("track-list/$index/ff-index"),
                isExternal = getPropertyBoolean("track-list/$index/external") ?: false,
            )
        }
    }

    private data class MpvTrack(
        val id: Int,
        val type: String,
        val ffIndex: Int?,
        val isExternal: Boolean,
    )

    /**
     * A failed open is only a decoder problem when the stream actually arrived. If libmpv logged
     * a transport error first, that is the real cause and swapping backends will not help.
     */
    private fun reportOpenFailure() {
        reportFailure(
            lastStreamError ?: PlaybackFailure(
                kind = PlaybackFailureKind.Decoder,
                message = Strings.get(Strings.StringKey.PLAYBACK_ERROR_MPV_OPEN),
            ),
        )
    }

    private fun parseStreamError(text: String): PlaybackFailure? {
        val status = HTTP_STATUS_PATTERN.find(text)?.groupValues?.get(1)?.toIntOrNull()
        if (status != null && status >= 400) {
            return PlaybackFailure(
                kind = PlaybackFailureKind.Server,
                message = Strings.get(Strings.StringKey.PLAYBACK_ERROR_SERVER),
                httpStatus = status,
            )
        }
        val lowered = text.lowercase()
        return when {
            NETWORK_ERROR_MARKERS.any { lowered.contains(it) } ->
                PlaybackFailure(
                    PlaybackFailureKind.Network,
                    Strings.get(Strings.StringKey.PLAYBACK_ERROR_NETWORK),
                )
            else -> null
        }
    }

    private fun reportFailure(failure: PlaybackFailure) {
        if (failureReported || released) return
        failureReported = true
        mainHandler.post {
            mainHandler.removeCallbacks(loadTimeout)
            listener?.onError(failure)
        }
    }
}

private val HTTP_STATUS_PATTERN = Regex("""(?:HTTP\s+error|Server returned)\s+(\d{3})""", RegexOption.IGNORE_CASE)

private val NETWORK_ERROR_MARKERS = listOf(
    "connection refused",
    "connection reset",
    "connection timed out",
    "network is unreachable",
    "failed to resolve",
    "name or service not known",
    "tls",
)
