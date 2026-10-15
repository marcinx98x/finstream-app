package com.finstream.tv.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.zIndex
import android.net.Uri
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.android.core.homescreen.TvHomeScreenBridge
import com.finstream.android.core.playback.RemotePlayerBridge
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.android.core.viewmodel.DetailViewModel
import com.finstream.android.core.viewmodel.SeriesDetailPanel
import com.finstream.android.core.viewmodel.SplashDestination
import com.finstream.shared.model.PlaystateCommand
import com.finstream.shared.model.RemotePlaybackCommand
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.session.JellyfinWebSocketSession
import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.StoredPlaybackSettings
import com.finstream.tv.home.TvDeepLinks
import com.finstream.tv.screensaver.TvIdleTracker
import com.finstream.tv.screensaver.TvScreensaver
import com.finstream.ui.screens.DetailScreen
import com.finstream.ui.screens.EditProfileScreen
import com.finstream.ui.screens.LoginScreen
import com.finstream.ui.screens.PlayerScreen
import com.finstream.ui.screens.ServerScreen
import com.finstream.ui.screens.TrailerScreen
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun TvNavHost(
    deepLinkUri: Uri? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    TvUiScaleProvider {
        val appSettingsStorage: AppSettingsStorage = koinInject()
        var playbackSettings by remember { mutableStateOf<StoredPlaybackSettings?>(null) }
        LaunchedEffect(appSettingsStorage) {
            playbackSettings = appSettingsStorage.getPlaybackSettings()
        }
        val currentPlaybackSettings = playbackSettings ?: return@TvUiScaleProvider

        TrailerPreviewProvider {
            val backStack = remember { mutableStateListOf<TvScreen>(TvScreen.Splash) }
            var mainTab by remember { mutableStateOf(MainNavTab.Home) }
            var showSearch by remember { mutableStateOf(false) }
            var searchReturnFocusItemId by remember { mutableStateOf<String?>(null) }
            var browseReturnFocusItemId by remember { mutableStateOf<String?>(null) }
            var browseReturnFocusRowKey by remember { mutableStateOf<String?>(null) }
            var catalogReturnFocusItemId by remember { mutableStateOf<String?>(null) }
            var contentReloadKey by remember { mutableIntStateOf(0) }
            var profileReloadKey by remember { mutableIntStateOf(0) }
            var detailPlaybackRefreshKey by remember { mutableIntStateOf(0) }
            var pendingDeepLink by remember { mutableStateOf<TvDeepLinks.Target?>(null) }
            var preferTopNavAfterRemoteStop by remember { mutableStateOf(false) }

            fun clearSearchOverlay() {
                showSearch = false
                searchReturnFocusItemId = null
            }
            val coroutineScope = rememberCoroutineScope()
            val authRepository: AuthRepository = koinInject()
            val libraryRepository: LibraryRepository = koinInject()
            val tvHomeScreenBridge: TvHomeScreenBridge = koinInject()
            val webSocketSession: JellyfinWebSocketSession = koinInject()
            val remotePlayerBridge: RemotePlayerBridge = koinInject()
            val session by authRepository.session.collectAsState()

            LaunchedEffect(webSocketSession) {
                webSocketSession.start(this)
            }

            LaunchedEffect(deepLinkUri) {
                val target = TvDeepLinks.parse(deepLinkUri) ?: return@LaunchedEffect
                pendingDeepLink = target
                onDeepLinkConsumed()
            }

            fun applyPendingDeepLinkIfReady(): Boolean {
                val target = pendingDeepLink ?: return false
                if (session == null) return false
                pendingDeepLink = null
                clearSearchOverlay()
                browseReturnFocusItemId = target.itemId
                when (target.kind) {
                    TvDeepLinks.Target.Kind.Play -> {
                        backStack.clear()
                        backStack.add(TvScreen.Main)
                        backStack.add(TvScreen.Player(target.itemId, target.startTicks))
                    }
                    TvDeepLinks.Target.Kind.Detail -> {
                        backStack.clear()
                        backStack.add(TvScreen.Main)
                        backStack.add(TvScreen.Detail(target.itemId))
                    }
                }
                return true
            }

            LaunchedEffect(authRepository) {
                authRepository.sessionExpired.collect {
                    tvHomeScreenBridge.requestClear()
                    clearSearchOverlay()
                    backStack.clear()
                    backStack.add(TvScreen.Profiles())
                }
            }

            LaunchedEffect(pendingDeepLink, session?.user?.id) {
                applyPendingDeepLinkIfReady()
            }

            fun navigate(screen: TvScreen) {
                backStack.add(screen)
            }

            fun pop(): Boolean {
                if (backStack.size > 1) {
                    val removed = backStack.last()
                    backStack.removeAt(backStack.lastIndex)
                    if (removed is TvScreen.Player) {
                        libraryRepository.requestPlaybackProgressRefresh(removed.itemId)
                        if (backStack.lastOrNull() is TvScreen.Detail) {
                            detailPlaybackRefreshKey++
                        }
                    }
                    return true
                }
                return false
            }

            LaunchedEffect(webSocketSession, remotePlayerBridge, authRepository) {
                webSocketSession.commands.collect { command ->
                    when (command) {
                        is RemotePlaybackCommand.Play -> {
                            coroutineScope.launch {
                                val targetUserId = command.controllingUserId
                                if (!targetUserId.isNullOrBlank()) {
                                    val profile = authRepository.findSavedProfile(targetUserId)
                                    if (profile == null) {
                                        println(
                                            "[FinStream] Cast ignored — profile $targetUserId " +
                                                "not saved on this TV",
                                        )
                                        return@launch
                                    }
                                    val currentUserId = authRepository.session.value?.user?.id
                                    if (currentUserId == null ||
                                        !currentUserId.equals(targetUserId, ignoreCase = true)
                                    ) {
                                        authRepository.switchProfile(profile)
                                        authRepository.validateSwitchedProfileInBackground(
                                            coroutineScope,
                                        )
                                    }
                                }
                                clearSearchOverlay()
                                browseReturnFocusItemId = command.itemId
                                val playerScreen = TvScreen.Player(
                                    command.itemId,
                                    command.startPositionTicks,
                                )
                                // Leave Who's Watching / overlays and land on Main + Player.
                                backStack.clear()
                                backStack.add(TvScreen.Main)
                                backStack.add(playerScreen)
                                contentReloadKey++
                                profileReloadKey++
                            }
                        }
                        is RemotePlaybackCommand.Playstate -> {
                            when (command.command) {
                                PlaystateCommand.Stop -> {
                                    if (backStack.lastOrNull() is TvScreen.Player) {
                                        preferTopNavAfterRemoteStop = browseReturnFocusItemId == null
                                        pop()
                                    }
                                }
                                PlaystateCommand.Pause ->
                                    remotePlayerBridge.controller?.pausePlayback()
                                PlaystateCommand.Unpause ->
                                    remotePlayerBridge.controller?.resumePlayback()
                                PlaystateCommand.Seek ->
                                    command.seekPositionTicks?.let {
                                        remotePlayerBridge.controller?.seekToTicks(it)
                                    }
                                PlaystateCommand.NextTrack,
                                PlaystateCommand.PreviousTrack,
                                PlaystateCommand.Unknown -> Unit
                            }
                        }
                    }
                }
            }

            val current = backStack.last()
            val blockingIntroBack =
                current is TvScreen.Intro || current is TvScreen.IntroStinger

            BackHandler(enabled = blockingIntroBack) {
                // Intro / stinger: consume Back (no skip, no exit).
            }

            BackHandler(enabled = !blockingIntroBack && backStack.size > 1) {
                pop()
            }

            val idleTracker: TvIdleTracker = koinInject()
            val screensaverVisible by idleTracker.screensaverVisible.collectAsState()
            val lastInputAt by idleTracker.lastInputAt.collectAsState()
            val previewController = LocalTrailerPreviewController.current
            val inlineTrailerPlaying = previewController?.heroTrailerIsPlaying?.value == true ||
                previewController?.tileTrailerIsPlaying?.value == true
            val screensaverTimeoutMinutes = currentPlaybackSettings.screensaverTimeoutMinutes
            val screensaverAllowed = screensaverTimeoutMinutes > 0 &&
                session != null &&
                (current is TvScreen.Main || current is TvScreen.Detail || current is TvScreen.CatalogGrid)

            LaunchedEffect(inlineTrailerPlaying) {
                // Trailer time counts as activity, so the countdown starts once it ends.
                if (!inlineTrailerPlaying) idleTracker.onUserInput()
            }
            LaunchedEffect(screensaverAllowed, inlineTrailerPlaying, lastInputAt, screensaverTimeoutMinutes) {
                if (!screensaverAllowed || inlineTrailerPlaying) {
                    idleTracker.hide()
                    return@LaunchedEffect
                }
                val timeoutMs = screensaverTimeoutMinutes * 60_000L
                val remainingMs = lastInputAt + timeoutMs - SystemClock.elapsedRealtime()
                if (remainingMs > 0) delay(remainingMs)
                idleTracker.show()
            }

            Box(Modifier.fillMaxSize()) {
                when (current) {
                    TvScreen.Splash -> TvSplashGate(
                        preferRestoreSession = pendingDeepLink != null || deepLinkUri != null,
                        onReady = { destination ->
                            clearSearchOverlay()
                            backStack.clear()
                            when (destination) {
                                SplashDestination.Server -> backStack.add(TvScreen.Server)
                                SplashDestination.Home -> {
                                    backStack.add(TvScreen.Main)
                                    applyPendingDeepLinkIfReady()
                                }
                                // Zawsze intro przy starcie przez Splash→Profiles (flaga procesu
                                // blokowala ponowne intro po "kill" z recentow, gdy proces zyl).
                                SplashDestination.Profiles -> {
                                    backStack.add(
                                        if (currentPlaybackSettings.startupIntroEnabled) {
                                            TvScreen.Intro
                                        } else {
                                            TvScreen.Profiles()
                                        },
                                    )
                                }
                            }
                        },
                    )
                    TvScreen.Intro -> TvIntroVideoScreen(
                        onFinished = {
                            clearSearchOverlay()
                            backStack.clear()
                            backStack.add(TvScreen.IntroStinger)
                        },
                    )
                    TvScreen.IntroStinger -> TvIntroStingerScreen(
                        onFinished = {
                            clearSearchOverlay()
                            backStack.clear()
                            backStack.add(TvScreen.Profiles())
                        },
                    )
                    TvScreen.Server -> ServerScreen(
                        onConnected = { url, insecure -> navigate(TvScreen.Login(url, insecure)) },
                        useTvLayout = true,
                    )
                    is TvScreen.Login -> LoginScreen(
                        serverUrl = current.serverUrl,
                        allowInsecure = current.allowInsecure,
                        onLoggedIn = {
                            clearSearchOverlay()
                            backStack.clear()
                            backStack.add(TvScreen.Main)
                        },
                        useTvLayout = true,
                    )
                    is TvScreen.Profiles -> FinStreamTvProfilesScreen(
                        allowBack = current.switching,
                        profileReloadKey = profileReloadKey,
                        onBack = { pop() },
                        onProfileSelected = {
                            if (current.switching) {
                                pop()
                                coroutineScope.launch {
                                    delay(1)
                                    contentReloadKey++
                                }
                                tvHomeScreenBridge.requestSync()
                            } else {
                                clearSearchOverlay()
                                backStack.clear()
                                backStack.add(TvScreen.Main)
                                contentReloadKey++
                                if (!applyPendingDeepLinkIfReady()) {
                                    tvHomeScreenBridge.requestSync()
                                }
                            }
                        },
                        onAddProfile = { userId -> navigate(TvScreen.AddProfile(preselectedUserId = userId)) },
                        onEditProfile = { navigate(TvScreen.EditProfile(it)) },
                        onProfileRemoved = { wasActive ->
                            webSocketSession.requestSync(coroutineScope)
                            if (wasActive) {
                                contentReloadKey++
                            }
                        },
                    )
                    is TvScreen.AddProfile -> TvAddProfileScreen(
                        preselectedUserId = current.preselectedUserId,
                        onBack = { pop() },
                        onProfileAdded = {
                            webSocketSession.requestSync(coroutineScope)
                            profileReloadKey++
                            pop()
                        },
                    )
                    is TvScreen.EditProfile -> EditProfileScreen(
                        userId = current.userId,
                        onBack = { pop() },
                        onSaved = { affectsActiveProfile ->
                            if (affectsActiveProfile) {
                                contentReloadKey++
                            }
                            pop()
                        },
                        onDeleted = { wasActive ->
                            webSocketSession.requestSync(coroutineScope)
                            if (wasActive) {
                                contentReloadKey++
                            }
                            pop()
                        },
                        useTvLayout = true,
                    )
                    TvScreen.Main -> TvMainShell(
                        selectedTab = mainTab,
                        onTabSelected = { mainTab = it },
                        showSearch = showSearch,
                        onShowSearchChange = { show ->
                            showSearch = show
                            if (!show) searchReturnFocusItemId = null
                        },
                        searchReturnFocusItemId = searchReturnFocusItemId,
                        onSearchReturnFocusConsumed = { searchReturnFocusItemId = null },
                        browseReturnFocusItemId = browseReturnFocusItemId,
                        browseReturnFocusRowKey = browseReturnFocusRowKey,
                        onBrowseReturnFocusConsumed = {
                            browseReturnFocusItemId = null
                            browseReturnFocusRowKey = null
                        },
                        onRememberBrowseOrigin = { rowKey, tileId ->
                            browseReturnFocusRowKey = rowKey
                            browseReturnFocusItemId = tileId
                        },
                        preferTopNavFocus = preferTopNavAfterRemoteStop,
                        onPreferTopNavFocusConsumed = { preferTopNavAfterRemoteStop = false },
                        onItemClick = { target ->
                            if (browseReturnFocusItemId == null) {
                                browseReturnFocusItemId = target.itemId
                            }
                            navigate(
                                TvScreen.Detail(
                                    target.itemId,
                                    preferredSeasonNumber = target.preferredSeasonNumber,
                                    focusEpisodeId = target.focusEpisodeId,
                                ),
                            )
                        },
                        onSearchItemClick = { target ->
                            searchReturnFocusItemId = target.itemId
                            navigate(
                                TvScreen.Detail(
                                    target.itemId,
                                    preferredSeasonNumber = target.preferredSeasonNumber,
                                    focusEpisodeId = target.focusEpisodeId,
                                ),
                            )
                        },
                        onPlayClick = { id, ticks ->
                            if (browseReturnFocusItemId == null) {
                                browseReturnFocusItemId = id
                            }
                            navigate(TvScreen.Player(id, ticks))
                        },
                        onSwitchProfile = { navigate(TvScreen.Profiles(switching = true)) },
                        onViewAllCatalog = { type -> navigate(TvScreen.CatalogGrid(type)) },
                        onServerChanged = {
                            clearSearchOverlay()
                            backStack.clear()
                            backStack.add(TvScreen.Server)
                        },
                        onQuickProfileSwitch = { contentReloadKey++ },
                        onPlaybackSettingsSaved = { saved -> playbackSettings = saved },
                        contentReloadKey = contentReloadKey,
                    )
                    is TvScreen.Detail -> {
                        val detailViewModel: DetailViewModel = koinViewModel()
                        DetailScreen(
                            itemId = current.itemId,
                            preferredSeasonNumber = current.preferredSeasonNumber,
                            focusEpisodeId = current.focusEpisodeId,
                            restoreEpisodesPanel = current.restoreEpisodesPanel,
                            playbackRefreshKey = detailPlaybackRefreshKey,
                            onBack = { pop() },
                            onPlay = { id, ticks ->
                                val detailIndex = backStack.indexOfLast { it is TvScreen.Detail }
                                if (detailIndex >= 0) {
                                    val detail = backStack[detailIndex] as TvScreen.Detail
                                    val episodesOpen = detailViewModel.uiState.value.seriesPanel ==
                                        SeriesDetailPanel.EpisodesMore
                                    backStack[detailIndex] = detail.copy(
                                        focusEpisodeId = id,
                                        restoreEpisodesPanel = episodesOpen,
                                    )
                                }
                                navigate(TvScreen.Player(id, ticks))
                            },
                            onDetailNavigate = { id, season ->
                                navigate(TvScreen.Detail(id, preferredSeasonNumber = season))
                            },
                            onWatchTrailer = { source, title ->
                                navigate(TvScreen.Trailer(source.trailerItemId, title))
                            },
                            useTvLayout = true,
                            usePillActionButtons = false,
                            viewModel = detailViewModel,
                        )
                    }
                    is TvScreen.Trailer -> TrailerScreen(
                        trailerItemId = current.trailerItemId,
                        title = current.title,
                        onBack = { pop() },
                    )
                    is TvScreen.Player -> PlayerScreen(
                        itemId = current.itemId,
                        startTicks = current.startTicks,
                        onBack = { pop() },
                        useTvLayout = true,
                        useTouchInteraction = false,
                    )
                    is TvScreen.CatalogGrid -> Box(Modifier.fillMaxSize()) {
                        BrowseBackgroundHost(visible = true)
                        TvCatalogGridScreen(
                            catalogType = current.type,
                            onBack = { pop() },
                            onItemClick = { target ->
                                catalogReturnFocusItemId = target.itemId
                                navigate(
                                    TvScreen.Detail(
                                        target.itemId,
                                        preferredSeasonNumber = target.preferredSeasonNumber,
                                        focusEpisodeId = target.focusEpisodeId,
                                    ),
                                )
                            },
                            restoreFocusItemId = catalogReturnFocusItemId,
                            onRestoreFocusConsumed = { catalogReturnFocusItemId = null },
                        )
                    }
                }
                AnimatedVisibility(
                    visible = screensaverVisible && screensaverAllowed,
                    enter = fadeIn(tween(1200)),
                    exit = fadeOut(tween(400)),
                    modifier = Modifier.zIndex(10f),
                ) {
                    TvScreensaver(loadSlides = idleTracker::slides)
                }
            }
        }
    }
}

@Composable
fun TvMainShell(
    selectedTab: MainNavTab,
    onTabSelected: (MainNavTab) -> Unit,
    showSearch: Boolean,
    onShowSearchChange: (Boolean) -> Unit,
    searchReturnFocusItemId: String?,
    onSearchReturnFocusConsumed: () -> Unit,
    browseReturnFocusItemId: String? = null,
    browseReturnFocusRowKey: String? = null,
    onBrowseReturnFocusConsumed: () -> Unit = {},
    onRememberBrowseOrigin: (rowKey: String, tileId: String) -> Unit = { _, _ -> },
    preferTopNavFocus: Boolean = false,
    onPreferTopNavFocusConsumed: () -> Unit = {},
    onItemClick: (DetailNavigationTarget) -> Unit,
    onSearchItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onSwitchProfile: () -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit,
    onServerChanged: () -> Unit,
    contentReloadKey: Int,
    onQuickProfileSwitch: () -> Unit = {},
    onPlaybackSettingsSaved: (StoredPlaybackSettings) -> Unit = {},
    authRepository: AuthRepository = koinInject(),
) {
    val focusTargets = remember { TvFocusTargets() }
    val settingsMenuFocusRequester = remember { FocusRequester() }
    val helpMenuFocusRequester = remember { FocusRequester() }
    val exitMenuFocusRequester = remember { FocusRequester() }
    val settingsScreenFocusRequester = remember { FocusRequester() }
    val session by authRepository.session.collectAsState()
    val canAccessSettings = authRepository.canAccessAppSettings()
    var showProfileMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var homeScrollResetKey by remember { mutableIntStateOf(0) }
    var profileMenuOpenedAt by remember { mutableLongStateOf(0L) }
    var topNavOwnsFocus by remember { mutableStateOf(false) }
    // Up from browse → wait for frames, then enable canFocus + focus tab in the same moment.
    var browseReleaseToNavEpoch by remember { mutableIntStateOf(0) }
    // Content regained focus (e.g. fast Down) while reclaim was waiting — skip nav steal.
    var browseReleaseCancelEpoch by remember { mutableIntStateOf(0) }
    // Back from Series/Movies/My List → Home: claim top nav after canFocus recomposes.
    var backToHomeNavEpoch by remember { mutableIntStateOf(0) }
    // When closing Search, reclaim a specific top-nav target (Search / Profile / tab).
    var pendingTopNavFocus by remember { mutableStateOf<PendingTopNavFocus?>(null) }
    var pendingProfileMenuFocus by remember { mutableStateOf<PendingProfileMenuFocus?>(null) }
    var settingsWasVisible by remember { mutableStateOf(false) }
    var exitWasVisible by remember { mutableStateOf(false) }
    var helpWasVisible by remember { mutableStateOf(false) }

    val dismissProfileMenu = {
        val graceMs = 400L
        if (showProfileMenu && System.currentTimeMillis() - profileMenuOpenedAt > graceMs) {
            showProfileMenu = false
        }
    }

    val forceDismissProfileMenu = {
        showProfileMenu = false
    }

    val browseSection = when (selectedTab) {
        MainNavTab.Home -> BrowseSection.Home
        MainNavTab.Series -> BrowseSection.Series
        MainNavTab.Movies -> BrowseSection.Movies
        MainNavTab.MyList -> BrowseSection.MyList
    }

    // Back: content row → top of the list → top nav (current tab) → Home / exit dialog.
    BackHandler(
        enabled = !showSettings && !showProfileMenu && !showSearch && !showExitConfirm && !showHelp,
    ) {
        if (!topNavOwnsFocus && focusTargets.browseBack?.invoke() == true) return@BackHandler
        when (selectedTab) {
            MainNavTab.Home -> showExitConfirm = true
            else -> {
                // Must claim top-nav before requestFocus — tabs use canFocus = topNavOwnsFocus.
                homeScrollResetKey++
                onTabSelected(MainNavTab.Home)
                backToHomeNavEpoch++
            }
        }
    }

    BackHandler(enabled = showExitConfirm) {
        showExitConfirm = false
    }

    BackHandler(enabled = showSettings) {
        showSettings = false
    }

    BackHandler(enabled = showHelp) {
        showHelp = false
        showProfileMenu = true
        profileMenuOpenedAt = System.currentTimeMillis()
        pendingProfileMenuFocus = PendingProfileMenuFocus.Help
    }

    BackHandler(enabled = showProfileMenu && !showSettings && !showHelp) {
        showProfileMenu = false
        runCatching { focusTargets.navProfile.requestFocus() }
    }

    BackHandler(enabled = showSearch) {
        // Close Search and reclaim the selected tab (Home/Series/…), not Search/Profile.
        topNavOwnsFocus = true
        forceDismissProfileMenu()
        pendingTopNavFocus = PendingTopNavFocus.SelectedTab
        runCatching { focusTargets.navFor(selectedTab).requestFocus() }
        onShowSearchChange(false)
    }

    LaunchedEffect(preferTopNavFocus) {
        if (!preferTopNavFocus) return@LaunchedEffect
        onPreferTopNavFocusConsumed()
        topNavOwnsFocus = true
        withFrameNanos { }
        delay(32)
        runCatching { focusTargets.navFor(selectedTab).requestFocus() }
    }

    // Up from browse: keep nav canFocus=false until the frame we focus the selected tab.
    // Enabling tabs/Profile early lets settle dump focus onto Profile or a wrong tab.
    LaunchedEffect(browseReleaseToNavEpoch) {
        if (browseReleaseToNavEpoch == 0) return@LaunchedEffect
        val epoch = browseReleaseToNavEpoch
        withFrameNanos { }
        withFrameNanos { }
        // Fast Down / newer release / content reclaim — do not steal focus to nav.
        if (browseReleaseToNavEpoch != epoch) return@LaunchedEffect
        if (browseReleaseCancelEpoch >= epoch) return@LaunchedEffect
        topNavOwnsFocus = true
        // Tabs read canFocus from composition — let the bar recompose before requesting.
        withFrameNanos { }
        if (!topNavOwnsFocus || browseReleaseCancelEpoch >= epoch) return@LaunchedEffect
        runCatching { focusTargets.navFor(selectedTab).requestFocus() }
    }

    LaunchedEffect(backToHomeNavEpoch) {
        if (backToHomeNavEpoch == 0) return@LaunchedEffect
        topNavOwnsFocus = true
        withFrameNanos { }
        withFrameNanos { }
        delay(32)
        if (topNavOwnsFocus) {
            runCatching { focusTargets.navHome.requestFocus() }
        }
    }

    LaunchedEffect(showSearch) {
        if (showSearch) {
            if (topNavOwnsFocus) {
                // Opened via L/R onto Search icon — keep focus in top nav.
                withFrameNanos { }
                if (topNavOwnsFocus) {
                    runCatching { focusTargets.navSearch.requestFocus() }
                }
                return@LaunchedEffect
            }
            if (searchReturnFocusItemId == null) {
                runCatching { focusTargets.contentEntry.requestFocus() }
            }
            return@LaunchedEffect
        }
        // Closing Search: reclaim a specific target when pending, else selected tab if top-nav owns focus.
        val pending = pendingTopNavFocus
        pendingTopNavFocus = null
        val target = when (pending) {
            PendingTopNavFocus.Search -> focusTargets.navSearch
            PendingTopNavFocus.Profile -> focusTargets.navProfile
            PendingTopNavFocus.SelectedTab -> focusTargets.navFor(selectedTab)
            null -> if (topNavOwnsFocus) focusTargets.navFor(selectedTab) else null
        } ?: return@LaunchedEffect
        topNavOwnsFocus = true
        withFrameNanos { }
        delay(32)
        if (topNavOwnsFocus) {
            runCatching { target.requestFocus() }
        }
    }

    LaunchedEffect(showSettings) {
        if (showSettings) {
            settingsWasVisible = true
            runCatching { settingsScreenFocusRequester.requestFocus() }
            return@LaunchedEffect
        }
        if (!settingsWasVisible) return@LaunchedEffect
        settingsWasVisible = false
        // TopNav remounts after Settings overlay — reclaim Settings row (#9/#17).
        withFrameNanos { }
        delay(32)
        topNavOwnsFocus = true
        showProfileMenu = true
        profileMenuOpenedAt = System.currentTimeMillis()
        pendingProfileMenuFocus = PendingProfileMenuFocus.Settings
    }

    LaunchedEffect(showHelp) {
        if (showHelp) {
            helpWasVisible = true
            return@LaunchedEffect
        }
        if (!helpWasVisible) return@LaunchedEffect
        helpWasVisible = false
        // Help dismiss via dialog also restores menu; pending may already be set.
        if (pendingProfileMenuFocus == null && showProfileMenu) {
            pendingProfileMenuFocus = PendingProfileMenuFocus.Help
        }
    }

    LaunchedEffect(showProfileMenu, pendingProfileMenuFocus) {
        if (!showProfileMenu) return@LaunchedEffect
        val pending = pendingProfileMenuFocus ?: return@LaunchedEffect
        pendingProfileMenuFocus = null
        withFrameNanos { }
        delay(32)
        when (pending) {
            PendingProfileMenuFocus.Settings ->
                runCatching { settingsMenuFocusRequester.requestFocus() }
            PendingProfileMenuFocus.Help ->
                runCatching { helpMenuFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(showExitConfirm) {
        if (showExitConfirm) {
            exitWasVisible = true
            return@LaunchedEffect
        }
        if (!exitWasVisible) return@LaunchedEffect
        exitWasVisible = false
        // Exit overlay remounts TopNav — reclaim the current tab (Home after Back→exit),
        // not Profile (that left focus on the avatar after dismissing the dialog).
        topNavOwnsFocus = true
        withFrameNanos { }
        withFrameNanos { }
        delay(32)
        if (topNavOwnsFocus) {
            runCatching { focusTargets.navFor(selectedTab).requestFocus() }
        }
    }

    val previewController = LocalTrailerPreviewController.current
    val browseBackgroundVisible = !showSettings && !showExitConfirm && !showHelp
    val overlayBlocksBrowseFocus = showSettings || showExitConfirm || showHelp

    LaunchedEffect(showSettings) {
        if (showSettings) {
            previewController?.clearBrowseBackground()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Runs when focus enters from nowhere — typically right after the focused tile was
            // disposed (row ↔ split-layout swap on fast D-pad). Android then re-enters at the
            // top-left item (Profile/Search); send it back to whoever owns focus instead.
            .focusProperties {
                onEnter = {
                    when {
                        overlayBlocksBrowseFocus -> Unit
                        // Opening the menu swaps the focused avatar for the menu header; landing on
                        // Search instead would dismiss the menu.
                        showProfileMenu -> if (!focusTargets.navProfile.requestFocus()) cancelFocusChange()
                        showSearch -> if (topNavOwnsFocus) focusTargets.navSearch.requestFocus()
                        topNavOwnsFocus -> focusTargets.navFor(selectedTab).requestFocus()
                        else -> {
                            val restore = focusTargets.restoreBrowseFocus
                            if (restore != null && !restore()) cancelFocusChange()
                        }
                    }
                }
            }
            .focusGroup(),
    ) {
        BrowseBackgroundHost(visible = browseBackgroundVisible)

        if (!overlayBlocksBrowseFocus) {
            when {
                showSearch -> TvSearchScreen(
                    onItemClick = onSearchItemClick,
                    keyboardFocusRequester = focusTargets.contentEntry,
                    navFocusRequester = focusTargets.navSearch,
                    requestInitialFocus = searchReturnFocusItemId == null && !topNavOwnsFocus,
                    restoreFocusItemId = searchReturnFocusItemId,
                    onRestoreFocusConsumed = onSearchReturnFocusConsumed,
                    onClaimTopNav = { topNavOwnsFocus = true },
                )
                else -> TvBrowseScreen(
                    section = browseSection,
                    onItemClick = onItemClick,
                    onPlayClick = onPlayClick,
                    onViewAllCatalog = onViewAllCatalog,
                    focusTargets = focusTargets,
                    reloadKey = contentReloadKey,
                    homeScrollResetKey = homeScrollResetKey,
                    suppressInitialContentFocus = topNavOwnsFocus,
                    restoreFocusItemId = browseReturnFocusItemId,
                    restoreFocusRowKey = browseReturnFocusRowKey,
                    onRestoreFocusConsumed = onBrowseReturnFocusConsumed,
                    onRememberBrowseOrigin = onRememberBrowseOrigin,
                    onContentFocused = {
                        if (showProfileMenu) {
                            forceDismissProfileMenu()
                        }
                        topNavOwnsFocus = false
                        // Cancel any in-flight Up→nav reclaim (fast Down back into browse).
                        browseReleaseCancelEpoch = browseReleaseToNavEpoch
                    },
                    onBrowseFocusReleasedToNav = {
                        // Only bump epoch — effect enables canFocus + requestFocus after frames.
                        browseReleaseToNavEpoch++
                    },
                )
            }

            BrowseTileTrailerOverlay(
                visible = browseBackgroundVisible && !showSearch,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0.5f),
            )

            FinStreamTvTopNav(
                selectedTab = selectedTab,
                onTabSelected = {
                    if (showSearch) {
                        pendingTopNavFocus = PendingTopNavFocus.SelectedTab
                    }
                    onShowSearchChange(false)
                    forceDismissProfileMenu()
                    showSettings = false
                    if (it == MainNavTab.Home && selectedTab != MainNavTab.Home) {
                        homeScrollResetKey++
                    }
                    onTabSelected(it)
                },
                onSearchClick = {
                    onShowSearchChange(true)
                    forceDismissProfileMenu()
                    showSettings = false
                },
                onProfileClick = {
                    topNavOwnsFocus = true
                    if (!showProfileMenu) {
                        showProfileMenu = true
                        profileMenuOpenedAt = System.currentTimeMillis()
                    }
                    if (showSearch) {
                        pendingTopNavFocus = PendingTopNavFocus.Profile
                    }
                    onShowSearchChange(false)
                    showSettings = false
                },
                onDismissProfileMenu = dismissProfileMenu,
                onSearchFocusChanged = { focused ->
                    if (focused) {
                        // Bypass grace — Search and Profile menu must not stay open together (#8).
                        forceDismissProfileMenu()
                    }
                },
                onEnterSearchContent = {
                    topNavOwnsFocus = false
                },
                onNavigateToSearchFromProfile = {
                    topNavOwnsFocus = true
                    forceDismissProfileMenu()
                    showSettings = false
                    runCatching { focusTargets.navSearch.requestFocus() }
                },
                topNavOwnsFocus = topNavOwnsFocus,
                navFocusAllowed = {
                    topNavOwnsFocus || showSearch || showProfileMenu || overlayBlocksBrowseFocus
                },
                onTopNavItemFocused = { topNavOwnsFocus = true },
                session = session,
                profileImageUrl = authRepository.currentProfileImageUrl(),
                focusTargets = focusTargets,
                contentEntryFocusRequester = focusTargets.contentEntry,
                isSearchActive = showSearch,
                isProfileMenuVisible = showProfileMenu,
                settingsFocusRequester = settingsMenuFocusRequester,
                helpFocusRequester = helpMenuFocusRequester,
                exitFocusRequester = exitMenuFocusRequester,
                onSwitchProfileScreen = {
                    showProfileMenu = false
                    onSwitchProfile()
                },
                onSettings = {
                    if (!canAccessSettings) return@FinStreamTvTopNav
                    showProfileMenu = false
                    showSettings = true
                },
                onGetHelp = {
                    showProfileMenu = false
                    showHelp = true
                },
                onExit = {
                    showProfileMenu = false
                    showExitConfirm = true
                },
                canAccessSettings = canAccessSettings,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(1f),
            )
        }

        TvHelpDialog(
            visible = showHelp,
            onDismiss = {
                showHelp = false
                showProfileMenu = true
                profileMenuOpenedAt = System.currentTimeMillis()
                pendingProfileMenuFocus = PendingProfileMenuFocus.Help
            },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f),
        )

        if (showSettings) {
            TvSettingsScreen(
                onBack = { showSettings = false },
                onServerChanged = {
                    showSettings = false
                    onServerChanged()
                },
                onPlaybackSettingsSaved = onPlaybackSettingsSaved,
                firstFocusRequester = settingsScreenFocusRequester,
            )
        }

        TvExitConfirmDialog(
            visible = showExitConfirm,
            onDismiss = { showExitConfirm = false },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f),
        )
    }
}

private enum class PendingTopNavFocus {
    Search,
    Profile,
    SelectedTab,
}

private enum class PendingProfileMenuFocus {
    Settings,
    Help,
}

private sealed interface TvScreen {
    data object Splash : TvScreen
    data object Intro : TvScreen
    data object IntroStinger : TvScreen
    data object Server : TvScreen
    data class Login(val serverUrl: String, val allowInsecure: Boolean) : TvScreen
    data class Profiles(val switching: Boolean = false) : TvScreen
    data class AddProfile(val preselectedUserId: String? = null) : TvScreen
    data class EditProfile(val userId: String) : TvScreen
    data object Main : TvScreen
    data class Detail(
        val itemId: String,
        val preferredSeasonNumber: Int? = null,
        val focusEpisodeId: String? = null,
        val restoreEpisodesPanel: Boolean = false,
    ) : TvScreen
    data class Player(
        val itemId: String = "",
        val startTicks: Long = 0L,
    ) : TvScreen
    data class Trailer(val trailerItemId: String, val title: String) : TvScreen
    data class CatalogGrid(val type: CatalogType) : TvScreen
}
