package com.finstream.android.core.viewmodel

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.android.core.playback.DecoderBlocklistStore
import com.finstream.android.core.playback.PlaybackFailure
import com.finstream.android.core.playback.PlaybackFailureKind
import com.finstream.android.core.playback.RemotePlayerBridge
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.MediaSegment
import com.finstream.shared.model.MediaSourceInfo
import com.finstream.shared.model.PlaybackSession
import com.finstream.shared.model.PlaybackStream
import com.finstream.shared.model.PlayMethod
import com.finstream.shared.model.PlayerAudioTrack
import com.finstream.shared.model.PlayerSubtitleTrack
import com.finstream.shared.model.sanitizeLaunchTicks
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.PlaybackRepository
import com.finstream.shared.network.SessionUnauthorizedHandler
import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.android.core.homescreen.TvHomeScreenBridge
import com.finstream.android.core.download.DownloadRepository
import com.finstream.android.core.download.PlaybackProgressSync
import com.finstream.shared.settings.DefaultSubtitlePreference
import com.finstream.shared.settings.VideoEngine
import com.finstream.shared.playback.PlaybackBingePolicy
import com.finstream.shared.playback.PlaybackOutroPolicy
import com.finstream.shared.playback.SkipPillVisibility
import com.finstream.shared.playback.TimeRangeTicks
import com.finstream.shared.playback.TrickplayFrame
import com.finstream.shared.playback.TrickplayManifest
import com.finstream.shared.playback.TrickplayResolver
import com.finstream.shared.playback.resolveTrickplayManifestSource
import com.finstream.shared.playback.resolveOutroWindow
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "PlayerViewModel"

enum class SkipSegmentType {
    Intro,
    Recap,
    Outro,
}

/** Seek target offset before EOF so the player still emits its own end-of-media event. */
private const val END_OF_FILE_SKIP_MARGIN_MS = 250L

/** Fallback delay after which the end-of-media event is assumed lost (stalled transcode). */
private const val END_OF_FILE_WATCHDOG_MS = 5_000L

/** How long to wait for Jellyfin after the stream dies before leaving the player. */
private const val SERVER_RECONNECT_WINDOW_MS = 60_000L

/** Pause between server probes so a restart has time to bind the port. */
private const val SERVER_RECONNECT_PROBE_INTERVAL_MS = 2_000L

/** One probe must not sit on the shared client's 30s connect timeout. */
private const val SERVER_RECONNECT_PROBE_TIMEOUT_MS = 3_000L

/** After zero-start load, accept engine position as "started" once within this window. */
private const val ZERO_START_CONFIRM_MAX_MS = 5_000L

/** Reject stale EOF polls (≥ this fraction of duration) until zero-start is confirmed. */
private const val ZERO_START_EOF_REJECT_FRACTION = 0.90

enum class TracksPickerMode {
    None,
    Audio,
    Subtitles,
}

/** Backend that should currently render the video surface. */
enum class ActivePlaybackEngine {
    Exo,
    Mpv,
}

data class PlayerUiState(
    val isLoading: Boolean = true,
    val item: MediaItem? = null,
    val session: PlaybackSession? = null,
    val stream: PlaybackStream? = null,
    val titleLine: String = "",
    val subtitleLine: String = "",
    val logoUrl: String? = null,
    val hasNextEpisode: Boolean = false,
    val currentAudioLabel: String = "",
    val currentSubtitleLabel: String = "",
    val tracksPickerMode: TracksPickerMode = TracksPickerMode.None,
    val showControls: Boolean = true,
    val isPaused: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedProgress: Float = 0f,
    val showSkipIntro: Boolean = false,
    val showSkipRecap: Boolean = false,
    val showSkipOutro: Boolean = false,
    val showNextEpisodeOverlay: Boolean = false,
    val nextEpisodeCountdownSeconds: Int? = null,
    val nextEpisodeSubtitleLine: String = "",
    val nextEpisodeImageUrl: String? = null,
    val showBingeBreakPrompt: Boolean = false,
    val watchCreditsMode: Boolean = false,
    val autoplayNextEpisodeEnabled: Boolean = true,
    val outroWindow: TimeRangeTicks? = null,
    val nextEpisode: MediaItem? = null,
    val audioTracks: List<PlayerAudioTrack> = emptyList(),
    val subtitleTracks: List<PlayerSubtitleTrack> = emptyList(),
    val selectedAudioIndex: Int? = null,
    val selectedSubtitleIndex: Int? = null,
    val pendingAudioIndex: Int? = null,
    val pendingSubtitleIndex: Int? = null,
    val showTracksMenu: Boolean = false,
    val subtitleVttUrl: String? = null,
    val subtitlesDisabled: Boolean = false,
    val tracksGeneration: Int = 0,
    val streamReloadToken: Int = 0,
    val isDirectStream: Boolean = false,
    val activeEngine: ActivePlaybackEngine = ActivePlaybackEngine.Exo,
    val isScrubbing: Boolean = false,
    val scrubPreviewFraction: Float? = null,
    val scrubPreviewPositionMs: Long = 0L,
    val scrubPreviewFrame: TrickplayFrame? = null,
    val trickplayManifest: TrickplayManifest? = null,
    val trickplayItemId: String = "",
    val trickplayMediaSourceId: String = "",
    val error: String? = null,
    val seekHintSeconds: Int? = null,
    val playMethodLabel: String = "",
    /** Android TV: switch the display refresh rate to the video frame rate before playback. */
    val matchFrameRate: Boolean = false,
    /** One-shot: PlayerScreen should exit (flush + onBack) after content ends with no autoplay next. */
    val exitAfterPlaybackEnd: Boolean = false,
)

class PlayerViewModel(
    private val libraryRepository: LibraryRepository,
    private val playbackRepository: PlaybackRepository,
    private val appSettingsStorage: AppSettingsStorage,
    private val tvHomeScreenBridge: TvHomeScreenBridge,
    private val downloadRepository: DownloadRepository? = null,
    private val playbackProgressSync: PlaybackProgressSync? = null,
    private val decoderBlocklist: DecoderBlocklistStore? = null,
    private val remotePlayerBridge: RemotePlayerBridge? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        remotePlayerBridge?.controller = object : RemotePlayerBridge.Controller {
            override fun pausePlayback() = this@PlayerViewModel.pausePlayback()
            override fun resumePlayback() = this@PlayerViewModel.resumePlayback()
            override fun seekToTicks(ticks: Long) = this@PlayerViewModel.seekToTicks(ticks)
        }
    }

    private var progressJob: Job? = null
    private var loadJob: Job? = null
    private var hideControlsJob: Job? = null
    private var seekHintJob: Job? = null
    private var endOfFileWatchdogJob: Job? = null
    private var seekLockUntilMs: Long = 0L
    private var currentPositionTicks: Long = 0
    private var currentItemId: String = ""
    private var currentStartTicks: Long = 0L
    /** Bumps on every [load]/loadDirectUrl]; stale async work must exit when generation mismatches. */
    private var loadGeneration: Long = 0L
    /** False until ExoPlayer reports a position near [currentStartTicks] after resume load. */
    private var resumeSeekConfirmed: Boolean = true
    /**
     * True from [load]/[loadDirectUrl] until [onEngineMediaBound]: ignore engine polls so a
     * stale EOF position from the previous item cannot pollute [PlayerUiState.positionMs]
     * before PlayerScreen binds the new URL.
     */
    private var awaitingEngineBind: Boolean = false
    /**
     * After a zero-start load (binge / play from start), reject near-EOF polls until the
     * engine reports a position near the beginning at least once.
     */
    private var zeroStartPlaybackConfirmed: Boolean = true
    private var resolvedOutroWindow: TimeRangeTicks? = null
    private var resolvedOutroWindowDurationTicks: Long = -1L
    private var autoplayDismissedForEpisode: Boolean = false
    private var bingeEpisodesCompleted: Int = 0
    private var isBingeContinuationLoad: Boolean = false
    private var selectedAudioIndex: Int? = null
    private var selectedSubtitleIndex: Int? = null
    private var subtitlesDisabled: Boolean = false
    private var defaultSubtitlePreference: DefaultSubtitlePreference = DefaultSubtitlePreference.OFF
    private var isDirectStream: Boolean = false
    /** True while playing a finished offline download (not a trailer). */
    private var isLocalDownloadPlayback: Boolean = false
    private var scrubStartPositionMs: Long = 0L
    private var progressFlushed: Boolean = false
    private var enginePreference: VideoEngine = VideoEngine.AUTO
    private var matchFrameRatePreference: Boolean = false
    /** Set by the player screen: false when libmpv cannot run (API < 26 or module missing). */
    private var mpvSupported: Boolean = false
    private var activeEngine: ActivePlaybackEngine = ActivePlaybackEngine.Exo
    private var triedMpvFallback: Boolean = false
    private var triedTranscodeFallback: Boolean = false
    private var forceVideoTranscodeActive: Boolean = false
    /** Network/5xx transcode attempt should fall into the server-reconnect loop if it cannot start. */
    private var transcodeFallbackFeedsReconnect: Boolean = false
    private var reconnectJob: Job? = null
    /** Elapsed-realtime deadline for the current outage. 0 means playback is healthy. */
    private var reconnectUntilMs: Long = 0L
    /** Position captured when the outage started, so a dying player cannot rewind it to zero. */
    private var reconnectPositionTicks: Long = 0L
    /** True after a fresh stream was requested and we are waiting for the engine to become ready. */
    private var reconnectResumeReady: Boolean = false
    /** User already left; a late probe must not pop another screen. */
    private var playerLeaving: Boolean = false

    private val introSkipGate = SkipPillEntryGate()
    private val recapSkipGate = SkipPillEntryGate()
    private val outroSkipGate = SkipPillEntryGate()

    fun load(itemId: String, startTicks: Long) {
        // Sync clear before any suspend so PlayerScreen cannot attach the previous stream
        // (nav itemId change race) or poll EOF ticks into the next binge episode.
        playerLeaving = false
        loadJob?.cancel()
        hideControlsJob?.cancel()
        endOfFileWatchdogJob?.cancel()
        progressJob?.cancel()
        cancelServerReconnect()
        isDirectStream = false
        isLocalDownloadPlayback = false
        progressFlushed = false
        val bingeContinuation = isBingeContinuationLoad
        val generation = ++loadGeneration
        currentItemId = itemId
        currentStartTicks = startTicks
        currentPositionTicks = startTicks
        resumeSeekConfirmed = startTicks <= 0L
        awaitingEngineBind = true
        zeroStartPlaybackConfirmed = startTicks > 0L
        // Resume seek OR binge: ignore dead engine polls until the new media binds.
        if (startTicks > 0L || bingeContinuation) {
            lockPositionUpdates(2_500L)
        }
        resolvedOutroWindow = null
        resolvedOutroWindowDurationTicks = -1L
        autoplayDismissedForEpisode = false
        resetSkipPillGates()
        if (!bingeContinuation) {
            bingeEpisodesCompleted = 0
        }
        isBingeContinuationLoad = false
        selectedAudioIndex = null
        selectedSubtitleIndex = null
        triedMpvFallback = false
        triedTranscodeFallback = false
        forceVideoTranscodeActive = false
        _uiState.value = PlayerUiState(
            isLoading = true,
            activeEngine = activeEngine,
        )
        loadJob = viewModelScope.launch {
            val playbackSettings = appSettingsStorage.getPlaybackSettings()
            if (generation != loadGeneration) return@launch
            defaultSubtitlePreference = playbackSettings.defaultSubtitlePreference
            subtitlesDisabled = defaultSubtitlePreference == DefaultSubtitlePreference.OFF
            applyEnginePreference(playbackSettings.videoEngine)
            matchFrameRatePreference = playbackSettings.matchFrameRate
            _uiState.value = PlayerUiState(
                isLoading = true,
                autoplayNextEpisodeEnabled = playbackSettings.autoplayNextEpisode,
                activeEngine = activeEngine,
            )
            runCatching {
                val localUri = downloadRepository?.localPlaybackUri(itemId)
                if (generation != loadGeneration || itemId != currentItemId) return@launch
                if (localUri != null) {
                    loadLocalPlayback(
                        itemId = itemId,
                        localUri = localUri,
                        startTicks = startTicks,
                        ignoreStoredResume = bingeContinuation,
                        loadGeneration = generation,
                    )
                } else {
                    loadPlayback(itemId, startTicks, generation)
                }
            }.onFailure { error ->
                if (generation != loadGeneration || itemId != currentItemId) return@launch
                _uiState.value = PlayerUiState(
                    isLoading = false,
                    error = error.message,
                    autoplayNextEpisodeEnabled = playbackSettings.autoplayNextEpisode,
                    activeEngine = activeEngine,
                )
            }
        }
    }

    fun loadDirectUrl(url: String, title: String) {
        playerLeaving = false
        loadJob?.cancel()
        hideControlsJob?.cancel()
        endOfFileWatchdogJob?.cancel()
        progressJob?.cancel()
        cancelServerReconnect()
        isDirectStream = true
        isLocalDownloadPlayback = false
        progressFlushed = false
        val generation = ++loadGeneration
        currentItemId = ""
        currentStartTicks = 0L
        currentPositionTicks = 0L
        resumeSeekConfirmed = true
        awaitingEngineBind = true
        zeroStartPlaybackConfirmed = false
        resolvedOutroWindow = null
        resolvedOutroWindowDurationTicks = -1L
        autoplayDismissedForEpisode = false
        resetSkipPillGates()
        if (!isBingeContinuationLoad) {
            bingeEpisodesCompleted = 0
        }
        isBingeContinuationLoad = false
        selectedAudioIndex = null
        selectedSubtitleIndex = null
        triedMpvFallback = false
        triedTranscodeFallback = false
        forceVideoTranscodeActive = false
        _uiState.value = PlayerUiState(
            isLoading = true,
            activeEngine = activeEngine,
        )
        loadJob = viewModelScope.launch {
            val playbackSettings = appSettingsStorage.getPlaybackSettings()
            if (generation != loadGeneration) return@launch
            defaultSubtitlePreference = playbackSettings.defaultSubtitlePreference
            subtitlesDisabled = defaultSubtitlePreference == DefaultSubtitlePreference.OFF
            applyEnginePreference(playbackSettings.videoEngine)
            _uiState.value = PlayerUiState(
                isLoading = true,
                autoplayNextEpisodeEnabled = playbackSettings.autoplayNextEpisode,
                activeEngine = activeEngine,
            )
            val stream = PlaybackStream(
                itemId = "",
                mediaSourceId = "",
                url = url,
                isTranscoded = false,
                playMethod = PlayMethod.DirectPlay,
                playSessionId = null,
            )
            if (generation != loadGeneration) return@launch
            _uiState.value = PlayerUiState(
                isLoading = false,
                stream = stream,
                titleLine = title,
                subtitleLine = "",
                showControls = false,
                isDirectStream = true,
                autoplayNextEpisodeEnabled = playbackSettings.autoplayNextEpisode,
                streamReloadToken = _uiState.value.streamReloadToken + 1,
                activeEngine = activeEngine,
            )
            peekControlsBriefly()
        }
    }

    /** Jellyfin item currently being loaded/played; empty for direct URL / trailer streams. */
    fun activePlaybackItemId(): String = currentItemId

    private suspend fun loadLocalPlayback(
        itemId: String,
        localUri: String,
        startTicks: Long,
        ignoreStoredResume: Boolean,
        loadGeneration: Long,
    ) {
        if (loadGeneration != this.loadGeneration || itemId != currentItemId) return
        isLocalDownloadPlayback = true
        isDirectStream = false
        val item = runCatching { libraryRepository.getItem(itemId) }.getOrNull()
        if (loadGeneration != this.loadGeneration || itemId != currentItemId) return
        val effectiveStartTicks = if (ignoreStoredResume) {
            val ticks = startTicks.coerceAtLeast(0L)
            if (item != null) sanitizeLaunchTicks(ticks, item) else ticks
        } else {
            val localResume = playbackProgressSync?.localResumeTicks(itemId) ?: 0L
            val serverResume = item?.resumePlaybackTicks() ?: 0L
            val mergedStartTicks = maxOf(
                startTicks.coerceAtLeast(0L),
                localResume,
                serverResume,
            )
            if (item != null) {
                sanitizeLaunchTicks(mergedStartTicks, item)
            } else {
                mergedStartTicks
            }
        }
        if (loadGeneration != this.loadGeneration || itemId != currentItemId) return
        currentStartTicks = effectiveStartTicks
        currentPositionTicks = effectiveStartTicks
        resumeSeekConfirmed = effectiveStartTicks <= 0L
        if (effectiveStartTicks <= 0L) {
            zeroStartPlaybackConfirmed = false
        }
        val stream = PlaybackStream(
            itemId = itemId,
            mediaSourceId = PlaybackProgressSync.LOCAL_MEDIA_SOURCE_ID,
            url = localUri,
            isTranscoded = false,
            playMethod = PlayMethod.DirectPlay,
            playSessionId = null,
        )
        val (titleLine, subtitleLine) = if (item != null) {
            formatTitleLines(item)
        } else {
            (downloadRepository?.get(itemId)?.title.orEmpty()) to ""
        }
        val autoplayEnabled = appSettingsStorage.getPlaybackSettings().autoplayNextEpisode
        _uiState.value = PlayerUiState(
            isLoading = false,
            session = null,
            stream = stream,
            item = item,
            titleLine = titleLine,
            subtitleLine = subtitleLine,
            logoUrl = item?.let { libraryRepository.logoUrl(it) },
            durationMs = item?.runTimeTicks?.div(10_000L) ?: 0L,
            positionMs = effectiveStartTicks / 10_000L,
            autoplayNextEpisodeEnabled = autoplayEnabled,
            streamReloadToken = _uiState.value.streamReloadToken + 1,
            activeEngine = activeEngine,
        )
        startProgressReporting(itemId, stream)
        peekControlsBriefly()

        viewModelScope.launch {
            delay(500L)
            if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@launch
            val reported = runCatching {
                playbackRepository.reportStart(
                    itemId = itemId,
                    mediaSourceId = stream.mediaSourceId,
                    playSessionId = stream.playSessionId,
                    positionTicks = effectiveStartTicks,
                    playMethod = stream.playMethod,
                )
            }.isSuccess
            if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@launch
            if (reported) {
                playbackProgressSync?.clearProgress(itemId)
                playbackProgressSync?.cacheLocalPosition(itemId, currentPositionTicks)
            } else {
                playbackProgressSync?.rememberProgress(itemId, currentPositionTicks)
            }
        }
        viewModelScope.launch {
            val segments = runCatching { playbackRepository.getMediaSegments(itemId) }.getOrDefault(emptyList())
            if (segments.isEmpty()) return@launch
            if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@launch
            val current = _uiState.value
            if (current.stream?.itemId != itemId) return@launch
            val localSession = PlaybackSession(
                stream = stream,
                mediaSource = MediaSourceInfo(
                    id = PlaybackProgressSync.LOCAL_MEDIA_SOURCE_ID,
                    supportsDirectPlay = true,
                    supportsDirectStream = true,
                    supportsTranscoding = false,
                ),
                audioTracks = emptyList(),
                subtitleTracks = emptyList(),
                segments = segments,
                selectedAudioIndex = null,
                selectedSubtitleIndex = null,
            )
            _uiState.value = current.copy(session = localSession)
        }
        viewModelScope.launch {
            val nextEpisode = item?.seriesId?.let { seriesId ->
                if (item.type == JellyfinItemType.Episode) {
                    runCatching { playbackRepository.getNextEpisode(seriesId, itemId) }.getOrNull()
                } else {
                    null
                }
            }
            if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@launch
            if (_uiState.value.stream?.itemId == itemId) {
                _uiState.value = _uiState.value.copy(
                    nextEpisode = nextEpisode,
                    hasNextEpisode = nextEpisode != null,
                    nextEpisodeSubtitleLine = nextEpisode?.let(::formatNextEpisodeLine).orEmpty(),
                    nextEpisodeImageUrl = nextEpisode?.let(::nextEpisodeThumbnailUrl),
                )
            }
        }
    }

    private suspend fun loadPlayback(itemId: String, startTicks: Long, loadGeneration: Long) {
        coroutineScope {
            if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@coroutineScope
            val item = libraryRepository.getItem(itemId)
            if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@coroutineScope
            val effectiveStartTicks = sanitizeLaunchTicks(startTicks, item)
            currentStartTicks = effectiveStartTicks
            currentPositionTicks = effectiveStartTicks
            resumeSeekConfirmed = effectiveStartTicks <= 0L
            if (effectiveStartTicks <= 0L) {
                zeroStartPlaybackConfirmed = false
            }

            val session = playbackRepository.getPlaybackSession(
                itemId = itemId,
                startPositionTicks = effectiveStartTicks,
                audioStreamIndex = selectedAudioIndex,
                subtitleStreamIndex = selectedSubtitleIndex,
                subtitlesDisabled = subtitlesDisabled,
                forceVideoTranscode = forceVideoTranscodeActive,
                decoderBlocklist = decoderBlocklist?.signatures().orEmpty(),
            )
            if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@coroutineScope
            selectedAudioIndex = session.selectedAudioIndex
            selectedSubtitleIndex = session.selectedSubtitleIndex
            if (defaultSubtitlePreference != DefaultSubtitlePreference.OFF) {
                subtitlesDisabled = session.selectedSubtitleIndex == null
            }

            val subtitleVttUrl = if (subtitlesDisabled) {
                null
            } else {
                session.selectedSubtitleIndex?.let { index ->
                    playbackRepository.subtitleUrl(itemId, session.stream.mediaSourceId, index)
                }
            }

            val autoplayEnabled = appSettingsStorage.getPlaybackSettings().autoplayNextEpisode
            startProgressReporting(itemId, session.stream)
            val streamReloadToken = _uiState.value.streamReloadToken + 1
            val (titleLine, subtitleLine) = formatTitleLines(item)
            val trickplaySource = resolveTrickplayManifestSource(
                manifests = item.trickplayManifests,
                playbackMediaSourceId = session.stream.mediaSourceId,
            )
            if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@coroutineScope
            _uiState.value = PlayerUiState(
                isLoading = false,
                session = session,
                stream = session.stream,
                item = item,
                titleLine = titleLine,
                subtitleLine = subtitleLine,
                logoUrl = libraryRepository.logoUrl(item),
                durationMs = item.runTimeTicks?.div(10_000L) ?: 0L,
                showControls = false,
                playMethodLabel = Strings.playMethodLabel(session.stream.playMethod),
                positionMs = effectiveStartTicks / 10_000L,
                audioTracks = session.audioTracks,
                subtitleTracks = session.subtitleTracks,
                selectedAudioIndex = session.selectedAudioIndex,
                selectedSubtitleIndex = session.selectedSubtitleIndex,
                subtitleVttUrl = subtitleVttUrl,
                subtitlesDisabled = subtitlesDisabled,
                autoplayNextEpisodeEnabled = autoplayEnabled,
                streamReloadToken = streamReloadToken,
                trickplayManifest = trickplaySource?.manifest,
                trickplayItemId = itemId,
                trickplayMediaSourceId = trickplaySource?.mediaSourceId.orEmpty(),
                activeEngine = activeEngine,
                matchFrameRate = matchFrameRatePreference,
            ).withTrackLabels()
            peekControlsBriefly()

            launch {
                delay(500L)
                if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@launch
                runCatching {
                    playbackRepository.reportStart(
                        itemId = itemId,
                        mediaSourceId = session.stream.mediaSourceId,
                        playSessionId = session.stream.playSessionId,
                        positionTicks = effectiveStartTicks,
                        playMethod = session.stream.playMethod,
                    )
                }
            }
            launch {
                val segments = playbackRepository.getMediaSegments(itemId)
                if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@launch
                val current = _uiState.value
                if (current.stream?.itemId != itemId) return@launch
                val updatedSession = current.session?.copy(segments = segments) ?: return@launch
                _uiState.value = current.copy(session = updatedSession)
            }
            launch {
                val nextEpisode = item.seriesId?.let { seriesId ->
                    if (item.type == JellyfinItemType.Episode) {
                        playbackRepository.getNextEpisode(seriesId, itemId)
                    } else {
                        null
                    }
                }
                if (loadGeneration != this@PlayerViewModel.loadGeneration || itemId != currentItemId) return@launch
                if (_uiState.value.stream?.itemId != itemId) return@launch
                _uiState.value = _uiState.value.copy(
                    nextEpisode = nextEpisode,
                    hasNextEpisode = nextEpisode != null,
                    nextEpisodeSubtitleLine = nextEpisode?.let(::formatNextEpisodeLine).orEmpty(),
                    nextEpisodeImageUrl = nextEpisode?.let(::nextEpisodeThumbnailUrl),
                )
            }
        }
    }

    fun onPositionChanged(positionMs: Long, durationMs: Long, bufferedProgress: Float) {
        val current = _uiState.value
        if (current.isLoading) return
        if (awaitingEngineBind) return
        if (current.isScrubbing) return
        if (current.showBingeBreakPrompt) return
        if (System.currentTimeMillis() < seekLockUntilMs) return
        val stream = current.stream ?: return
        // Activity-scoped ViewModel can briefly see the previous film's Exo position after
        // currentItemId already switched; never let that pollute the next item's ticks.
        // Direct URL / trailer streams use a blank itemId and are exempt.
        if (stream.itemId.isNotEmpty() && stream.itemId != currentItemId) return

        val knownDurationMs = current.durationMs
        val durationCoercedMs = when {
            durationMs > 0L -> durationMs
            knownDurationMs > 0L -> knownDurationMs
            else -> 0L
        }

        // After binge / play-from-start, stale Exo EOF polls must not mark the new item as ended.
        if (!zeroStartPlaybackConfirmed && currentStartTicks <= 0L && durationCoercedMs > 0L) {
            val nearStart = positionMs <= ZERO_START_CONFIRM_MAX_MS
            val nearEof = positionMs.toDouble() / durationCoercedMs.toDouble() >= ZERO_START_EOF_REJECT_FRACTION
            if (nearEof && !nearStart) return
            if (nearStart) {
                zeroStartPlaybackConfirmed = true
            }
        }

        val pendingResumeMs = if (!resumeSeekConfirmed && currentStartTicks > 0L) {
            currentStartTicks / 10_000L
        } else {
            0L
        }
        // DirectPlay starts at 0 until seek sticks; don't clobber the resume target with early polls.
        if (pendingResumeMs > 0L && positionMs < pendingResumeMs - 1_500L) {
            if (durationCoercedMs > 0L && current.durationMs <= 0L) {
                _uiState.value = current.copy(durationMs = durationCoercedMs)
            }
            return
        }
        if (pendingResumeMs > 0L && positionMs >= pendingResumeMs - 1_500L) {
            resumeSeekConfirmed = true
        }

        val resolvedPositionMs = when {
            positionMs > 0L -> positionMs
            current.isPaused && current.positionMs > 0L -> current.positionMs
            else -> positionMs.coerceAtLeast(0L)
        }
        currentPositionTicks = resolvedPositionMs * 10_000L

        val segments = current.session?.segments.orEmpty()
        val durationTicks = durationCoercedMs * 10_000L

        if (durationTicks > 0L && (resolvedOutroWindow == null || resolvedOutroWindowDurationTicks != durationTicks)) {
            resolvedOutroWindow = resolveOutroWindow(
                segments = segments,
                durationTicks = durationTicks,
            )
            resolvedOutroWindowDurationTicks = durationTicks
            _uiState.value = _uiState.value.copy(outroWindow = resolvedOutroWindow)
        }

        val outroWindow = resolvedOutroWindow
        val inOutroZone = PlaybackOutroPolicy.isInOutroZone(currentPositionTicks, outroWindow)
        val inCountdownZone = PlaybackOutroPolicy.isInAutoplayCountdownZone(
            positionMs = resolvedPositionMs,
            durationMs = durationCoercedMs,
        )
        val hasNextEpisode = current.nextEpisode != null

        val inIntroZone = isInSegment(segments, "Intro", currentPositionTicks)
        val inRecapZone = isInSegment(segments, "Recap", currentPositionTicks)

        val showNextEpisodeOverlay = PlaybackOutroPolicy.shouldShowNextEpisodeOverlay(
            inCountdownZone = inCountdownZone,
            hasNextEpisode = hasNextEpisode,
            autoplayEnabled = current.autoplayNextEpisodeEnabled,
            watchCreditsMode = current.watchCreditsMode,
            autoplayDismissedForEpisode = autoplayDismissedForEpisode,
        )
        val inOutroSkipZone = PlaybackOutroPolicy.shouldShowSkipCreditsPill(
            inOutroZone = inOutroZone,
            hasNextEpisode = hasNextEpisode,
            autoplayEnabled = current.autoplayNextEpisodeEnabled,
            showNextEpisodeOverlay = showNextEpisodeOverlay,
        )
        updateSkipPillGate(introSkipGate, inIntroZone)
        updateSkipPillGate(recapSkipGate, inRecapZone)
        updateSkipPillGate(outroSkipGate, inOutroSkipZone)

        val showControls = current.showControls
        val showSkipIntro = SkipPillVisibility.shouldShow(
            inZone = introSkipGate.inZone,
            autoHiddenForCurrentEntry = introSkipGate.autoHidden,
            showControls = showControls,
        )
        val showSkipRecap = SkipPillVisibility.shouldShow(
            inZone = recapSkipGate.inZone,
            autoHiddenForCurrentEntry = recapSkipGate.autoHidden,
            showControls = showControls,
        )
        val showSkipOutro = SkipPillVisibility.shouldShow(
            inZone = outroSkipGate.inZone,
            autoHiddenForCurrentEntry = outroSkipGate.autoHidden,
            showControls = showControls,
        )
        val nextEpisodeCountdownSeconds = if (showNextEpisodeOverlay) {
            PlaybackOutroPolicy.countdownSecondsRemaining(
                positionMs = resolvedPositionMs,
                durationMs = durationCoercedMs,
            )
        } else {
            null
        }

        _uiState.value = current.copy(
            positionMs = resolvedPositionMs,
            durationMs = durationCoercedMs,
            bufferedProgress = bufferedProgress,
            showSkipIntro = showSkipIntro,
            showSkipRecap = showSkipRecap,
            showSkipOutro = showSkipOutro,
            showNextEpisodeOverlay = showNextEpisodeOverlay,
            nextEpisodeCountdownSeconds = nextEpisodeCountdownSeconds,
        )
    }

    fun setPaused(paused: Boolean) {
        _uiState.value = _uiState.value.copy(isPaused = paused)
    }

    /** Engine reached READY on the stream requested after the server came back. */
    fun onEngineReady() {
        if (!reconnectResumeReady) return
        reconnectResumeReady = false
        reconnectUntilMs = 0L
        reconnectJob?.cancel()
        reconnectJob = null
    }

    /** User left the player (back, or the screen is going away). Stop probing. */
    fun onPlayerLeaving() {
        playerLeaving = true
        cancelServerReconnect()
        loadJob?.cancel()
    }

    fun togglePlayPause(): Boolean {
        val paused = !_uiState.value.isPaused
        _uiState.value = _uiState.value.copy(isPaused = paused, showControls = true)
        refreshSkipPillVisibility()
        scheduleHideControls()
        return !paused
    }

    fun resumePlayback() {
        if (!_uiState.value.isPaused) return
        _uiState.value = _uiState.value.copy(isPaused = false, showControls = true)
        refreshSkipPillVisibility()
        scheduleHideControls()
    }

    fun pausePlayback() {
        pauseAndShowControls()
    }

    fun pauseAndShowControls() {
        hideControlsJob?.cancel()
        _uiState.value = _uiState.value.copy(isPaused = true, showControls = true)
        refreshSkipPillVisibility()
    }

    fun showControls() {
        hideControlsJob?.cancel()
        _uiState.value = _uiState.value.copy(showControls = true)
        refreshSkipPillVisibility()
        if (!_uiState.value.isPaused && !isTracksUiOpen()) {
            scheduleHideControls()
        }
    }

    fun peekControls() {
        showControls()
    }

    fun hideControls() {
        hideControlsJob?.cancel()
        _uiState.value = _uiState.value.copy(showControls = false)
        refreshSkipPillVisibility()
    }

    private fun peekControlsBriefly() {
        showControls()
        hideControlsJob?.cancel()
        hideControlsJob = viewModelScope.launch {
            delay(2_000)
            if (isActive && !_uiState.value.isPaused && !isTracksUiOpen()) {
                _uiState.value = _uiState.value.copy(showControls = false)
                refreshSkipPillVisibility()
            }
        }
    }

    fun toggleControls() {
        if (_uiState.value.showControls) {
            hideControlsJob?.cancel()
            _uiState.value = _uiState.value.copy(showControls = false)
            refreshSkipPillVisibility()
        } else {
            showControls()
        }
    }

    fun toggleTracksMenu() {
        val show = !_uiState.value.showTracksMenu
        hideControlsJob?.cancel()
        if (show) {
            _uiState.value = _uiState.value.copy(
                showTracksMenu = true,
                tracksPickerMode = TracksPickerMode.None,
                showControls = true,
                pendingAudioIndex = _uiState.value.selectedAudioIndex,
                pendingSubtitleIndex = if (subtitlesDisabled) {
                    null
                } else {
                    _uiState.value.selectedSubtitleIndex
                },
            )
        } else {
            _uiState.value = _uiState.value.copy(showTracksMenu = false)
            scheduleHideControls()
        }
    }

    fun openAudioPicker() {
        hideControlsJob?.cancel()
        _uiState.value = _uiState.value.copy(
            tracksPickerMode = TracksPickerMode.Audio,
            showTracksMenu = false,
            showControls = true,
        )
    }

    fun openSubtitlesPicker() {
        hideControlsJob?.cancel()
        _uiState.value = _uiState.value.copy(
            tracksPickerMode = TracksPickerMode.Subtitles,
            showTracksMenu = false,
            showControls = true,
        )
    }

    fun closeTracksPicker() {
        _uiState.value = _uiState.value.copy(tracksPickerMode = TracksPickerMode.None)
        scheduleHideControls()
    }

    fun applyAudioTrack(index: Int) {
        if (selectedAudioIndex == index) {
            closeTracksPicker()
            return
        }
        val revertAudio = selectedAudioIndex
        val revertSubtitle = selectedSubtitleIndex
        val revertSubtitlesDisabled = subtitlesDisabled
        selectedAudioIndex = index
        applyTrackChanges(revertAudio, revertSubtitle, revertSubtitlesDisabled)
    }

    fun applySubtitleTrack(index: Int?) {
        val currentEffectiveSubtitle = if (subtitlesDisabled) null else selectedSubtitleIndex
        if (index == currentEffectiveSubtitle) {
            closeTracksPicker()
            return
        }
        val revertAudio = selectedAudioIndex
        val revertSubtitle = selectedSubtitleIndex
        val revertSubtitlesDisabled = subtitlesDisabled
        if (index == null) {
            subtitlesDisabled = true
            selectedSubtitleIndex = null
        } else {
            subtitlesDisabled = false
            selectedSubtitleIndex = index
        }
        applyTrackChanges(revertAudio, revertSubtitle, revertSubtitlesDisabled)
    }

    fun restartFromBeginning() {
        currentPositionTicks = 0L
        hideControlsJob?.cancel()
        _uiState.value = _uiState.value.copy(
            positionMs = 0L,
            showControls = true,
        )
        scheduleHideControls()
    }

    fun isTracksPickerOpen(): Boolean = _uiState.value.tracksPickerMode != TracksPickerMode.None

    fun isTracksUiOpen(): Boolean =
        _uiState.value.showTracksMenu || _uiState.value.tracksPickerMode != TracksPickerMode.None

    fun setPendingAudio(index: Int) {
        _uiState.value = _uiState.value.copy(pendingAudioIndex = index)
    }

    fun setPendingSubtitle(index: Int?) {
        _uiState.value = _uiState.value.copy(pendingSubtitleIndex = index)
    }

    fun confirmTracksMenu() {
        val pendingAudio = _uiState.value.pendingAudioIndex
        val pendingSubtitle = _uiState.value.pendingSubtitleIndex
        val revertAudio = selectedAudioIndex
        val revertSubtitle = selectedSubtitleIndex
        val revertSubtitlesDisabled = subtitlesDisabled
        val currentEffectiveSubtitle = if (subtitlesDisabled) null else selectedSubtitleIndex
        val audioChanged = pendingAudio != selectedAudioIndex
        val subtitleChanged = pendingSubtitle != currentEffectiveSubtitle
        if (!audioChanged && !subtitleChanged) {
            _uiState.value = _uiState.value.copy(showTracksMenu = false)
            scheduleHideControls()
            return
        }
        if (audioChanged && pendingAudio != null) {
            selectedAudioIndex = pendingAudio
        }
        if (subtitleChanged) {
            if (pendingSubtitle == null) {
                subtitlesDisabled = true
                selectedSubtitleIndex = null
            } else {
                subtitlesDisabled = false
                selectedSubtitleIndex = pendingSubtitle
            }
        }
        applyTrackChanges(revertAudio, revertSubtitle, revertSubtitlesDisabled)
    }

    private fun applyTrackChanges(
        revertAudio: Int?,
        revertSubtitle: Int?,
        revertSubtitlesDisabled: Boolean,
    ) {
        val stream = _uiState.value.stream
        val isDirectPlay = stream?.playMethod == PlayMethod.DirectPlay && !isDirectStream
        if (isDirectPlay) {
            applyDirectPlayTrackChange()
            return
        }
        reloadStreamAtCurrentPosition(revertAudio, revertSubtitle, revertSubtitlesDisabled)
    }

    private fun applyDirectPlayTrackChange() {
        val current = _uiState.value
        val stream = current.stream ?: return
        val subtitleVttUrl = if (subtitlesDisabled) {
            null
        } else {
            selectedSubtitleIndex?.let { index ->
                playbackRepository.subtitleUrl(currentItemId, stream.mediaSourceId, index)
            }
        }
        _uiState.value = current.copy(
            showTracksMenu = false,
            tracksPickerMode = TracksPickerMode.None,
            showControls = true,
            selectedAudioIndex = selectedAudioIndex,
            selectedSubtitleIndex = if (subtitlesDisabled) null else selectedSubtitleIndex,
            subtitleVttUrl = subtitleVttUrl,
            subtitlesDisabled = subtitlesDisabled,
            tracksGeneration = current.tracksGeneration + 1,
        ).withTrackLabels()
        scheduleHideControls()
    }

    private fun scheduleHideControls() {
        hideControlsJob?.cancel()
        hideControlsJob = viewModelScope.launch {
            delay(5_000)
            if (isActive && !_uiState.value.isPaused && !isTracksUiOpen()) {
                _uiState.value = _uiState.value.copy(showControls = false)
                refreshSkipPillVisibility()
            }
        }
    }

    private fun resetSkipPillGates() {
        introSkipGate.reset()
        recapSkipGate.reset()
        outroSkipGate.reset()
    }

    private fun updateSkipPillGate(gate: SkipPillEntryGate, inZone: Boolean) {
        if (inZone == gate.inZone) return
        if (inZone) {
            gate.inZone = true
            gate.autoHidden = false
            gate.hideJob?.cancel()
            gate.hideJob = viewModelScope.launch {
                delay(SkipPillVisibility.VISIBLE_MS)
                if (!isActive || !gate.inZone) return@launch
                gate.autoHidden = true
                refreshSkipPillVisibility()
            }
        } else {
            gate.reset()
        }
    }

    private fun refreshSkipPillVisibility() {
        val current = _uiState.value
        val showControls = current.showControls
        _uiState.value = current.copy(
            showSkipIntro = SkipPillVisibility.shouldShow(
                inZone = introSkipGate.inZone,
                autoHiddenForCurrentEntry = introSkipGate.autoHidden,
                showControls = showControls,
            ),
            showSkipRecap = SkipPillVisibility.shouldShow(
                inZone = recapSkipGate.inZone,
                autoHiddenForCurrentEntry = recapSkipGate.autoHidden,
                showControls = showControls,
            ),
            showSkipOutro = SkipPillVisibility.shouldShow(
                inZone = outroSkipGate.inZone,
                autoHiddenForCurrentEntry = outroSkipGate.autoHidden,
                showControls = showControls,
            ),
        )
    }

    fun skipSegment(type: SkipSegmentType): Long? {
        val segments = _uiState.value.session?.segments.orEmpty()

        return when (type) {
            SkipSegmentType.Intro,
            SkipSegmentType.Recap -> {
                val segmentType = when (type) {
                    SkipSegmentType.Intro -> "Intro"
                    SkipSegmentType.Recap -> "Recap"
                    else -> error("Unreachable")
                }
                val segment = activeSegment(segments, segmentType, currentPositionTicks) ?: return null
                currentPositionTicks = segment.endTicks
                _uiState.value = _uiState.value.copy(
                    positionMs = segment.endTicks / 10_000L,
                    showSkipIntro = isInSegment(segments, "Intro", segment.endTicks),
                    showSkipRecap = isInSegment(segments, "Recap", segment.endTicks),
                    showSkipOutro = false, // will be re-evaluated on next onPositionChanged tick
                )
                segment.endTicks / 10_000L
            }

            SkipSegmentType.Outro -> {
                val durationTicks = _uiState.value.durationMs.coerceAtLeast(0L) * 10_000L
                val window = resolvedOutroWindow ?: resolveOutroWindow(
                    segments = segments,
                    durationTicks = durationTicks,
                ) ?: return null

                val marginTicks = END_OF_FILE_SKIP_MARGIN_MS * 10_000L
                if (window.endTicks >= durationTicks - marginTicks && durationTicks > 0L) {
                    return skipCreditsToEnd()
                }

                currentPositionTicks = window.endTicks
                _uiState.value = _uiState.value.copy(
                    positionMs = window.endTicks / 10_000L,
                    showSkipIntro = isInSegment(segments, "Intro", window.endTicks),
                    showSkipRecap = isInSegment(segments, "Recap", window.endTicks),
                    showSkipOutro = false,
                )
                window.endTicks / 10_000L
            }
        }
    }

    private fun reloadStreamAtCurrentPosition(
        revertAudio: Int?,
        revertSubtitle: Int?,
        revertSubtitlesDisabled: Boolean,
    ) {
        viewModelScope.launch {
            val previousState = _uiState.value
            val position = trustedReloadPositionTicks(previousState)
            _uiState.value = previousState.copy(isLoading = true, error = null)
            progressJob?.cancel()
            loadJob?.cancel()
            previousState.stream?.let { oldStream ->
                runCatching {
                    playbackRepository.reportStopped(
                        itemId = oldStream.itemId,
                        mediaSourceId = oldStream.mediaSourceId,
                        playSessionId = oldStream.playSessionId,
                        positionTicks = position,
                    )
                }
            }
            runCatching {
                val generation = ++loadGeneration
                loadPlayback(currentItemId, position, generation)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(
                    showTracksMenu = false,
                    tracksPickerMode = TracksPickerMode.None,
                    showControls = true,
                ).withTrackLabels()
                scheduleHideControls()
            }.onFailure { error ->
                selectedAudioIndex = revertAudio
                selectedSubtitleIndex = revertSubtitle
                subtitlesDisabled = revertSubtitlesDisabled
                _uiState.value = previousState.copy(
                    isLoading = false,
                    showTracksMenu = true,
                    showControls = true,
                    pendingAudioIndex = revertAudio,
                    pendingSubtitleIndex = if (revertSubtitlesDisabled) null else revertSubtitle,
                    error = null,
                )
            }
        }
    }

    /** Reported by the player screen, since libmpv availability is a build/API-level concern. */
    fun setMpvSupported(supported: Boolean) {
        mpvSupported = supported
    }

    private fun applyEnginePreference(preference: VideoEngine) {
        enginePreference = preference
        triedMpvFallback = false
        triedTranscodeFallback = false
        forceVideoTranscodeActive = false
        activeEngine = if (preference == VideoEngine.MPV && mpvSupported) {
            ActivePlaybackEngine.Mpv
        } else {
            ActivePlaybackEngine.Exo
        }
    }

    /**
     * Fatal engine failure. Decoder problems walk the fallback ladder, then leave the player.
     * A network drop or HTTP 5xx waits for Jellyfin to come back and opens a new stream at the
     * saved position. Other HTTP errors leave immediately. Nothing here puts an error code on screen.
     */
    fun onPlaybackError(failure: PlaybackFailure) {
        endOfFileWatchdogJob?.cancel()
        reconnectResumeReady = false
        Log.w(TAG, "playback failed kind=${failure.kind} http=${failure.httpStatus} url=${redactedStreamUrl()}")

        if (failure.httpStatus == 401) {
            cancelServerReconnect()
            SessionUnauthorizedHandler.notifyUnauthorized()
            return
        }

        when (failure.kind) {
            PlaybackFailureKind.Server -> {
                val status = failure.httpStatus
                if (status != null && status >= 500) {
                    recoverFromServerOutage()
                } else {
                    exitAfterUnrecoverablePlayback()
                }
            }

            PlaybackFailureKind.Network -> recoverFromServerOutage()

            // Software decoding a stream that already overwhelmed the hardware decoder only
            // swaps a black screen for stutter, so ask the server to re-encode first.
            PlaybackFailureKind.DecoderOverload -> {
                rememberUnsupportedCodec()
                if (startTranscodeFallback() || startMpvFallback()) return
                exitAfterUnrecoverablePlayback()
            }

            PlaybackFailureKind.Decoder, PlaybackFailureKind.Other -> {
                rememberUnsupportedCodec()
                if (startMpvFallback() || startTranscodeFallback()) return
                exitAfterUnrecoverablePlayback()
            }
        }
    }

    /**
     * One forced-transcode attempt covers a slow ffmpeg cold start. If the server is actually
     * down, probe it for about a minute and resume from the position captured at the outage.
     */
    private fun recoverFromServerOutage() {
        if (!canReconnectToServer()) {
            exitAfterUnrecoverablePlayback()
            return
        }
        if (startTranscodeFallback(thenReconnect = true)) return
        beginOrContinueServerReconnect()
    }

    private fun canReconnectToServer(): Boolean =
        !isLocalDownloadPlayback && !isDirectStream && currentItemId.isNotEmpty()

    private fun beginOrContinueServerReconnect() {
        if (!canReconnectToServer()) {
            exitAfterUnrecoverablePlayback()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (reconnectUntilMs == 0L || now >= reconnectUntilMs) {
            if (reconnectUntilMs != 0L && now >= reconnectUntilMs) {
                exitAfterUnrecoverablePlayback()
                return
            }
            reconnectUntilMs = now + SERVER_RECONNECT_WINDOW_MS
            reconnectPositionTicks = currentPositionTicks.coerceAtLeast(0L)
        }
        if (reconnectJob?.isActive == true) return
        val position = reconnectPositionTicks
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        reconnectJob = viewModelScope.launch {
            while (isActive && SystemClock.elapsedRealtime() < reconnectUntilMs) {
                val serverUp = libraryRepository.pingCurrentServer(SERVER_RECONNECT_PROBE_TIMEOUT_MS)
                if (!isActive) return@launch
                if (serverUp && resumeStreamAfterReconnect(position)) {
                    reconnectResumeReady = true
                    return@launch
                }
                val remaining = reconnectUntilMs - SystemClock.elapsedRealtime()
                if (remaining <= 0L) break
                delay(minOf(SERVER_RECONNECT_PROBE_INTERVAL_MS, remaining))
            }
            if (isActive) exitAfterUnrecoverablePlayback()
        }
    }

    private suspend fun resumeStreamAfterReconnect(positionTicks: Long): Boolean {
        val itemId = currentItemId
        if (itemId.isEmpty()) return false
        progressJob?.cancel()
        val previousStream = _uiState.value.stream
        if (previousStream != null && previousStream.itemId.isNotBlank()) {
            try {
                playbackRepository.reportStopped(
                    itemId = previousStream.itemId,
                    mediaSourceId = previousStream.mediaSourceId,
                    playSessionId = previousStream.playSessionId,
                    positionTicks = positionTicks,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
        awaitingEngineBind = true
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        return try {
            val generation = ++loadGeneration
            loadPlayback(itemId, positionTicks, generation)
            generation == loadGeneration && itemId == currentItemId
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "resume after reconnect failed: ${error.message}")
            if (itemId == currentItemId) {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            }
            false
        }
    }

    private fun exitAfterUnrecoverablePlayback() {
        if (playerLeaving) return
        Log.w(TAG, "playback unrecoverable, leaving player item=$currentItemId")
        cancelServerReconnect()
        requestExitAfterPlaybackEnd()
    }

    private fun cancelServerReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectUntilMs = 0L
        reconnectPositionTicks = 0L
        reconnectResumeReady = false
        transcodeFallbackFeedsReconnect = false
    }

    /**
     * Only meaningful while the original bitstream is still in play. Once the server re-encodes,
     * the signature describes the source rather than what the decoder just choked on, and storing
     * it would blocklist a codec the device may well handle in other files.
     */
    private fun rememberUnsupportedCodec() {
        if (forceVideoTranscodeActive || isLocalDownloadPlayback || isDirectStream) return
        if (_uiState.value.stream?.isTranscoded == true) return
        val signature = _uiState.value.stream?.videoSignature ?: return
        decoderBlocklist?.remember(signature)
    }

    private fun startMpvFallback(): Boolean {
        if (!canFallBackToMpv()) return false
        triedMpvFallback = true
        activeEngine = ActivePlaybackEngine.Mpv
        val state = _uiState.value
        _uiState.value = state.copy(
            activeEngine = activeEngine,
            streamReloadToken = state.streamReloadToken + 1,
            isLoading = false,
            error = null,
        )
        return true
    }

    private fun startTranscodeFallback(thenReconnect: Boolean = false): Boolean {
        if (!canFallBackToTranscode()) return false
        transcodeFallbackFeedsReconnect = thenReconnect
        triedTranscodeFallback = true
        forceVideoTranscodeActive = true
        // Re-encoded h264/aac HLS is ExoPlayer's path. Keeping MPV here only stacked a second
        // load timeout on top of ffmpeg cold-start; the MPV preference still applies to direct.
        activeEngine = ActivePlaybackEngine.Exo
        reloadWithForcedTranscode()
        return true
    }

    private fun canFallBackToMpv(): Boolean =
        mpvSupported &&
            !triedMpvFallback &&
            activeEngine == ActivePlaybackEngine.Exo &&
            enginePreference != VideoEngine.EXOPLAYER

    private fun canFallBackToTranscode(): Boolean =
        !triedTranscodeFallback &&
            !isDirectStream &&
            !isLocalDownloadPlayback &&
            currentItemId.isNotEmpty()

    /** Stream URLs carry the access token, which must never reach logcat. */
    private fun redactedStreamUrl(): String =
        _uiState.value.stream?.url?.substringBefore("api_key=") ?: "<brak>"

    private fun reloadWithForcedTranscode() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val itemId = currentItemId
            val previousState = _uiState.value
            val position = trustedReloadPositionTicks(previousState)
            progressJob?.cancel()
            // Leaves no orphaned ffmpeg job behind when the previous session was a transcode.
            previousState.stream?.let { oldStream ->
                try {
                    playbackRepository.reportStopped(
                        itemId = oldStream.itemId,
                        mediaSourceId = oldStream.mediaSourceId,
                        playSessionId = oldStream.playSessionId,
                        positionTicks = position,
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                }
            }
            _uiState.value = previousState.copy(isLoading = true, error = null)
            runCatching {
                val generation = ++loadGeneration
                loadPlayback(itemId, position, generation)
            }.onSuccess {
                transcodeFallbackFeedsReconnect = false
            }.onFailure { error ->
                if (error is CancellationException) throw error
                val reconnect = transcodeFallbackFeedsReconnect
                transcodeFallbackFeedsReconnect = false
                if (reconnect) {
                    beginOrContinueServerReconnect()
                } else {
                    exitAfterUnrecoverablePlayback()
                }
            }
        }
    }

    /**
     * Mid-session reloads (audio swap, forced transcode) must keep the current place in *this*
     * item. If the UI stream is missing or belongs to another itemId, fall back to 0 rather than
     * carrying a sticky offset from the previous film.
     */
    private fun trustedReloadPositionTicks(state: PlayerUiState): Long {
        val stream = state.stream ?: return 0L
        if (currentItemId.isEmpty()) return 0L
        if (stream.itemId != currentItemId) return 0L
        if (state.isLoading) return currentStartTicks.coerceAtLeast(0L)
        return currentPositionTicks.coerceAtLeast(0L)
    }

    fun isNextEpisodeAutoplayPending(): Boolean = _uiState.value.showNextEpisodeOverlay

    fun onPlaybackEnded() {
        endOfFileWatchdogJob?.cancel()
        endOfFileWatchdogJob = null
        val state = _uiState.value
        if (state.item?.type == JellyfinItemType.Episode) {
            bingeEpisodesCompleted++
        }
        val hasNext = state.nextEpisode != null
        // Movies / last episode / autoplay off / watch-credits EOF / trailers → leave player
        // instead of staying on a black STATE_ENDED frame. Binge break stays in-player.
        if (PlaybackOutroPolicy.shouldExitPlayerOnEnded(
                hasNextEpisode = hasNext,
                autoplayEnabled = state.autoplayNextEpisodeEnabled,
                watchCreditsMode = state.watchCreditsMode,
                autoplayDismissedForEpisode = autoplayDismissedForEpisode,
                isDirectStream = isDirectStream,
            )
        ) {
            requestExitAfterPlaybackEnd()
            return
        }
        if (shouldShowBingeBreak(state)) {
            showBingeBreak()
            return
        }
        playNextEpisodeNow(skipBingeCheck = true)
    }

    fun consumeExitAfterPlaybackEnd() {
        if (!_uiState.value.exitAfterPlaybackEnd) return
        _uiState.value = _uiState.value.copy(exitAfterPlaybackEnd = false)
    }

    private fun requestExitAfterPlaybackEnd() {
        _uiState.value = _uiState.value.copy(
            exitAfterPlaybackEnd = true,
            showNextEpisodeOverlay = false,
            nextEpisodeCountdownSeconds = null,
        )
    }

    fun playNextEpisodeNow(skipBingeCheck: Boolean = false) {
        val state = _uiState.value
        if (!skipBingeCheck && shouldShowBingeBreak(state)) {
            showBingeBreak()
            return
        }
        val next = state.nextEpisode ?: return
        val previousStream = state.stream
        val stopTicks = currentPositionTicks
        progressJob?.cancel()
        if (!isDirectStream && previousStream != null && previousStream.itemId.isNotBlank()) {
            val stopItemId = previousStream.itemId
            val mediaSourceId = previousStream.mediaSourceId
            val playSessionId = previousStream.playSessionId
            val localDownload = isLocalDownloadPlayback
            viewModelScope.launch {
                val reported = runCatching {
                    playbackRepository.reportStopped(
                        itemId = stopItemId,
                        mediaSourceId = mediaSourceId,
                        playSessionId = playSessionId,
                        positionTicks = stopTicks,
                    )
                }.isSuccess
                if (reported) {
                    playbackProgressSync?.clearProgress(stopItemId)
                    playbackProgressSync?.cacheLocalPosition(stopItemId, stopTicks)
                    tvHomeScreenBridge.requestSync()
                } else if (localDownload) {
                    playbackProgressSync?.rememberProgress(stopItemId, stopTicks)
                }
            }
        }
        selectedAudioIndex = null
        selectedSubtitleIndex = null
        subtitlesDisabled = false
        isBingeContinuationLoad = true
        load(next.id, 0)
    }

    fun confirmBingeContinue() {
        bingeEpisodesCompleted = 0
        _uiState.value = _uiState.value.copy(showBingeBreakPrompt = false)
        playNextEpisodeNow(skipBingeCheck = true)
    }

    private fun shouldShowBingeBreak(state: PlayerUiState): Boolean =
        state.autoplayNextEpisodeEnabled &&
            state.nextEpisode != null &&
            PlaybackBingePolicy.shouldShowBingeBreak(
                completedEpisodes = bingeEpisodesCompleted,
                hasNextEpisode = true,
            )

    private fun showBingeBreak() {
        _uiState.value = _uiState.value.copy(
            showBingeBreakPrompt = true,
            isPaused = true,
            showNextEpisodeOverlay = false,
            nextEpisodeCountdownSeconds = null,
        )
    }

    /**
     * Jumps just before EOF so the regular end-of-media path starts the next episode.
     * Returns the seek target in milliseconds, or null when it started the next episode directly.
     */
    fun skipCreditsToEnd(): Long? {
        val state = _uiState.value
        val durationMs = state.durationMs
        if (durationMs <= 0L) {
            playNextEpisodeNow()
            return null
        }
        val targetMs = (durationMs - END_OF_FILE_SKIP_MARGIN_MS).coerceAtLeast(state.positionMs)
        currentPositionTicks = targetMs * 10_000L
        _uiState.value = state.copy(positionMs = targetMs, showSkipOutro = false)
        endOfFileWatchdogJob?.cancel()
        endOfFileWatchdogJob = viewModelScope.launch {
            delay(END_OF_FILE_WATCHDOG_MS)
            onPlaybackEnded()
        }
        return targetMs
    }

    fun cancelNextEpisodeAutoplay() {
        autoplayDismissedForEpisode = true
        _uiState.value = _uiState.value.copy(
            showNextEpisodeOverlay = false,
            nextEpisodeCountdownSeconds = null,
        )
    }

    fun seekBy(deltaMs: Long): Long {
        val duration = _uiState.value.durationMs.coerceAtLeast(0L)
        val newPosition = (_uiState.value.positionMs + deltaMs).coerceIn(0L, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
        currentPositionTicks = newPosition * 10_000L
        lockPositionUpdates()
        val hintSeconds = (deltaMs / 1_000L).toInt().coerceIn(-999, 999).takeIf { it != 0 }
        _uiState.value = _uiState.value.copy(
            positionMs = newPosition,
            showControls = true,
            seekHintSeconds = hintSeconds,
        )
        scheduleHideControls()
        scheduleClearSeekHint()
        return newPosition
    }

    /** Absolute seek used by Jellyfin remote Playstate Seek (cast). */
    fun seekToTicks(ticks: Long) {
        val durationMs = _uiState.value.durationMs.coerceAtLeast(0L)
        val targetMs = (ticks / 10_000L).coerceAtLeast(0L)
        val newPosition = if (durationMs > 0L) targetMs.coerceAtMost(durationMs) else targetMs
        currentPositionTicks = newPosition * 10_000L
        lockPositionUpdates()
        _uiState.value = _uiState.value.copy(
            positionMs = newPosition,
            showControls = true,
        )
        scheduleHideControls()
    }

    fun lockResumeSeek(durationMs: Long = 2_500L) {
        if (currentStartTicks > 0L && !resumeSeekConfirmed) {
            lockPositionUpdates(durationMs)
        }
    }

    fun pendingResumeTargetMs(): Long =
        if (!resumeSeekConfirmed && currentStartTicks > 0L) currentStartTicks / 10_000L else 0L

    /** Intended start for engine.bind — never the live scrubber, which can be polluted by stale EOF polls. */
    fun intendedStartPositionMs(): Long = currentStartTicks.coerceAtLeast(0L) / 10_000L

    fun onEngineMediaBound() {
        awaitingEngineBind = false
        lockPositionUpdates(500L)
    }

    private fun lockPositionUpdates(durationMs: Long = 300L) {
        seekLockUntilMs = System.currentTimeMillis() + durationMs
    }

    private fun scheduleClearSeekHint() {
        seekHintJob?.cancel()
        seekHintJob = viewModelScope.launch {
            delay(800)
            if (isActive) {
                _uiState.value = _uiState.value.copy(seekHintSeconds = null)
            }
        }
    }

    fun seekToFraction(fraction: Float) {
        commitScrub(fraction)
    }

    fun beginScrub() {
        val state = _uiState.value
        val duration = state.durationMs
        if (duration <= 0L) return
        scrubStartPositionMs = state.positionMs
        val fraction = (scrubStartPositionMs.toFloat() / duration).coerceIn(0f, 1f)
        hideControlsJob?.cancel()
        updateScrubPreview(fraction)
    }

    fun scrubPreview(fraction: Float) {
        val duration = _uiState.value.durationMs
        if (duration <= 0L) return
        updateScrubPreview(fraction.coerceIn(0f, 1f))
    }

    fun scrubStepByDirection(direction: Int) {
        if (direction == 0) return
        val state = _uiState.value
        val duration = state.durationMs
        if (duration <= 0L) return
        if (!state.isScrubbing) {
            beginScrub()
        }
        val currentMs = _uiState.value.scrubPreviewPositionMs
        val stepMs = maxOf(10_000L, (duration * 0.02f).toLong())
        val newMs = (currentMs + direction * stepMs).coerceIn(0L, duration)
        scrubPreview(newMs.toFloat() / duration.toFloat())
    }

    fun commitScrub(fraction: Float? = null): Long {
        val state = _uiState.value
        val duration = state.durationMs
        if (duration <= 0L) {
            clearScrubPreview()
            return state.positionMs
        }
        val resolvedFraction = fraction
            ?: state.scrubPreviewFraction
            ?: (state.positionMs.toFloat() / duration)
        val newPosition = (duration * resolvedFraction.coerceIn(0f, 1f)).toLong()
        currentPositionTicks = newPosition * 10_000L
        lockPositionUpdates()
        _uiState.value = state.copy(
            positionMs = newPosition,
            showControls = true,
            isScrubbing = false,
            scrubPreviewFraction = null,
            scrubPreviewPositionMs = 0L,
            scrubPreviewFrame = null,
        )
        scheduleHideControls()
        return newPosition
    }

    fun cancelScrub() {
        clearScrubPreview()
        scheduleHideControls()
    }

    private fun updateScrubPreview(fraction: Float) {
        val state = _uiState.value
        val duration = state.durationMs
        if (duration <= 0L) return
        val previewMs = (duration * fraction).toLong()
        _uiState.value = state.copy(
            isScrubbing = true,
            showControls = true,
            scrubPreviewFraction = fraction,
            scrubPreviewPositionMs = previewMs,
            scrubPreviewFrame = resolveScrubPreviewFrame(previewMs),
        )
    }

    private fun clearScrubPreview() {
        _uiState.value = _uiState.value.copy(
            isScrubbing = false,
            scrubPreviewFraction = null,
            scrubPreviewPositionMs = 0L,
            scrubPreviewFrame = null,
        )
    }

    private fun resolveScrubPreviewFrame(positionMs: Long): TrickplayFrame? {
        val state = _uiState.value
        val manifest = state.trickplayManifest ?: return null
        val itemId = state.trickplayItemId.takeIf { it.isNotBlank() } ?: return null
        val mediaSourceId = state.trickplayMediaSourceId.takeIf { it.isNotBlank() } ?: return null
        return TrickplayResolver.resolveFrame(
            manifest = manifest,
            positionMs = positionMs,
            tileUrlBuilder = { tileIndex ->
                playbackRepository.trickplayTileUrl(
                    itemId = itemId,
                    mediaSourceId = mediaSourceId,
                    width = manifest.resolutionWidth,
                    tileIndex = tileIndex,
                )
            },
        )
    }

    private fun activeSegment(
        segments: List<MediaSegment>,
        type: String,
        positionTicks: Long,
    ): MediaSegment? {
        return segments.firstOrNull {
            it.type.equals(type, ignoreCase = true) &&
                positionTicks in it.startTicks until it.endTicks
        }
    }

    private fun isInSegment(segments: List<MediaSegment>, type: String, positionTicks: Long): Boolean {
        return activeSegment(segments, type, positionTicks) != null
    }

    private fun PlayerUiState.withTrackLabels(): PlayerUiState = copy(
        currentAudioLabel = resolveAudioLabel(this),
        currentSubtitleLabel = resolveSubtitleLabel(this),
    )

    private fun resolveAudioLabel(state: PlayerUiState): String =
        state.audioTracks.firstOrNull { it.index == state.selectedAudioIndex }?.label
            ?: state.audioTracks.firstOrNull()?.label
            ?: ""

    private fun resolveSubtitleLabel(state: PlayerUiState): String =
        if (state.subtitlesDisabled) {
            Strings.get(Strings.StringKey.SUBTITLES_OFF)
        } else {
            state.subtitleTracks.firstOrNull { it.index == state.selectedSubtitleIndex }?.label
                ?: Strings.get(Strings.StringKey.SUBTITLES_OFF)
        }

    private fun nextEpisodeThumbnailUrl(item: MediaItem): String? =
        libraryRepository.posterUrl(item, width = 480)
            ?: libraryRepository.backdropUrl(item, 480)

    private fun formatNextEpisodeLine(item: MediaItem): String {
        val season = item.parentIndexNumber
        val episode = item.indexNumber
        return buildString {
            if (season != null && episode != null) {
                append(Strings.get(Strings.StringKey.SEASON_EPISODE).format(season, episode))
                append(" · ")
            }
            append(item.name)
        }
    }

    private fun formatTitleLines(item: MediaItem): Pair<String, String> {
        val title = when {
            item.type == JellyfinItemType.Episode && !item.seriesName.isNullOrBlank() -> item.seriesName!!
            else -> item.name
        }
        val subtitle = when {
            item.type == JellyfinItemType.Episode -> {
                val season = item.parentIndexNumber
                val episode = item.indexNumber
                buildString {
                    if (season != null && episode != null) {
                        append(Strings.get(Strings.StringKey.SEASON_EPISODE).format(season, episode))
                        append(" · ")
                    }
                    if (item.type == JellyfinItemType.Episode && !item.seriesName.isNullOrBlank()) {
                        append(item.name)
                    }
                }.trim().trimEnd('·').trim()
            }
            item.productionYear != null -> item.productionYear.toString()
            else -> ""
        }
        return title to subtitle
    }

    suspend fun flushPlaybackProgress() {
        if (progressFlushed || isDirectStream) return
        progressJob?.cancel()
        val stream = _uiState.value.stream ?: return
        if (stream.itemId.isBlank()) return
        val reported = runCatching {
            playbackRepository.reportStopped(
                itemId = stream.itemId,
                mediaSourceId = stream.mediaSourceId,
                playSessionId = stream.playSessionId,
                positionTicks = currentPositionTicks,
            )
        }.isSuccess
        if (reported) {
            playbackProgressSync?.clearProgress(stream.itemId)
            playbackProgressSync?.cacheLocalPosition(stream.itemId, currentPositionTicks)
            progressFlushed = true
            libraryRepository.invalidateHomeSharedSnapshot()
            // Let Jellyfin commit UserData before the next /Items/Resume fetch.
            delay(400)
            tvHomeScreenBridge.requestSync()
        } else if (isLocalDownloadPlayback) {
            playbackProgressSync?.rememberProgress(stream.itemId, currentPositionTicks)
            progressFlushed = true
            libraryRepository.invalidateHomeSharedSnapshot()
        }
    }

    private fun startProgressReporting(itemId: String, stream: PlaybackStream) {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                delay(10_000)
                // Binge / reload may have moved on; never stamp this session's ticks onto another item.
                if (itemId != currentItemId) continue
                val positionTicks = currentPositionTicks
                val reported = runCatching {
                    playbackRepository.reportProgress(
                        itemId = itemId,
                        mediaSourceId = stream.mediaSourceId,
                        playSessionId = stream.playSessionId,
                        positionTicks = positionTicks,
                        isPaused = _uiState.value.isPaused,
                        playMethod = stream.playMethod,
                    )
                }.isSuccess
                if (itemId != currentItemId) continue
                if (reported) {
                    playbackProgressSync?.clearProgress(itemId)
                    if (isLocalDownloadPlayback) {
                        playbackProgressSync?.cacheLocalPosition(itemId, positionTicks)
                    }
                } else if (isLocalDownloadPlayback) {
                    playbackProgressSync?.rememberProgress(itemId, positionTicks)
                }
            }
        }
    }

    override fun onCleared() {
        if (remotePlayerBridge?.controller != null) {
            remotePlayerBridge.controller = null
        }
        super.onCleared()
        cancelServerReconnect()
        loadJob?.cancel()
        progressJob?.cancel()
        hideControlsJob?.cancel()
        seekHintJob?.cancel()
        endOfFileWatchdogJob?.cancel()
        resetSkipPillGates()
        if (isDirectStream || progressFlushed) return
        val stream = _uiState.value.stream ?: return
        if (stream.itemId.isBlank()) return
        viewModelScope.launch {
            val reported = runCatching {
                playbackRepository.reportStopped(
                    itemId = stream.itemId,
                    mediaSourceId = stream.mediaSourceId,
                    playSessionId = stream.playSessionId,
                    positionTicks = currentPositionTicks,
                )
            }.isSuccess
            if (reported) {
                playbackProgressSync?.clearProgress(stream.itemId)
                playbackProgressSync?.cacheLocalPosition(stream.itemId, currentPositionTicks)
                tvHomeScreenBridge.requestSync()
            } else if (isLocalDownloadPlayback) {
                playbackProgressSync?.rememberProgress(stream.itemId, currentPositionTicks)
            }
        }
    }
}

private class SkipPillEntryGate {
    var inZone: Boolean = false
    var autoHidden: Boolean = false
    var hideJob: Job? = null

    fun reset() {
        hideJob?.cancel()
        hideJob = null
        inZone = false
        autoHidden = false
    }
}
