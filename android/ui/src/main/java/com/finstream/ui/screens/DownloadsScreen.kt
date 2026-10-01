package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.android.core.download.DownloadEntry
import com.finstream.android.core.download.DownloadStatus
import com.finstream.android.core.viewmodel.DownloadsViewModel
import com.finstream.designsystem.components.FinStreamDownloadIcon
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import org.koin.androidx.compose.koinViewModel

@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    onPlay: (itemId: String, startTicks: Long) -> Unit,
    viewModel: DownloadsViewModel = koinViewModel(),
) {
    val entries by viewModel.entries.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = S(Strings.StringKey.BACK),
                    tint = FinStreamColors.TextPrimary,
                )
            }
            Text(
                text = S(Strings.StringKey.DOWNLOADS),
                style = MaterialTheme.typography.titleLarge,
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(FinStreamDimens.ScreenPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FinStreamDownloadIcon(
                        size = 48.dp,
                        tint = FinStreamColors.TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = S(Strings.StringKey.DOWNLOADS_SUBTITLE),
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinStreamColors.TextSecondary,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = FinStreamDimens.ScreenPadding,
                    vertical = 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(entries, key = { it.itemId }) { entry ->
                    DownloadListRow(
                        entry = entry,
                        posterUri = viewModel.posterUri(entry),
                        statusLabel = viewModel.statusLabel(entry),
                        onClick = {
                            when (entry.status) {
                                DownloadStatus.Done -> onPlay(entry.itemId, 0L)
                                DownloadStatus.Failed, DownloadStatus.Cancelled ->
                                    viewModel.retry(entry.itemId)
                                else -> Unit
                            }
                        },
                        onDelete = { viewModel.remove(entry.itemId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadListRow(
    entry: DownloadEntry,
    posterUri: String?,
    statusLabel: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FinStreamColors.SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 72.dp, height = 108.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(FinStreamColors.Background),
            contentAlignment = Alignment.Center,
        ) {
            if (posterUri != null) {
                AsyncImage(
                    model = posterUri,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                FinStreamDownloadIcon(
                    size = 24.dp,
                    tint = FinStreamColors.TextSecondary,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge,
                color = FinStreamColors.TextPrimary,
                maxLines = 2,
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodySmall,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (entry.status == DownloadStatus.Downloading) {
                LinearProgressIndicator(
                    progress = { entry.progressPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    color = FinStreamColors.Accent,
                    trackColor = FinStreamColors.Background,
                )
            }
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = S(Strings.StringKey.REMOVE_PROFILE_CONFIRM),
                tint = FinStreamColors.TextSecondary,
            )
        }
    }
}
