package com.finstream.tv.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

fun profileMenuPanelWidth(navScale: Float = 1f): Dp = 240.dp * navScale

fun profileMenuRowInset(navScale: Float = 1f): Dp = 4.dp * navScale

fun profileMenuRowIconSize(navScale: Float = 1f): Dp = 22.dp * navScale

fun profileMenuRowInnerVerticalPadding(navScale: Float = 1f): Dp = 8.dp * navScale

fun profileMenuRowPillHeight(navScale: Float = 1f): Dp =
    profileMenuRowInnerVerticalPadding(navScale) * 2 + profileMenuRowIconSize(navScale)

fun profileMenuTextRowTotalHeight(navScale: Float = 1f): Dp =
    profileMenuRowPillHeight(navScale) + 4.dp * navScale

private const val HEADER_NAME_FONT_SP = 13f
private const val HEADER_SUBTITLE_FONT_SP = 11f
private const val HEADER_LINE_HEIGHT_MULTIPLIER = 1.2f

fun profileMenuHeaderRowHeight(navScale: Float = 1f): Dp {
    val verticalPadding = profileMenuRowInnerVerticalPadding(navScale)
    val avatar = profileMenuRowIconSize(navScale)
    val textStack = (
        HEADER_NAME_FONT_SP * HEADER_LINE_HEIGHT_MULTIPLIER +
            HEADER_SUBTITLE_FONT_SP * HEADER_LINE_HEIGHT_MULTIPLIER +
            2f
        ).dp * navScale
    return verticalPadding * 2 + maxOf(avatar, textStack)
}

private fun profileMenuFocusBackground(isFocused: Boolean): Color =
    if (isFocused) FinStreamColors.NavTabFocusBackground else Color.Transparent

@Composable
fun ProfileMenuTextRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (androidx.compose.ui.focus.FocusProperties.() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    keyEventModifier: Modifier = Modifier,
    selected: Boolean = false,
    navScale: Float = 1f,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val pillShape = RoundedCornerShape(8.dp * navScale)
    val menuRowInset = profileMenuRowInset(navScale)
    val rowInnerVerticalPadding = profileMenuRowInnerVerticalPadding(navScale)
    val rowPillHeight = profileMenuRowPillHeight(navScale)

    val textColor = when {
        isFocused -> FinStreamColors.TextPrimary
        selected -> FinStreamColors.TextPrimary
        else -> FinStreamColors.TextSecondary
    }
    val fontWeight = when {
        isFocused || selected -> FontWeight.Bold
        else -> FontWeight.Normal
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = menuRowInset, vertical = 2.dp * navScale)
            .height(rowPillHeight)
            .clip(pillShape)
            .background(profileMenuFocusBackground(isFocused))
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .then(keyEventModifier)
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
                onFocusChanged = onFocusChanged,
            )
            .padding(horizontal = 12.dp * navScale, vertical = rowInnerVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = (15 * navScale).sp,
            fontWeight = fontWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ProfileMenuHeaderRow(
    name: String,
    imageUrl: String?,
    avatarSize: Dp,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    downFocusRequester: FocusRequester,
    rightFocusRequester: FocusRequester? = null,
    onNavigateRight: (() -> Boolean)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onFocusChanged: ((Boolean) -> Unit)? = null,
    showFocusBorderOnAvatar: Boolean = false,
    navScale: Float = 1f,
    suppressActivate: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val pillShape = RoundedCornerShape(8.dp * navScale)
    val activateClick = {
        if (!suppressActivate) {
            onClick()
        }
    }

    val nameFontSize = (13 * navScale).sp
    val subtitleFontSize = (11 * navScale).sp
    val menuRowInset = profileMenuRowInset(navScale)
    val rowInnerVerticalPadding = profileMenuRowInnerVerticalPadding(navScale)
    val rowPillHeight = profileMenuHeaderRowHeight(navScale)
    val rowAvatarSize = profileMenuRowIconSize(navScale)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = menuRowInset, vertical = 2.dp * navScale)
            .heightIn(min = rowPillHeight)
            .clip(pillShape)
            .background(profileMenuFocusBackground(isFocused))
            .focusRequester(focusRequester)
            .focusProperties {
                left = FocusRequester.Cancel
                up = FocusRequester.Cancel
                down = downFocusRequester
                right = rightFocusRequester ?: FocusRequester.Cancel
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionRight -> {
                        if (onNavigateRight != null) {
                            return@onKeyEvent onNavigateRight()
                        }
                        val target = rightFocusRequester ?: return@onKeyEvent false
                        runCatching { target.requestFocus() }.getOrDefault(false)
                    }
                    Key.DirectionDown -> {
                        runCatching { downFocusRequester.requestFocus() }.getOrDefault(false)
                    }
                    Key.DirectionUp -> true
                    else -> false
                }
            }
            .focusableClickable(
                onClick = activateClick,
                interactionSource = interactionSource,
                onFocusChanged = onFocusChanged,
            )
            .padding(horizontal = 12.dp * navScale, vertical = rowInnerVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp * navScale),
    ) {
        FinStreamProfileAvatar(
            size = rowAvatarSize,
            imageUrl = imageUrl,
            name = name,
            cornerRadius = 4.dp * navScale,
            showFocusBorder = showFocusBorderOnAvatar && isFocused,
            focusBorderWidth = 2.dp * navScale,
            focusBorderPadding = 2.dp * navScale,
            initialFontSize = (12 * navScale).sp,
            contentDescription = name,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = FinStreamColors.TextPrimary,
                fontSize = nameFontSize,
                lineHeight = nameFontSize * 1.2f,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = S(Strings.StringKey.SWITCH_PROFILE),
                color = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
                fontSize = subtitleFontSize,
                lineHeight = subtitleFontSize * 1.2f,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ProfileMenuExpandedItems(
    visible: Boolean,
    profileFocusRequester: FocusRequester,
    settingsFocusRequester: FocusRequester,
    helpFocusRequester: FocusRequester,
    exitFocusRequester: FocusRequester,
    onSettings: () -> Unit,
    onGetHelp: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    fillWidth: Boolean = false,
    showSettings: Boolean = true,
    navScale: Float = 1f,
) {
    val rowFillWidth = fillWidth
    val helpUpFocusRequester = if (showSettings) settingsFocusRequester else profileFocusRequester
    val items = @Composable {
        Column(modifier = modifier) {
            if (showSettings) {
                ProfileMenuIconRow(
                    text = S(Strings.StringKey.SETTINGS),
                    icon = Icons.Default.Settings,
                    onClick = onSettings,
                    focusRequester = settingsFocusRequester,
                    upFocusRequester = profileFocusRequester,
                    downFocusRequester = helpFocusRequester,
                    fillWidth = rowFillWidth,
                    navScale = navScale,
                )
            }
            ProfileMenuIconRow(
                text = S(Strings.StringKey.GET_HELP),
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                onClick = onGetHelp,
                focusRequester = helpFocusRequester,
                upFocusRequester = helpUpFocusRequester,
                downFocusRequester = exitFocusRequester,
                fillWidth = rowFillWidth,
                navScale = navScale,
            )
            ProfileMenuIconRow(
                text = S(Strings.StringKey.EXIT_APP),
                icon = Icons.AutoMirrored.Filled.Logout,
                onClick = onExit,
                focusRequester = exitFocusRequester,
                upFocusRequester = helpFocusRequester,
                downFocusRequester = FocusRequester.Cancel,
                fillWidth = rowFillWidth,
                navScale = navScale,
            )
        }
    }

    if (!animate) {
        if (visible) {
            items()
        }
    } else {
        AnimatedVisibility(
            visible = visible,
            modifier = modifier,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            items()
        }
    }
}

@Composable
fun ProfileMenuIconRow(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester,
    fillWidth: Boolean = false,
    navScale: Float = 1f,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val pillShape = RoundedCornerShape(8.dp * navScale)
    val menuRowInset = profileMenuRowInset(navScale)
    val rowInnerVerticalPadding = profileMenuRowInnerVerticalPadding(navScale)
    val rowPillHeight = profileMenuRowPillHeight(navScale)

    Row(
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .padding(horizontal = menuRowInset, vertical = 2.dp * navScale)
            .height(rowPillHeight)
            .clip(pillShape)
            .background(profileMenuFocusBackground(isFocused))
            .focusRequester(focusRequester)
            .focusProperties {
                up = upFocusRequester
                down = downFocusRequester
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            }
            .focusableClickable(onClick = onClick, interactionSource = interactionSource)
            .padding(horizontal = 12.dp * navScale, vertical = rowInnerVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp * navScale),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
            modifier = Modifier.size(profileMenuRowIconSize(navScale)),
        )
        Text(
            text = text,
            color = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
            fontSize = (15 * navScale).sp,
            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
