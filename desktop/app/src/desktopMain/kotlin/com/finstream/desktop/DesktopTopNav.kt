package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.session.SavedProfile

enum class DesktopTab {
    Home,
    Series,
    Movies,
    NewAndHot,
    MyList,
    Search,
}

internal val DesktopNavHeight = 68.dp
internal val DesktopBrowseInset = 56.dp

@Composable
fun DesktopTopNav(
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
    overlay: Boolean = false,
    onMenuOpenChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val barInteraction = remember { MutableInteractionSource() }
    LaunchedEffect(menuOpen) {
        onMenuOpenChange(menuOpen)
    }
    LaunchedEffect(selectedTab) {
        menuOpen = false
    }

    Box(modifier = modifier.fillMaxWidth().zIndex(10f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(DesktopNavHeight)
                .then(
                    if (overlay) {
                        Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.94f),
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Black.copy(alpha = 0.42f),
                                ),
                            ),
                        )
                    } else {
                        Modifier.background(Color.Black.copy(alpha = 0.96f))
                    },
                )
                .clickable(
                    interactionSource = barInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = S(Strings.StringKey.APP_NAME),
                color = FinStreamColors.Accent,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(end = 28.dp),
            )
            NavLink(S(Strings.StringKey.HOME), selectedTab == DesktopTab.Home) {
                onTabSelected(DesktopTab.Home)
            }
            NavLink(S(Strings.StringKey.SERIES), selectedTab == DesktopTab.Series) {
                onTabSelected(DesktopTab.Series)
            }
            NavLink(S(Strings.StringKey.MOVIES), selectedTab == DesktopTab.Movies) {
                onTabSelected(DesktopTab.Movies)
            }
            NavLink(S(Strings.StringKey.NEW_AND_HOT), selectedTab == DesktopTab.NewAndHot) {
                onTabSelected(DesktopTab.NewAndHot)
            }
            NavLink(S(Strings.StringKey.MY_LIST), selectedTab == DesktopTab.MyList) {
                onTabSelected(DesktopTab.MyList)
            }
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = S(Strings.StringKey.SEARCH),
                tint = FinStreamColors.TextPrimary,
                modifier = Modifier
                    .size(22.dp)
                    .clickable { onTabSelected(DesktopTab.Search) },
            )
            Spacer(Modifier.width(18.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { menuOpen = !menuOpen },
            ) {
                ProfileThumb(
                    name = currentProfileName ?: "?",
                    imageUrl = currentProfileImageUrl,
                    size = 32.dp,
                )
                Text(
                    text = "▾",
                    color = FinStreamColors.TextPrimary,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }

        if (menuOpen) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 56.dp, end = 40.dp)
                    .width(240.dp)
                    .background(FinStreamColors.Surface.copy(alpha = 0.98f), RoundedCornerShape(4.dp))
                    .border(1.dp, FinStreamColors.TextSecondary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                    .padding(vertical = 8.dp)
                    .zIndex(20f),
            ) {
                otherProfiles.forEach { profile ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                menuOpen = false
                                onSwitchProfile(profile)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        ProfileThumb(
                            name = profile.userName,
                            imageUrl = profileImageUrl(profile),
                            size = 28.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(profile.userName, color = FinStreamColors.TextPrimary)
                    }
                }
                MenuRow(S(Strings.StringKey.MANAGE_PROFILES)) {
                    menuOpen = false
                    onManageProfiles()
                }
                MenuRow(S(Strings.StringKey.SETTINGS)) {
                    menuOpen = false
                    onOpenSettings()
                }
                MenuRow(S(Strings.StringKey.SIGN_OUT)) {
                    menuOpen = false
                    onSignOut()
                }
            }
        }
    }
}

@Composable
private fun NavLink(label: String, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier = Modifier
            .padding(end = 16.dp)
            .hoverable(interaction)
            .then(
                if (selected) {
                    Modifier
                        .background(FinStreamColors.Surface, RoundedCornerShape(16.dp))
                        .border(1.dp, FinStreamColors.TextPrimary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = when {
                selected -> FinStreamColors.TextPrimary
                hovered -> FinStreamColors.TextPrimary
                else -> FinStreamColors.TextSecondary
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun MenuRow(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = FinStreamColors.TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
fun ProfileThumb(
    name: String,
    imageUrl: String?,
    size: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(4.dp))
            .background(FinStreamColors.Accent),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = name.take(1).uppercase(),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
