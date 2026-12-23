package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamTheme
import com.finstream.shared.di.sharedModule
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.presentation.CatalogType
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.session.DesktopSessionStorage
import com.finstream.shared.session.SavedProfile
import com.finstream.shared.session.jellyfinClientConfigForDesktop
import com.finstream.shared.settings.DevDefaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image
import org.koin.core.context.startKoin
import org.koin.java.KoinJavaComponent.getKoin

/** FinStream-web-like frame from reference screenshots (~16:9). */
private val DesktopWindowSize = DpSize(1280.dp, 800.dp)

private fun loadWindowIcon(): Painter? {
    val bytes = object {}.javaClass.getResourceAsStream("/icon.png")?.readBytes() ?: return null
    return BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap())
}

private val DesktopBrowseTabs = listOf(
    DesktopTab.Home,
    DesktopTab.Series,
    DesktopTab.Movies,
    DesktopTab.NewAndHot,
    DesktopTab.MyList,
)

fun main() = application {
    val storage = DesktopSessionStorage()
    startKoin {
        modules(
            sharedModule(
                storage,
                storage,
                jellyfinClientConfigForDesktop(DesktopAppVersion.current()),
                com.finstream.shared.cache.DesktopBrowseSnapshotCache(),
            ),
        )
    }
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        Strings.language =
            com.finstream.shared.i18n.AppLanguage.fromCode(storage.getAppLanguageCode())
    }

    val windowState = rememberWindowState(size = DesktopWindowSize)
    Window(
        onCloseRequest = ::exitApplication,
        title = S(Strings.StringKey.APP_NAME),
        state = windowState,
        resizable = true,
        icon = loadWindowIcon(),
    ) {
        FinStreamTheme {
            DesktopApp(
                hostWindow = window,
                windowState = windowState,
                onExitApplication = ::exitApplication,
            )
        }
    }
}

private enum class DesktopScreen {
    Server,
    Login,
    Profiles,
    Main,
    Catalog,
    Player,
    Settings,
}

private fun DesktopTab.toBrowseSection(): BrowseSection? = when (this) {
    DesktopTab.Home -> BrowseSection.Home
    DesktopTab.Series -> BrowseSection.Series
    DesktopTab.Movies -> BrowseSection.Movies
    DesktopTab.NewAndHot -> BrowseSection.NewAndHot
    DesktopTab.MyList -> BrowseSection.MyList
    DesktopTab.Search -> null
}

@Composable
private fun DesktopApp(
    hostWindow: java.awt.Window,
    windowState: WindowState,
    onExitApplication: () -> Unit,
) {
    val appLanguage by Strings.languageFlow.collectAsState()
    @Suppress("UNUSED_VARIABLE")
    val languageTick = appLanguage
    var screen by remember { mutableStateOf(DesktopScreen.Server) }
    var mainTab by remember { mutableStateOf(DesktopTab.Home) }
    var catalogType by remember { mutableStateOf<CatalogType?>(null) }
    var serverUrl by remember { mutableStateOf(DevDefaults.JELLYFIN_SERVER_URL) }
    var allowInsecure by remember { mutableStateOf(false) }
    var selectedItemId by remember { mutableStateOf<String?>(null) }
    var playerItemId by remember { mutableStateOf<String?>(null) }
    var playerStartTicks by remember { mutableStateOf(0L) }
    var castSession by remember { mutableStateOf<DesktopCastSession?>(null) }
    var castPicker by remember { mutableStateOf<Pair<String, Long>?>(null) }
    var otherProfiles by remember { mutableStateOf<List<SavedProfile>>(emptyList()) }
    var currentProfileName by remember { mutableStateOf<String?>(null) }
    var currentProfileImage by remember { mutableStateOf<String?>(null) }

    val authRepository = remember { getKoin().get<AuthRepository>() }
    val libraryRepository = remember { getKoin().get<LibraryRepository>() }
    val scope = rememberCoroutineScope()

    fun openPlayer(itemId: String, startTicks: Long?) {
        scope.launch {
            runCatching {
                libraryRepository.resolvePlayablePlayback(
                    itemId = itemId,
                    startTicks = startTicks,
                )
            }.onSuccess { playable ->
                playerItemId = playable.itemId
                playerStartTicks = playable.startTicks
                screen = DesktopScreen.Player
            }
        }
    }

    fun refreshProfileChrome() {
        scope.launch {
            val session = authRepository.session.value
            currentProfileName = session?.user?.name
            currentProfileImage = authRepository.currentProfileImageUrl()
            val all = authRepository.getSavedProfilesForCurrentServer()
            otherProfiles = all.filter { it.userId != session?.user?.id }
        }
    }

    LaunchedEffect(Unit) {
        authRepository.getSavedServer()?.let { server ->
            serverUrl = server.url
            allowInsecure = server.allowInsecureCertificates
            if (authRepository.restoreLastSession() != null) {
                screen = DesktopScreen.Profiles
            }
        }
    }

    LaunchedEffect(screen) {
        if (screen == DesktopScreen.Main) refreshProfileChrome()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        castSession?.let { session ->
            DesktopCastBar(
                session = session,
                onSessionChange = { castSession = it },
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (screen) {
                DesktopScreen.Server -> DesktopServerScreen(
                    serverUrl = serverUrl,
                    allowInsecure = allowInsecure,
                    onServerUrlChange = { serverUrl = it },
                    onAllowInsecureChange = { allowInsecure = it },
                    onConnected = { screen = DesktopScreen.Login },
                )
                DesktopScreen.Login -> DesktopLoginScreen(
                    serverUrl = serverUrl,
                    allowInsecure = allowInsecure,
                    onLoggedIn = { screen = DesktopScreen.Profiles },
                )
                DesktopScreen.Profiles -> DesktopProfilesScreen(
                    onProfileSelected = {
                        mainTab = DesktopTab.Home
                        screen = DesktopScreen.Main
                    },
                    onSignOut = {
                        scope.launch {
                            authRepository.logout()
                            screen = DesktopScreen.Login
                        }
                    },
                )
                DesktopScreen.Main -> Box(Modifier.fillMaxSize()) {
                    DesktopMainShell(
                        hostWindow = hostWindow,
                        selectedTab = mainTab,
                        onTabSelected = { mainTab = it },
                        currentProfileName = currentProfileName,
                        currentProfileImageUrl = currentProfileImage,
                        otherProfiles = otherProfiles,
                        profileImageUrl = { authRepository.profileImageUrl(it) },
                        onSwitchProfile = { profile ->
                            scope.launch {
                                runCatching { authRepository.switchProfile(profile) }
                                refreshProfileChrome()
                                mainTab = DesktopTab.Home
                            }
                        },
                        onManageProfiles = { screen = DesktopScreen.Profiles },
                        onOpenSettings = { screen = DesktopScreen.Settings },
                        onSignOut = {
                            scope.launch {
                                authRepository.logout()
                                screen = DesktopScreen.Login
                            }
                        },
                        hoverEnabled = selectedItemId == null,
                        onItemClick = { selectedItemId = it },
                        onPlayClick = { id, ticks ->
                            // 0 means "auto" so Series can resolve to an in-progress episode.
                            openPlayer(id, startTicks = ticks.takeIf { it > 0L })
                        },
                        onViewAllCatalog = { type ->
                            catalogType = type
                            screen = DesktopScreen.Catalog
                        },
                    )
                    selectedItemId?.let { itemId ->
                        DesktopDetailModal(
                            itemId = itemId,
                            onDismiss = { selectedItemId = null },
                            onPlay = { id, ticks ->
                                selectedItemId = null
                                playerItemId = id
                                playerStartTicks = ticks
                                screen = DesktopScreen.Player
                            },
                            onCast = { id, ticks -> castPicker = id to ticks },
                        )
                    }
                }
                DesktopScreen.Catalog -> catalogType?.let { type ->
                    DesktopCatalogScreen(
                        catalogType = type,
                        onBack = { screen = DesktopScreen.Main },
                        onItemClick = { selectedItemId = it; screen = DesktopScreen.Main },
                    )
                }
                DesktopScreen.Player -> playerItemId?.let { itemId ->
                    DesktopPlayerScreen(
                        itemId = itemId,
                        startTicks = playerStartTicks,
                        hostWindow = hostWindow,
                        windowState = windowState,
                        onBack = { playedItemId ->
                            libraryRepository.requestPlaybackProgressRefresh(playedItemId)
                            if (windowState.placement == WindowPlacement.Fullscreen) {
                                windowState.placement = WindowPlacement.Floating
                            }
                            screen = DesktopScreen.Main
                        },
                        onPlayItem = { id, ticks ->
                            playerItemId = id
                            playerStartTicks = ticks
                        },
                    )
                }
                DesktopScreen.Settings -> DesktopSettingsScreen(
                    onBack = { screen = DesktopScreen.Main },
                    onServerChanged = {
                        screen = DesktopScreen.Login
                    },
                    onExitForInstall = onExitApplication,
                )
            }
        }
    }

    castPicker?.let { (itemId, ticks) ->
        DesktopCastPickerDialog(
            itemId = itemId,
            startTicks = ticks,
            onDismiss = { castPicker = null },
            onCastStarted = { castSession = it },
        )
    }
}

@Composable
private fun DesktopMainShell(
    hostWindow: java.awt.Window,
    selectedTab: DesktopTab,
    onTabSelected: (DesktopTab) -> Unit,
    currentProfileName: String?,
    currentProfileImageUrl: String?,
    otherProfiles: List<SavedProfile>,
    profileImageUrl: (SavedProfile) -> String?,
    onSwitchProfile: (SavedProfile) -> Unit,
    onManageProfiles: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
    hoverEnabled: Boolean,
    onItemClick: (String) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit,
) {
    var profileMenuOpen by remember { mutableStateOf(false) }
    val overlaysClear = hoverEnabled && !profileMenuOpen
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Don't steal arrows while typing in Search.
                if (selectedTab == DesktopTab.Search) return@onPreviewKeyEvent false
                val index = DesktopBrowseTabs.indexOf(selectedTab)
                if (index < 0) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        if (index > 0) {
                            onTabSelected(DesktopBrowseTabs[index - 1])
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionRight -> {
                        if (index < DesktopBrowseTabs.lastIndex) {
                            onTabSelected(DesktopBrowseTabs[index + 1])
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = DesktopNavHeight),
        ) {
            when (selectedTab) {
                DesktopTab.Search -> DesktopSearchScreen(onItemClick = onItemClick)
                DesktopTab.MyList -> DesktopBrowseScreen(
                    section = BrowseSection.MyList,
                    myListGrid = true,
                    hoverEnabled = overlaysClear,
                    hostWindow = hostWindow,
                    onItemClick = onItemClick,
                    onPlayClick = onPlayClick,
                    onViewAllCatalog = onViewAllCatalog,
                )
                else -> {
                    val section = selectedTab.toBrowseSection() ?: BrowseSection.Home
                    DesktopBrowseScreen(
                        section = section,
                        hoverEnabled = overlaysClear,
                        hostWindow = hostWindow,
                        onItemClick = onItemClick,
                        onPlayClick = onPlayClick,
                        onViewAllCatalog = onViewAllCatalog,
                    )
                }
            }
        }
        DesktopTopNav(
            selectedTab = selectedTab,
            onTabSelected = onTabSelected,
            currentProfileName = currentProfileName,
            currentProfileImageUrl = currentProfileImageUrl,
            otherProfiles = otherProfiles,
            profileImageUrl = profileImageUrl,
            onSwitchProfile = onSwitchProfile,
            onManageProfiles = onManageProfiles,
            onOpenSettings = onOpenSettings,
            onSignOut = onSignOut,
            onMenuOpenChange = { profileMenuOpen = it },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun DesktopServerScreen(
    serverUrl: String,
    allowInsecure: Boolean,
    onServerUrlChange: (String) -> Unit,
    onAllowInsecureChange: (Boolean) -> Unit,
    onConnected: () -> Unit,
) {
    val authRepository = remember { getKoin().get<AuthRepository>() }
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().background(FinStreamColors.Background).padding(32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            S(Strings.StringKey.APP_NAME),
            style = MaterialTheme.typography.displayLarge,
            color = FinStreamColors.Accent,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = serverUrl,
            onValueChange = onServerUrlChange,
            label = { Text(S(Strings.StringKey.SERVER_URL)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = allowInsecure, onCheckedChange = onAllowInsecureChange)
            Text(S(Strings.StringKey.ALLOW_INSECURE), color = FinStreamColors.TextSecondary)
        }
        error?.let { Text(it, color = FinStreamColors.Accent) }
        Spacer(Modifier.height(16.dp))
        FinStreamAccentButton(
            text = S(Strings.StringKey.CONNECT),
            onClick = {
                isLoading = true
                scope.launch {
                    runCatching {
                        authRepository.testServerConnection(serverUrl, allowInsecure)
                    }
                        .onSuccess { resolved ->
                            onServerUrlChange(resolved.url)
                            onConnected()
                        }
                        .onFailure { err -> error = err.message }
                    isLoading = false
                }
            },
        )
        if (isLoading) CircularProgressIndicator(color = FinStreamColors.Accent)
    }
}

@Composable
private fun DesktopLoginScreen(
    serverUrl: String,
    allowInsecure: Boolean,
    onLoggedIn: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val authRepository = remember { getKoin().get<AuthRepository>() }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().background(FinStreamColors.Background).padding(32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            S(Strings.StringKey.LOGIN),
            style = MaterialTheme.typography.headlineLarge,
            color = FinStreamColors.TextPrimary,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text(S(Strings.StringKey.USERNAME)) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(S(Strings.StringKey.PASSWORD)) },
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = FinStreamColors.Accent) }
        Spacer(Modifier.height(16.dp))
        FinStreamAccentButton(
            text = S(Strings.StringKey.LOGIN),
            onClick = {
                scope.launch {
                    runCatching {
                        authRepository.login(serverUrl, username, password, allowInsecure)
                    }.onSuccess { onLoggedIn() }
                        .onFailure { err -> error = err.message }
                }
            },
        )
    }
}

