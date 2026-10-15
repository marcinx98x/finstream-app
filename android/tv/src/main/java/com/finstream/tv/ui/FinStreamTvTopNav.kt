package com.finstream.tv.ui



import androidx.compose.animation.core.animateFloatAsState

import androidx.compose.foundation.background

import androidx.compose.foundation.focusGroup

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.interaction.collectIsFocusedAsState

import androidx.compose.foundation.layout.Arrangement

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.widthIn

import androidx.compose.foundation.layout.wrapContentWidth

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.filled.KeyboardArrowDown

import androidx.compose.material.icons.filled.Search

import androidx.compose.material3.Icon

import androidx.compose.material3.Text

import androidx.compose.runtime.Composable

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableIntStateOf

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.remember

import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.runtime.rememberUpdatedState

import androidx.compose.runtime.setValue

import androidx.compose.runtime.withFrameNanos

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.draw.clip

import androidx.compose.ui.focus.FocusRequester

import androidx.compose.ui.focus.focusProperties

import androidx.compose.ui.focus.focusRequester

import androidx.compose.ui.graphics.Brush

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.input.key.Key

import androidx.compose.ui.input.key.KeyEventType

import androidx.compose.ui.input.key.key

import androidx.compose.ui.input.key.onKeyEvent

import androidx.compose.ui.input.key.onPreviewKeyEvent

import androidx.compose.ui.input.key.type

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp

import androidx.compose.ui.zIndex

import androidx.tv.material3.ExperimentalTvMaterial3Api

import com.finstream.designsystem.components.focusableClickable

import com.finstream.designsystem.theme.FinStreamColors

import com.finstream.designsystem.theme.FinStreamDimens

import com.finstream.shared.i18n.S

import com.finstream.shared.i18n.Strings

import com.finstream.shared.session.ServerSession

import com.finstream.tv.R

import kotlinx.coroutines.Job

import kotlinx.coroutines.delay

import kotlinx.coroutines.launch

/** Focus has to rest on a tab this long before its content loads (passing over does not switch). */
private const val TAB_SELECT_DWELL_MS = 400L



@OptIn(ExperimentalTvMaterial3Api::class)

@Composable

fun FinStreamTvTopNav(

    selectedTab: MainNavTab,

    onTabSelected: (MainNavTab) -> Unit,

    onSearchClick: () -> Unit,

    onProfileClick: () -> Unit,

    onDismissProfileMenu: () -> Unit = {},

    onSearchFocusChanged: (Boolean) -> Unit = {},

    onEnterSearchContent: () -> Unit = {},

    /** Right from Profile: close the menu and focus the Search icon (does not open Search). */
    onNavigateToSearchFromProfile: () -> Unit = {},

    onProfileFocusChanged: (Boolean) -> Unit = {},

    topNavOwnsFocus: Boolean = false,

    /**
     * Read at focus time (not composition time): hosts flip ownership and request focus in the
     * same callback, before the bar recomposes.
     */
    navFocusAllowed: () -> Boolean = { true },

    onTopNavItemFocused: () -> Unit = {},

    session: ServerSession?,

    profileImageUrl: String?,

    focusTargets: TvFocusTargets,

    contentEntryFocusRequester: FocusRequester,

    isSearchActive: Boolean = false,

    isProfileMenuVisible: Boolean = false,

    settingsFocusRequester: FocusRequester,

    helpFocusRequester: FocusRequester,

    exitFocusRequester: FocusRequester,

    onSwitchProfileScreen: () -> Unit,

    onSettings: () -> Unit,

    onGetHelp: () -> Unit,

    onExit: () -> Unit,

    canAccessSettings: Boolean = true,

    modifier: Modifier = Modifier,

) {

    val navScale = 1f

    var navMenuFocusCount by remember { mutableIntStateOf(0) }
    var searchFocused by remember { mutableStateOf(false) }
    val onNavMenuFocusChanged: (Boolean) -> Unit = { focused ->
        if (focused) {
            navMenuFocusCount++
            onTopNavItemFocused()
        } else if (navMenuFocusCount > 0) {
            navMenuFocusCount--
        }
    }
    // While any bar item is focused only that item gets the pill (no double highlight during dwell).
    val tabSelectedVisible = !isSearchActive && !searchFocused && navMenuFocusCount == 0
    val navMenuScale by animateFloatAsState(
        targetValue = if (navMenuFocusCount > 0) FinStreamDimens.PosterFocusScale else 1f,
        label = "topNavMenuScale",
    )

    // After a tab switch the browse remount can drop focus — reclaim only when nothing in the bar
    // holds it, otherwise this steals focus back from a tab the user already moved on to.
    val isSearchActiveLatest by rememberUpdatedState(isSearchActive)
    val topNavOwnsFocusLatest by rememberUpdatedState(topNavOwnsFocus)
    LaunchedEffect(selectedTab) {
        if (!topNavOwnsFocusLatest) return@LaunchedEffect
        if (isSearchActiveLatest) return@LaunchedEffect
        withFrameNanos { }
        if (!topNavOwnsFocusLatest || isSearchActiveLatest) return@LaunchedEffect
        if (navMenuFocusCount > 0) return@LaunchedEffect
        runCatching { focusTargets.navFor(selectedTab).requestFocus() }
    }

    val barHeight = FinStreamDimens.NavTopBarHeight

    val closedProfileWidth = 56.dp * navScale

    val profileHeaderHeight = 36.dp * navScale

    val profileTopPadding = (barHeight - profileHeaderHeight) / 2

    val navHorizontalPadding = FinStreamDimens.ScreenPadding * navScale



    Box(

        modifier = modifier
            .fillMaxWidth()
            // Focus re-entry after a disposed browse tile picks the top-left item (Profile/Search);
            // the bar only accepts focus while the host says it owns it.
            .focusProperties {
                onEnter = {
                    if (!navFocusAllowed()) cancelFocusChange()
                }
            }
            .focusGroup(),

    ) {

        Box(

            modifier = Modifier

                .fillMaxWidth()

                .height(barHeight + FinStreamDimens.NavTopScrimExtra * navScale)

                .background(

                    Brush.verticalGradient(

                        colorStops = arrayOf(

                            0f to FinStreamColors.NavBackground,

                            0.55f to FinStreamColors.NavBackground.copy(alpha = 0.72f),

                            1f to Color.Transparent,

                        ),

                    ),

                ),

        )



        Row(

            modifier = Modifier

                .fillMaxWidth()

                .height(barHeight)

                .padding(horizontal = navHorizontalPadding),

            verticalAlignment = Alignment.CenterVertically,

        ) {

        Spacer(modifier = Modifier.width(closedProfileWidth))



        Row(

            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    scaleX = navMenuScale
                    scaleY = navMenuScale
                },

            verticalAlignment = Alignment.CenterVertically,

            horizontalArrangement = Arrangement.Center,

        ) {

            TopNavIconButton(

                focusRequester = focusTargets.navSearch,

                contentEntryFocusRequester = contentEntryFocusRequester,

                leftFocusRequester = focusTargets.navProfile,

                rightFocusRequester = focusTargets.navHome,

                isActive = isSearchActive,

                allowFocus = topNavOwnsFocus || isSearchActive,

                onClick = onSearchClick,

                onEnterContent = onEnterSearchContent,

                onFocusChanged = { focused ->
                    searchFocused = focused
                    onNavMenuFocusChanged(focused)
                    onSearchFocusChanged(focused)
                },

                navScale = navScale,

            ) { tint ->

                Icon(

                    imageVector = Icons.Default.Search,

                    contentDescription = S(Strings.StringKey.SEARCH),

                    tint = tint,

                    modifier = Modifier.size(FinStreamDimens.ButtonIconSize * navScale),

                )

            }

            Spacer(modifier = Modifier.width(8.dp * navScale))

            TopNavTab(

                label = S(Strings.StringKey.HOME),

                selected = selectedTab == MainNavTab.Home && tabSelectedVisible,

                isCurrentTab = selectedTab == MainNavTab.Home && !isSearchActive,

                focusRequester = focusTargets.navHome,

                contentEntryFocusRequester = contentEntryFocusRequester,

                leftFocusRequester = focusTargets.navSearch,

                rightFocusRequester = focusTargets.navSeries,

                onSelect = { onTabSelected(MainNavTab.Home) },

                navScale = navScale,

                topNavOwnsFocus = topNavOwnsFocus,

                onFocusChanged = { focused ->
                    onNavMenuFocusChanged(focused)
                    if (focused) {
                        onDismissProfileMenu()
                    }
                },

            )

            TopNavTab(

                label = S(Strings.StringKey.SERIES),

                selected = selectedTab == MainNavTab.Series && tabSelectedVisible,

                isCurrentTab = selectedTab == MainNavTab.Series && !isSearchActive,

                focusRequester = focusTargets.navSeries,

                contentEntryFocusRequester = contentEntryFocusRequester,

                leftFocusRequester = focusTargets.navHome,

                rightFocusRequester = focusTargets.navMovies,

                onSelect = { onTabSelected(MainNavTab.Series) },

                navScale = navScale,

                topNavOwnsFocus = topNavOwnsFocus,

                onFocusChanged = { focused ->
                    onNavMenuFocusChanged(focused)
                    if (focused) {
                        onDismissProfileMenu()
                    }
                },

            )

            TopNavTab(

                label = S(Strings.StringKey.MOVIES),

                selected = selectedTab == MainNavTab.Movies && tabSelectedVisible,

                isCurrentTab = selectedTab == MainNavTab.Movies && !isSearchActive,

                focusRequester = focusTargets.navMovies,

                contentEntryFocusRequester = contentEntryFocusRequester,

                leftFocusRequester = focusTargets.navSeries,

                rightFocusRequester = focusTargets.navMyList,

                onSelect = { onTabSelected(MainNavTab.Movies) },

                navScale = navScale,

                topNavOwnsFocus = topNavOwnsFocus,

                onFocusChanged = { focused ->
                    onNavMenuFocusChanged(focused)
                    if (focused) {
                        onDismissProfileMenu()
                    }
                },

            )

            TopNavTab(

                label = S(Strings.StringKey.MY_LIST),

                selected = selectedTab == MainNavTab.MyList && tabSelectedVisible,

                isCurrentTab = selectedTab == MainNavTab.MyList && !isSearchActive,

                focusRequester = focusTargets.navMyList,

                contentEntryFocusRequester = contentEntryFocusRequester,

                leftFocusRequester = focusTargets.navMovies,

                rightFocusRequester = null,

                onSelect = { onTabSelected(MainNavTab.MyList) },

                navScale = navScale,

                topNavOwnsFocus = topNavOwnsFocus,

                onFocusChanged = { focused ->
                    onNavMenuFocusChanged(focused)
                    if (focused) {
                        onDismissProfileMenu()
                    }
                },

            )

        }



            // Keep tabs centered after removing the right-side brand mark (balances left profile spacer).
            Spacer(modifier = Modifier.width(closedProfileWidth))

        }



        TopNavProfile(

            session = session,

            profileImageUrl = profileImageUrl,

            focusRequester = focusTargets.navProfile,

            contentEntryFocusRequester = contentEntryFocusRequester,

            settingsFocusRequester = settingsFocusRequester,

            helpFocusRequester = helpFocusRequester,

            exitFocusRequester = exitFocusRequester,

            rightFocusRequester = focusTargets.navSearch,

            isProfileMenuVisible = isProfileMenuVisible,

            topNavOwnsFocus = topNavOwnsFocus,

            onClick = onProfileClick,

            onNavigateToSearch = {
                onNavigateToSearchFromProfile()
                true
            },

            onFocusChanged = { focused ->
                onNavMenuFocusChanged(focused)
                onProfileFocusChanged(focused)
            },

            onSwitchProfileScreen = onSwitchProfileScreen,

            onSettings = onSettings,

            onGetHelp = onGetHelp,

            onExit = onExit,

            canAccessSettings = canAccessSettings,

            navScale = navScale,

            modifier = Modifier

                .align(Alignment.TopStart)

                .padding(

                    start = navHorizontalPadding,

                    top = profileTopPadding,

                )

                .zIndex(2f),

        )

    }

}



@OptIn(ExperimentalTvMaterial3Api::class)

@Composable

private fun TopNavTab(

    label: String,

    selected: Boolean,

    focusRequester: FocusRequester,

    contentEntryFocusRequester: FocusRequester,

    leftFocusRequester: FocusRequester?,

    rightFocusRequester: FocusRequester?,

    /** Tab whose content is on screen (independent of the visual [selected] pill). */
    isCurrentTab: Boolean,

    /** Select this tab only — do not enter browse content. */
    onSelect: () -> Unit,

    navScale: Float,

    topNavOwnsFocus: Boolean = false,

    onFocusChanged: (Boolean) -> Unit = {},

) {

    val interactionSource = remember { MutableInteractionSource() }

    val isFocused by interactionSource.collectIsFocusedAsState()

    val highlighted = selected || isFocused

    val scope = rememberCoroutineScope()

    var dwellJob by remember { mutableStateOf<Job?>(null) }

    val isCurrentTabLatest by rememberUpdatedState(isCurrentTab)

    fun enterContent() {
        dwellJob?.cancel()
        if (isCurrentTabLatest) {
            runCatching { contentEntryFocusRequester.requestFocus() }
            return
        }
        onSelect()
        // contentEntry still points at the previous tab's content until browse re-keys.
        scope.launch {
            withFrameNanos { }
            withFrameNanos { }
            runCatching { contentEntryFocusRequester.requestFocus() }
        }
    }

    val textColor = when {

        highlighted -> FinStreamColors.TextPrimary

        else -> FinStreamColors.NavIconInactive

    }



    val shapeModifier = Modifier

        .padding(horizontal = 4.dp * navScale, vertical = 4.dp * navScale)

        .clip(RoundedCornerShape(20.dp * navScale))

        .background(

            if (highlighted) FinStreamColors.NavTabFocusBackground else Color.Transparent,

        )



    Box(

        modifier = shapeModifier.then(

                Modifier

                    .focusRequester(focusRequester)

                    .focusProperties {

                        canFocus = topNavOwnsFocus

                        up = FocusRequester.Cancel

                        down = contentEntryFocusRequester

                        left = leftFocusRequester ?: FocusRequester.Cancel

                        right = rightFocusRequester ?: FocusRequester.Cancel

                    }

                    .onPreviewKeyEvent { event ->

                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                        when (event.key) {

                            // Hard-seal Up so spatial search cannot land on Profile overlay.
                            Key.DirectionUp -> true

                            Key.DirectionLeft -> {
                                val target = leftFocusRequester ?: return@onPreviewKeyEvent true
                                runCatching { target.requestFocus() }
                                true
                            }

                            Key.DirectionRight -> {
                                val target = rightFocusRequester ?: return@onPreviewKeyEvent true
                                runCatching { target.requestFocus() }
                                true
                            }

                            else -> false

                        }

                    }

                    .onKeyEvent { event ->

                        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false

                        when (event.key) {

                            Key.DirectionDown -> {

                                enterContent()

                                true

                            }

                            Key.DirectionUp -> true

                            else -> false

                        }

                    }

                    .focusableClickable(

                        onClick = { enterContent() },

                        interactionSource = interactionSource,

                        onFocusChanged = { focused ->
                            onFocusChanged(focused)
                            dwellJob?.cancel()
                            dwellJob = if (focused && !isCurrentTabLatest) {
                                scope.launch {
                                    delay(TAB_SELECT_DWELL_MS)
                                    onSelect()
                                }
                            } else {
                                null
                            }
                        },

                    )

        ).padding(horizontal = 16.dp * navScale, vertical = 6.dp * navScale),

    ) {

        Text(

            text = label,

            color = textColor,

            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,

            fontSize = (15 * navScale).sp,

        )

    }

}



@OptIn(ExperimentalTvMaterial3Api::class)

@Composable

private fun TopNavIconButton(

    focusRequester: FocusRequester,

    contentEntryFocusRequester: FocusRequester,

    leftFocusRequester: FocusRequester?,

    rightFocusRequester: FocusRequester?,

    isActive: Boolean = false,

    allowFocus: Boolean = true,

    onClick: () -> Unit,

    onEnterContent: () -> Unit = {},

    navScale: Float,

    onFocusChanged: (Boolean) -> Unit = {},

    content: @Composable (Color) -> Unit,

) {

    val interactionSource = remember { MutableInteractionSource() }

    val isFocused by interactionSource.collectIsFocusedAsState()

    val highlighted = isFocused || isActive

    fun openAndEnter() {
        val alreadyOpen = isActive
        onClick()
        onEnterContent()
        // When Search is not open yet contentEntry still targets browse; the host focuses the
        // keyboard once the Search screen is composed.
        if (alreadyOpen) runCatching { contentEntryFocusRequester.requestFocus() }
    }

    val iconColor = when {

        highlighted -> FinStreamColors.TextPrimary

        else -> FinStreamColors.NavIconInactive

    }



    Box(

        modifier = Modifier

            .size(40.dp * navScale)

            .clip(RoundedCornerShape(20.dp * navScale))

            .background(

                if (highlighted) FinStreamColors.NavTabFocusBackground else Color.Transparent,

            )

            .then(

                    Modifier

                        .focusRequester(focusRequester)

                        .focusProperties {

                            canFocus = allowFocus

                            up = FocusRequester.Cancel

                            down = contentEntryFocusRequester

                            left = leftFocusRequester ?: FocusRequester.Cancel

                            right = rightFocusRequester ?: FocusRequester.Cancel

                        }

                        .onKeyEvent { event ->

                            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false

                            when (event.key) {

                                Key.DirectionDown -> {
                                    openAndEnter()
                                    true
                                }

                                Key.DirectionLeft -> {
                                    val target = leftFocusRequester ?: return@onKeyEvent false
                                    runCatching { target.requestFocus() }.getOrDefault(false)
                                }

                                Key.DirectionRight -> {
                                    val target = rightFocusRequester ?: return@onKeyEvent false
                                    runCatching { target.requestFocus() }.getOrDefault(false)
                                }

                                Key.DirectionUp -> true

                                else -> false

                            }

                        }

                        .focusableClickable(

                            onClick = { openAndEnter() },

                            interactionSource = interactionSource,

                            onFocusChanged = onFocusChanged,

                        )

            ),

        contentAlignment = Alignment.Center,

    ) {

        content(iconColor)

    }

}



@OptIn(ExperimentalTvMaterial3Api::class)

@Composable

private fun TopNavProfile(

    session: ServerSession?,

    profileImageUrl: String?,

    focusRequester: FocusRequester,

    contentEntryFocusRequester: FocusRequester,

    settingsFocusRequester: FocusRequester,

    helpFocusRequester: FocusRequester,

    exitFocusRequester: FocusRequester,

    rightFocusRequester: FocusRequester?,

    isProfileMenuVisible: Boolean,

    topNavOwnsFocus: Boolean = false,

    onClick: () -> Unit,

    onNavigateToSearch: (() -> Boolean)? = null,

    onFocusChanged: (Boolean) -> Unit = {},

    onSwitchProfileScreen: () -> Unit,

    onSettings: () -> Unit,

    onGetHelp: () -> Unit,

    onExit: () -> Unit,

    canAccessSettings: Boolean,

    navScale: Float,

    modifier: Modifier = Modifier,

) {

    val profileName = session?.user?.name.orEmpty()

    val interactionSource = remember { MutableInteractionSource() }

    val isHeaderFocused by interactionSource.collectIsFocusedAsState()

    // Menu body targets — never dump Down to browse content while Profile is focused.
    val menuDownFocusTarget = when {
        canAccessSettings -> settingsFocusRequester
        else -> helpFocusRequester
    }

    val downFocusTarget = when {
        isProfileMenuVisible -> menuDownFocusTarget
        else -> FocusRequester.Cancel
    }

    var pendingDownIntoMenu by remember { mutableStateOf(false) }

    LaunchedEffect(isProfileMenuVisible) {
        if (!isProfileMenuVisible || !pendingDownIntoMenu) return@LaunchedEffect
        pendingDownIntoMenu = false
        withFrameNanos { }
        runCatching { menuDownFocusTarget.requestFocus() }
    }



    Box(

        modifier = modifier

            .wrapContentWidth(Alignment.Start)

            .padding(end = 12.dp * navScale),

    ) {

        Column(

            modifier = Modifier

                .wrapContentWidth(Alignment.Start)

                .then(

                    if (isProfileMenuVisible) {

                        Modifier

                            .width(profileMenuPanelWidth(navScale))

                            .padding(bottom = 8.dp * navScale)

                    } else {

                        Modifier

                    },

                ),

        ) {

            val menuRowInset = if (isProfileMenuVisible) profileMenuRowInset(navScale) else 0.dp
            val rowInnerVerticalPadding =
                if (isProfileMenuVisible) profileMenuRowInnerVerticalPadding(navScale) else 0.dp
            val rowWidth = if (isProfileMenuVisible) {
                profileMenuPanelWidth(navScale)
            } else {
                (32.dp + 20.dp) * navScale
            }
            val pillShape = RoundedCornerShape(if (isProfileMenuVisible) 8.dp * navScale else 0.dp)
            val nameFontSize = (13 * navScale).sp
            val subtitleFontSize = (11 * navScale).sp
            Row(
                modifier = Modifier
                    .width(rowWidth)
                    .padding(
                        horizontal = menuRowInset,
                        vertical = if (isProfileMenuVisible) 2.dp * navScale else 0.dp,
                    )
                    .heightIn(min = if (isProfileMenuVisible) profileMenuHeaderRowHeight(navScale) else 0.dp)
                    .clip(pillShape)
                    .background(
                        if (isProfileMenuVisible && isHeaderFocused) {
                            FinStreamColors.NavTabFocusBackground
                        } else {
                            Color.Transparent
                        },
                    )
                    .focusRequester(focusRequester)
                    .focusProperties {
                        canFocus = isProfileMenuVisible || topNavOwnsFocus
                        up = FocusRequester.Cancel
                        left = FocusRequester.Cancel
                        down = downFocusTarget
                        right = rightFocusRequester ?: FocusRequester.Cancel
                    }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                        when (event.key) {
                            Key.DirectionDown -> {
                                if (!isProfileMenuVisible) {
                                    // Open menu then land on first row — never leave bar to content.
                                    pendingDownIntoMenu = true
                                    onClick()
                                } else {
                                    runCatching { downFocusTarget.requestFocus() }
                                }
                                true
                            }
                            Key.DirectionRight -> {
                                if (onNavigateToSearch != null) {
                                    return@onKeyEvent onNavigateToSearch()
                                }
                                val target = rightFocusRequester ?: return@onKeyEvent false
                                runCatching { target.requestFocus() }.getOrDefault(false)
                            }
                            Key.DirectionUp -> true
                            else -> false
                        }
                    }
                    .focusableClickable(
                        onClick = {
                            if (isProfileMenuVisible) {
                                onSwitchProfileScreen()
                            } else {
                                onClick()
                            }
                        },
                        interactionSource = interactionSource,
                        onFocusChanged = onFocusChanged,
                    )
                    .padding(
                        horizontal = if (isProfileMenuVisible) 12.dp * navScale else 0.dp,
                        vertical = rowInnerVerticalPadding,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    if (isProfileMenuVisible) 12.dp * navScale else 0.dp,
                ),
            ) {
                FinStreamProfileAvatar(
                    size = if (isProfileMenuVisible) {
                        profileMenuRowIconSize(navScale)
                    } else {
                        32.dp * navScale
                    },
                    imageUrl = profileImageUrl,
                    name = profileName,
                    cornerRadius = 4.dp * navScale,
                    showFocusBorder = isHeaderFocused && !isProfileMenuVisible,
                    focusBorderWidth = 2.dp * navScale,
                    focusBorderPadding = 2.dp * navScale,
                    initialFontSize = (if (isProfileMenuVisible) 12 else 14).times(navScale).sp,
                    contentDescription = profileName,
                )
                if (isProfileMenuVisible) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profileName,
                            color = FinStreamColors.TextPrimary,
                            fontSize = nameFontSize,
                            lineHeight = nameFontSize * 1.2f,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = S(Strings.StringKey.SWITCH_PROFILE),
                            color = if (isHeaderFocused) {
                                FinStreamColors.TextPrimary
                            } else {
                                FinStreamColors.TextSecondary
                            },
                            fontSize = subtitleFontSize,
                            lineHeight = subtitleFontSize * 1.2f,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = FinStreamColors.TextPrimary,
                        modifier = Modifier
                            .size(20.dp * navScale)
                            .padding(start = 2.dp * navScale),
                    )
                }
            }

            if (isProfileMenuVisible) {

                ProfileMenuExpandedItems(

                    visible = true,

                    modifier = Modifier.fillMaxWidth(),

                    profileFocusRequester = focusRequester,

                    settingsFocusRequester = settingsFocusRequester,

                    helpFocusRequester = helpFocusRequester,

                    exitFocusRequester = exitFocusRequester,

                    onSettings = onSettings,

                    onGetHelp = onGetHelp,

                    onExit = onExit,

                    showSettings = canAccessSettings,

                    animate = false,

                    fillWidth = true,

                    navScale = navScale,

                )

            }

        }

    }

}

