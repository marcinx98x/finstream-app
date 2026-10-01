package com.finstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.presentation.BrowseSection

enum class HomeShortcut {
    Home,
    Series,
    Movies,
    NewAndHot,
    Categories,
}

fun HomeShortcut.toBrowseSection(): BrowseSection = when (this) {
    HomeShortcut.Home, HomeShortcut.Categories -> BrowseSection.Home
    HomeShortcut.Series -> BrowseSection.Series
    HomeShortcut.Movies -> BrowseSection.Movies
    HomeShortcut.NewAndHot -> BrowseSection.Home
}

@Composable
fun MobileHomeShortcutChips(
    selected: HomeShortcut,
    onSelected: (HomeShortcut) -> Unit,
    modifier: Modifier = Modifier,
    useLargeTiles: Boolean = false,
) {
    val scrollState = rememberScrollState()
    val verticalPad = if (useLargeTiles) 10.dp else 8.dp
    val chipPadH = if (useLargeTiles) 18.dp else 14.dp
    val chipPadV = if (useLargeTiles) 10.dp else 8.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(
                horizontal = if (useLargeTiles) FinStreamDimens.TabletSidePadding else FinStreamDimens.ScreenPadding,
                vertical = verticalPad,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeShortcutChip(
            label = S(Strings.StringKey.SERIES),
            selected = selected == HomeShortcut.Series,
            onClick = { onSelected(HomeShortcut.Series) },
            padH = chipPadH,
            padV = chipPadV,
        )
        HomeShortcutChip(
            label = S(Strings.StringKey.MOVIES),
            selected = selected == HomeShortcut.Movies,
            onClick = { onSelected(HomeShortcut.Movies) },
            padH = chipPadH,
            padV = chipPadV,
        )
        HomeShortcutChip(
            label = S(Strings.StringKey.NEW_AND_HOT),
            selected = selected == HomeShortcut.NewAndHot,
            onClick = { onSelected(HomeShortcut.NewAndHot) },
            padH = chipPadH,
            padV = chipPadV,
        )
        HomeShortcutChip(
            label = S(Strings.StringKey.CATEGORIES),
            selected = false,
            onClick = { onSelected(HomeShortcut.Categories) },
            padH = chipPadH,
            padV = chipPadV,
            showChevron = true,
        )
    }
}

@Composable
private fun HomeShortcutChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    padH: androidx.compose.ui.unit.Dp,
    padV: androidx.compose.ui.unit.Dp,
    showChevron: Boolean = false,
) {
    val shape = RoundedCornerShape(50)
    val borderColor = if (selected) {
        FinStreamColors.TextPrimary
    } else {
        FinStreamColors.TextSecondary.copy(alpha = 0.55f)
    }
    val background = if (selected) {
        FinStreamColors.TextPrimary.copy(alpha = 0.18f)
    } else {
        Color.Black.copy(alpha = 0.35f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = padH, vertical = padV),
    ) {
        Text(
            text = label,
            color = FinStreamColors.TextPrimary,
        )
        if (showChevron) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = FinStreamColors.TextPrimary,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}
