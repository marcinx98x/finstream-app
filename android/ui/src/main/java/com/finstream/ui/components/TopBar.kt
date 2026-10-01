package com.finstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.finstream.designsystem.components.FinStreamDownloadIcon
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

@Composable
fun MobileProfileTopBar(
    sectionTitle: String = S(Strings.StringKey.HOME),
    useLargeTiles: Boolean = false,
    showDownloads: Boolean = true,
    onDownloadsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val sidePad = if (useLargeTiles) FinStreamDimens.TabletSidePadding else FinStreamDimens.ScreenPadding
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(FinStreamColors.Background)
            .padding(horizontal = sidePad, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = sectionTitle,
            color = FinStreamColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = if (useLargeTiles) 22.sp else 20.sp,
        )
        Spacer(modifier = Modifier.weight(1f))
        if (showDownloads) {
            IconButton(onClick = onDownloadsClick) {
                FinStreamDownloadIcon(
                    size = 24.dp,
                    tint = FinStreamColors.TextPrimary,
                )
            }
        }
    }
}

@Composable
fun MobileBrowseTopBar(
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(FinStreamColors.Background)
            .padding(horizontal = FinStreamDimens.ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = S(Strings.StringKey.APP_NAME),
            style = MaterialTheme.typography.titleLarge,
            color = FinStreamColors.Accent,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSearchClick) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = S(Strings.StringKey.SEARCH),
                tint = FinStreamColors.TextPrimary,
            )
        }
    }
}

@Composable
fun FinStreamTopBar(
    onSearchClick: () -> Unit,
    onMyListClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(FinStreamColors.OverlayDark, Color.Transparent),
                ),
            )
            .padding(horizontal = FinStreamDimens.ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = S(Strings.StringKey.APP_NAME),
            style = MaterialTheme.typography.titleLarge,
            color = FinStreamColors.Accent,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = S(Strings.StringKey.MY_LIST),
            style = MaterialTheme.typography.bodyMedium,
            color = FinStreamColors.TextPrimary,
            modifier = Modifier
                .padding(end = 8.dp)
                .clickable(onClick = onMyListClick),
        )
        IconButton(onClick = onSearchClick) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = S(Strings.StringKey.SEARCH),
                tint = FinStreamColors.TextPrimary,
            )
        }
    }
}
