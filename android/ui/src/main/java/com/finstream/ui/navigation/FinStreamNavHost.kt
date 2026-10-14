package com.finstream.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.zIndex
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.finstream.ui.components.CastOverlayHost
import com.finstream.ui.components.ExitConfirmDialog
import com.finstream.ui.screens.EditProfileScreen
import com.finstream.ui.screens.AddProfileScreen
import com.finstream.ui.screens.CatalogGridScreen
import com.finstream.ui.screens.MainScreen
import com.finstream.ui.screens.DetailScreen
import com.finstream.ui.screens.DownloadsScreen
import com.finstream.ui.screens.HomeScreen
import com.finstream.ui.screens.LoginScreen
import com.finstream.ui.screens.FavoritesListScreen
import com.finstream.ui.screens.PlayerScreen
import com.finstream.ui.screens.ProfilesScreen
import com.finstream.ui.screens.SearchScreen
import com.finstream.ui.screens.ServerScreen
import com.finstream.ui.screens.SettingsScreen
import com.finstream.ui.screens.SplashScreen
import com.finstream.ui.screens.TrailerScreen
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.android.core.viewmodel.SplashDestination
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import org.koin.compose.koinInject

private const val TABLET_SMALLEST_WIDTH_DP = 600

@Composable
fun FinStreamNavHost(
    deepLinkUri: android.net.Uri? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    var contentReloadKey by remember { mutableIntStateOf(0) }
    var profileReloadKey by remember { mutableIntStateOf(0) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var pendingDeepLink by remember {
        mutableStateOf<com.finstream.android.core.deeplink.FinStreamDeepLinks.Target?>(null)
    }
    val authRepository: AuthRepository = koinInject()
    val libraryRepository: LibraryRepository = koinInject()
    val session by authRepository.session.collectAsState()
    val configuration = LocalConfiguration.current
    val useLargeTiles = configuration.smallestScreenWidthDp >= TABLET_SMALLEST_WIDTH_DP
    val requestExitApp = { showExitConfirm = true }

    LaunchedEffect(deepLinkUri) {
        val target = com.finstream.android.core.deeplink.FinStreamDeepLinks.parse(deepLinkUri)
            ?: return@LaunchedEffect
        pendingDeepLink = target
        onDeepLinkConsumed()
    }

    fun applyPendingDeepLinkIfReady(): Boolean {
        val target = pendingDeepLink ?: return false
        if (session == null) return false
        pendingDeepLink = null
        when (target.kind) {
            com.finstream.android.core.deeplink.FinStreamDeepLinks.Target.Kind.Play -> {
                navController.navigate(Routes.HOME) {
                    popUpTo(Routes.SPLASH) { inclusive = false }
                }
                navController.navigate(Routes.player(target.itemId, target.startTicks))
            }
            com.finstream.android.core.deeplink.FinStreamDeepLinks.Target.Kind.Detail -> {
                navController.navigate(Routes.HOME) {
                    popUpTo(Routes.SPLASH) { inclusive = false }
                }
                navController.navigate(Routes.detail(target.itemId))
            }
        }
        return true
    }

    LaunchedEffect(pendingDeepLink, session?.user?.id) {
        applyPendingDeepLinkIfReady()
    }

    LaunchedEffect(authRepository) {
        authRepository.sessionExpired.collect {
            contentReloadKey++
            navController.navigate(Routes.PROFILES) {
                popUpTo(Routes.SPLASH) { inclusive = false }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(onNavigate = { destination ->
                val route = when (destination) {
                    SplashDestination.Server -> Routes.SERVER
                    SplashDestination.Profiles -> Routes.PROFILES
                    SplashDestination.Home -> Routes.HOME
                }
                navController.navigate(route) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
            })
        }
        composable(Routes.SERVER) {
            ServerScreen(onConnected = { serverUrl, allowInsecure ->
                navController.navigate("login?serverUrl=$serverUrl&allowInsecure=$allowInsecure")
            })
        }
        composable(
            route = "login?serverUrl={serverUrl}&allowInsecure={allowInsecure}",
            arguments = listOf(
                navArgument("serverUrl") { type = NavType.StringType },
                navArgument("allowInsecure") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val serverUrl = entry.arguments?.getString("serverUrl").orEmpty()
            val allowInsecure = entry.arguments?.getBoolean("allowInsecure") ?: false
            LoginScreen(
                serverUrl = serverUrl,
                allowInsecure = allowInsecure,
                onLoggedIn = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.SERVER) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.PROFILES) {
            ProfilesScreen(
                profileReloadKey = profileReloadKey,
                useLargeTiles = useLargeTiles,
                onProfileSelected = {
                    contentReloadKey++
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.PROFILES) { inclusive = true }
                    }
                },
                onAddProfile = { userId ->
                    navController.navigate(Routes.addProfile(userId))
                },
                onEditProfile = { navController.navigate(Routes.editProfile(it)) },
                onOpenSettings = {
                    if (authRepository.canAccessAppSettings()) {
                        navController.navigate(Routes.SETTINGS)
                    }
                },
                onProfileRemoved = { wasActive ->
                    if (wasActive) {
                        contentReloadKey++
                    }
                },
                onExitAppRequest = requestExitApp,
            )
        }
        composable(
            route = Routes.EDIT_PROFILE,
            arguments = listOf(navArgument("userId") { type = NavType.StringType }),
        ) { entry ->
            val userId = entry.arguments?.getString("userId").orEmpty()
            EditProfileScreen(
                userId = userId,
                onBack = { navController.popBackStack() },
                onSaved = { affectsActiveProfile ->
                    if (affectsActiveProfile) {
                        contentReloadKey++
                    }
                    navController.popBackStack()
                },
                onDeleted = { wasActiveProfile ->
                    if (wasActiveProfile) {
                        contentReloadKey++
                    }
                    navController.popBackStack()
                },
            )
        }
        composable(
            route = Routes.ADD_PROFILE,
            arguments = listOf(
                navArgument("userId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            val preselectedUserId = entry.arguments
                ?.getString("userId")
                ?.takeIf { it.isNotBlank() }
            AddProfileScreen(
                preselectedUserId = preselectedUserId,
                onBack = { navController.popBackStack() },
                onProfileAdded = {
                    profileReloadKey++
                    navController.popBackStack()
                },
            )
        }
        composable(Routes.SETTINGS) {
            LaunchedEffect(Unit) {
                if (!authRepository.canAccessAppSettings()) {
                    navController.popBackStack()
                }
            }
            if (authRepository.canAccessAppSettings()) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onServerChanged = {
                        navController.navigate(Routes.SERVER) {
                            popUpTo(Routes.SPLASH) { inclusive = false }
                        }
                    },
                )
            }
        }
        composable(Routes.HOME) {
            MainScreen(
                onItemClick = { target ->
                    navController.navigate(
                        Routes.detail(
                            target.itemId,
                            target.preferredSeasonNumber,
                            target.focusEpisodeId,
                        ),
                    )
                },
                onPlayClick = { id, ticks -> navController.navigate(Routes.player(id, ticks)) },
                onViewAllCatalog = { type ->
                    navController.navigate(Routes.catalog(type.name.lowercase()))
                },
                onSwitchProfile = { navController.navigate(Routes.PROFILES) },
                onAddProfile = { userId -> navController.navigate(Routes.addProfile(userId)) },
                onProfileSwitched = { contentReloadKey++ },
                onOpenSettings = {
                    if (authRepository.canAccessAppSettings()) {
                        navController.navigate(Routes.SETTINGS)
                    }
                },
                onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                onExitAppRequest = requestExitApp,
                contentReloadKey = contentReloadKey,
                useLargeTiles = useLargeTiles,
            )
        }
        composable(
            route = Routes.CATALOG,
            arguments = listOf(navArgument("type") { type = NavType.StringType }),
        ) { entry ->
            val typeArg = entry.arguments?.getString("type").orEmpty()
            val catalogType = when (typeArg.lowercase()) {
                "series" -> CatalogType.Series
                else -> CatalogType.Movies
            }
            CatalogGridScreen(
                catalogType = catalogType,
                onBack = { navController.popBackStack() },
                onItemClick = { target ->
                    navController.navigate(
                        Routes.detail(
                            target.itemId,
                            target.preferredSeasonNumber,
                            target.focusEpisodeId,
                        ),
                    )
                },
                useLargeTiles = useLargeTiles,
            )
        }
        composable(
            route = Routes.DETAIL,
            arguments = listOf(
                navArgument("itemId") { type = NavType.StringType },
                navArgument("season") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("episode") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            val itemId = entry.arguments?.getString("itemId").orEmpty()
            val seasonArg = entry.arguments?.getInt("season") ?: -1
            val preferredSeasonNumber = seasonArg.takeIf { it >= 0 }
            val focusEpisodeId = entry.arguments?.getString("episode")?.takeIf { it.isNotBlank() }
            DetailScreen(
                itemId = itemId,
                preferredSeasonNumber = preferredSeasonNumber,
                focusEpisodeId = focusEpisodeId,
                onBack = { navController.popBackStack() },
                onPlay = { id, ticks -> navController.navigate(Routes.player(id, ticks)) },
                onDetailNavigate = { id, season ->
                    navController.navigate(Routes.detail(id, season))
                },
                onWatchTrailer = { source, title ->
                    navController.navigate(Routes.trailer(source.trailerItemId, title))
                },
            )
        }
        composable(Routes.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onItemClick = { target ->
                    navController.navigate(
                        Routes.detail(
                            target.itemId,
                            target.preferredSeasonNumber,
                            target.focusEpisodeId,
                        ),
                    )
                },
            )
        }
        composable(Routes.MY_LIST) {
            FavoritesListScreen(
                onBack = { navController.popBackStack() },
                onItemClick = { target ->
                    navController.navigate(
                        Routes.detail(
                            target.itemId,
                            target.preferredSeasonNumber,
                            target.focusEpisodeId,
                        ),
                    )
                },
            )
        }
        composable(Routes.DOWNLOADS) {
            DownloadsScreen(
                onBack = { navController.popBackStack() },
                onPlay = { id, ticks -> navController.navigate(Routes.player(id, ticks)) },
            )
        }
        composable(
            route = Routes.PLAYER,
            arguments = listOf(
                navArgument("itemId") { type = NavType.StringType },
                navArgument("startTicks") { type = NavType.LongType; defaultValue = 0L },
            ),
        ) { entry ->
            val itemId = entry.arguments?.getString("itemId").orEmpty()
            val startTicks = entry.arguments?.getLong("startTicks") ?: 0L
            PlayerScreen(
                itemId = itemId,
                startTicks = startTicks,
                onBack = {
                    com.finstream.android.core.pip.PhonePipSession.active = false
                    libraryRepository.requestPlaybackProgressRefresh(itemId)
                    navController.popBackStack()
                },
                useTvLayout = true,
                useTouchInteraction = true,
                enablePictureInPicture = true,
            )
        }
        composable(
            route = Routes.TRAILER,
            arguments = listOf(
                navArgument("trailerItemId") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val trailerItemId = entry.arguments?.getString("trailerItemId").orEmpty()
            val title = entry.arguments?.getString("title").orEmpty()
            TrailerScreen(
                trailerItemId = trailerItemId,
                title = title,
                onBack = { navController.popBackStack() },
            )
        }
    }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .zIndex(2f),
        ) {
            CastOverlayHost()
        }

        ExitConfirmDialog(
            visible = showExitConfirm,
            onDismiss = { showExitConfirm = false },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f),
            requestFocusOnShow = false,
        )
    }
}
