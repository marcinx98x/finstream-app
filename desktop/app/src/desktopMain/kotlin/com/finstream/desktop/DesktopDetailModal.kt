package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.FinStreamDetailHeader
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.formatRuntimeHoursMinutes
import com.finstream.shared.model.formatSeasonCountLabel
import com.finstream.shared.model.formatUkAgeRating
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.model.shouldShowResume
import com.finstream.shared.repository.LibraryRepository
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.getKoin

@Composable
fun DesktopDetailModal(
    itemId: String,
    onDismiss: () -> Unit,
    onPlay: (String, Long) -> Unit,
    onCast: (String, Long) -> Unit,
) {
    val libraryRepository = remember { getKoin().get<LibraryRepository>() }
    val scope = rememberCoroutineScope()
    var item by remember { mutableStateOf<MediaItem?>(null) }
    var seasons by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var selectedSeasonId by remember { mutableStateOf<String?>(null) }
    var episodes by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var seasonMenuOpen by remember { mutableStateOf(false) }
    var resolvingPlay by remember { mutableStateOf(false) }

    fun launchPlayable(id: String, startTicks: Long?, deliver: (String, Long) -> Unit) {
        if (resolvingPlay) return
        resolvingPlay = true
        scope.launch {
            runCatching {
                libraryRepository.resolvePlayablePlayback(id, startTicks)
            }.onSuccess { playable ->
                deliver(playable.itemId, playable.startTicks)
            }
            resolvingPlay = false
        }
    }

    LaunchedEffect(itemId) {
        item = libraryRepository.getItem(itemId)
        seasons = emptyList()
        selectedSeasonId = null
        episodes = emptyList()
        val media = item ?: return@LaunchedEffect
        val seriesId = when (media.type) {
            JellyfinItemType.Series -> media.id
            JellyfinItemType.Episode -> media.seriesId
            else -> null
        }
        if (seriesId != null) {
            runCatching {
                val loaded = libraryRepository.getSeasons(seriesId)
                seasons = loaded
                val preferred = when (media.type) {
                    JellyfinItemType.Episode ->
                        loaded.firstOrNull { it.indexNumber == media.parentIndexNumber }
                            ?: loaded.firstOrNull()
                    else -> loaded.firstOrNull()
                }
                selectedSeasonId = preferred?.id
            }
        }
    }

    LaunchedEffect(itemId, selectedSeasonId, seasons) {
        val media = item ?: return@LaunchedEffect
        val seriesId = when (media.type) {
            JellyfinItemType.Series -> media.id
            JellyfinItemType.Episode -> media.seriesId
            else -> null
        } ?: return@LaunchedEffect
        val seasonId = selectedSeasonId ?: return@LaunchedEffect
        episodes = runCatching {
            libraryRepository.getEpisodes(seriesId, seasonId)
        }.getOrDefault(emptyList())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .zIndex(40f),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 980.dp)
                .fillMaxWidth(0.9f)
                .heightIn(max = 760.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(FinStreamColors.Background)
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState()),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                item?.let { media ->
                    val startTicks = media.resumePlaybackTicks()
                    FinStreamDetailHeader(
                        title = media.name,
                        overview = null,
                        backdropUrl = libraryRepository.backdropUrl(media),
                        logoUrl = libraryRepository.logoUrl(media),
                        metadataParts = emptyList(),
                        playLabel = if (media.shouldShowResume()) {
                            S(Strings.StringKey.RESUME)
                        } else {
                            S(Strings.StringKey.PLAY)
                        },
                        playFromStartLabel = S(Strings.StringKey.PLAY_FROM_START),
                        favoriteLabel = if (media.isFavorite) {
                            S(Strings.StringKey.FAVORITE_REMOVE)
                        } else {
                            S(Strings.StringKey.FAVORITE_ADD)
                        },
                        onPlay = {
                            when (media.type) {
                                JellyfinItemType.Series, JellyfinItemType.Season ->
                                    launchPlayable(media.id, startTicks = null, deliver = onPlay)
                                else -> onPlay(media.id, startTicks)
                            }
                        },
                        onPlayFromStart = {
                            when (media.type) {
                                JellyfinItemType.Series, JellyfinItemType.Season ->
                                    launchPlayable(media.id, startTicks = 0L, deliver = onPlay)
                                else -> onPlay(media.id, 0)
                            }
                        },
                        onFavorite = { },
                        contentPaddingStart = FinStreamDimens.ScreenPadding,
                        usePillActionButtons = true,
                        showPlayFromStart = false,
                        isFavorite = media.isFavorite,
                        backdropHeight = 360.dp,
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DesktopCastIconButton(
                            itemId = media.id,
                            startTicks = startTicks,
                            onOpenPicker = { castId, castTicks ->
                                when (media.type) {
                                    JellyfinItemType.Series, JellyfinItemType.Season ->
                                        launchPlayable(castId, startTicks = null, deliver = onCast)
                                    else -> onCast(castId, castTicks)
                                }
                            },
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("✕", color = Color.White)
                        }
                    }
                } ?: CircularProgressIndicator(
                    color = FinStreamColors.Accent,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(48.dp),
                )
            }

            item?.let { media ->
                DetailMetaSection(
                    media = media,
                    seasonCount = seasons.size.takeIf { it > 0 } ?: media.childCount,
                )

                if (seasons.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = S(Strings.StringKey.EPISODES),
                            color = FinStreamColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Box {
                            val selected = seasons.firstOrNull { it.id == selectedSeasonId }
                            Text(
                                text = selected?.name
                                    ?: "${S(Strings.StringKey.SEASON)} ${selected?.indexNumber ?: 1}",
                                color = FinStreamColors.TextPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(FinStreamColors.Surface)
                                    .clickable { seasonMenuOpen = true }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                            DropdownMenu(
                                expanded = seasonMenuOpen,
                                onDismissRequest = { seasonMenuOpen = false },
                            ) {
                                seasons.forEach { season ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                season.name.ifBlank {
                                                    "${S(Strings.StringKey.SEASON)} ${season.indexNumber ?: ""}"
                                                },
                                            )
                                        },
                                        onClick = {
                                            selectedSeasonId = season.id
                                            seasonMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    episodes.forEach { ep ->
                        DesktopEpisodeRow(
                            episode = ep,
                            imageUrl = libraryRepository.thumbUrl(ep)
                                ?: libraryRepository.backdropUrl(ep, height = 240)
                                ?: libraryRepository.posterUrl(ep),
                            onClick = { onPlay(ep.id, ep.resumePlaybackTicks()) },
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailMetaSection(
    media: MediaItem,
    seasonCount: Int?,
) {
    val metaParts = buildList {
        media.productionYear?.let { add(it.toString()) }
        when (media.type) {
            JellyfinItemType.Series -> formatSeasonCountLabel(seasonCount ?: 0)?.let { add(it) }
            JellyfinItemType.Movie, JellyfinItemType.Episode ->
                formatRuntimeHoursMinutes(media.runTimeTicks)?.let { add(it) }
            else -> Unit
        }
        if (media.mediaSources.any { s ->
                s.mediaStreams.any { it.type.equals("Video", true) }
            }
        ) {
            add(S(Strings.StringKey.HD))
        }
        formatUkAgeRating(media.officialRating)?.let { add(it) }
            ?: media.officialRating?.takeIf { it.isNotBlank() }?.let { add(it) }
    }
    val castNames = media.people
        .filter { it.type.equals("Actor", ignoreCase = true) || it.type.isNullOrBlank() }
        .map { it.name }
        .distinct()
        .take(5)
    val genres = media.genres.take(4)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Column(modifier = Modifier.weight(1.35f)) {
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString("  "),
                    color = FinStreamColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
            }
            media.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                Text(
                    text = overview,
                    color = FinStreamColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (castNames.isNotEmpty()) {
                DetailSideLine(
                    label = S(Strings.StringKey.CAST),
                    value = castNames.joinToString(", "),
                )
            }
            if (genres.isNotEmpty()) {
                DetailSideLine(
                    label = S(Strings.StringKey.PICKER_GROUP_GENRES),
                    value = genres.joinToString(", "),
                )
            }
        }
    }
}

@Composable
private fun DetailSideLine(
    label: String,
    value: String,
) {
    Text(
        text = "$label: $value",
        color = FinStreamColors.TextSecondary,
        style = MaterialTheme.typography.bodySmall,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun DesktopEpisodeRow(
    episode: MediaItem,
    imageUrl: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "${episode.indexNumber ?: ""}",
            color = FinStreamColors.TextSecondary,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.width(28.dp),
        )
        AsyncImage(
            model = imageUrl,
            contentDescription = episode.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(140.dp)
                .height(80.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(FinStreamColors.Surface),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = episode.name,
                    color = FinStreamColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                formatRuntimeHoursMinutes(episode.runTimeTicks)?.let { runtime ->
                    Text(
                        text = runtime,
                        color = FinStreamColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
            episode.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = overview,
                    color = FinStreamColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
