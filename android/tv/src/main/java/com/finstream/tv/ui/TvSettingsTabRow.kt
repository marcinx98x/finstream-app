package com.finstream.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

enum class TvSettingsTab {
    Server,
    Playback,
    Update,
}

class TvSettingsTabFocusTargets(
    val serverTab: FocusRequester = FocusRequester(),
    val playbackTab: FocusRequester = FocusRequester(),
    val updateTab: FocusRequester = FocusRequester(),
) {
    fun tabFor(tab: TvSettingsTab): FocusRequester = when (tab) {
        TvSettingsTab.Server -> serverTab
        TvSettingsTab.Playback -> playbackTab
        TvSettingsTab.Update -> updateTab
    }
}

@Composable
fun TvSettingsTabRow(
    selectedTab: TvSettingsTab,
    onTabSelected: (TvSettingsTab) -> Unit,
    tabFocusTargets: TvSettingsTabFocusTargets,
    contentEntryFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier) {
        SettingsTab(
            label = S(Strings.StringKey.SETTINGS_TAB_SERVER),
            selected = selectedTab == TvSettingsTab.Server,
            focusRequester = tabFocusTargets.serverTab,
            contentEntryFocusRequester = contentEntryFocusRequester,
            leftFocusRequester = null,
            rightFocusRequester = tabFocusTargets.playbackTab,
            onSelected = { onTabSelected(TvSettingsTab.Server) },
        )
        SettingsTab(
            label = S(Strings.StringKey.PLAYBACK_SETTINGS),
            selected = selectedTab == TvSettingsTab.Playback,
            focusRequester = tabFocusTargets.playbackTab,
            contentEntryFocusRequester = contentEntryFocusRequester,
            leftFocusRequester = tabFocusTargets.serverTab,
            rightFocusRequester = tabFocusTargets.updateTab,
            onSelected = { onTabSelected(TvSettingsTab.Playback) },
        )
        SettingsTab(
            label = S(Strings.StringKey.SETTINGS_TAB_UPDATE),
            selected = selectedTab == TvSettingsTab.Update,
            focusRequester = tabFocusTargets.updateTab,
            contentEntryFocusRequester = contentEntryFocusRequester,
            leftFocusRequester = tabFocusTargets.playbackTab,
            rightFocusRequester = null,
            onSelected = { onTabSelected(TvSettingsTab.Update) },
        )
    }
}

@Composable
private fun SettingsTab(
    label: String,
    selected: Boolean,
    focusRequester: FocusRequester,
    contentEntryFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester?,
    rightFocusRequester: FocusRequester?,
    onSelected: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val textColor = when {
        selected || isFocused -> FinStreamColors.TextPrimary
        else -> FinStreamColors.NavIconInactive
    }

    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected || isFocused) FinStreamColors.NavTabSelectedBackground else Color.Transparent,
            )
            .focusRequester(focusRequester)
            .focusProperties {
                down = contentEntryFocusRequester
                left = leftFocusRequester ?: FocusRequester.Default
                right = rightFocusRequester ?: FocusRequester.Default
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionDown) return@onKeyEvent false
                runCatching { contentEntryFocusRequester.requestFocus() }
                true
            }
            .focusableClickable(
                onClick = onSelected,
                interactionSource = interactionSource,
                onFocusChanged = { focused ->
                    if (focused) onSelected()
                },
            )
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 13.sp,
        )
    }
}
