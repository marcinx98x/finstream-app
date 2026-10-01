package com.finstream.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

@Composable
fun FinStreamTvEpisodeRow(
    title: String,
    overview: String?,
    runtimeLabel: String?,
    imageUrl: String?,
    progress: Float?,
    watched: Boolean = false,
    onClick: () -> Unit,
    onToggleWatched: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = FinStreamDimens.NavContentPadding,
    focusRequester: FocusRequester? = null,
    watchedFocusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    onMoveUp: (() -> Boolean)? = null,
    /** Fixed lead slot keeps focused chrome while content rotates under it. */
    isLeadSlot: Boolean = false,
    /** When false, row is display-only (tail under a fixed lead focus). */
    focusEnabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val showFocusedChrome = focusEnabled && (isFocused || isLeadSlot)
    val shape = RoundedCornerShape(FinStreamDimens.TileCorner)
    val thumbnailHeight = FinStreamDimens.PosterHeightWide
    val thumbnailScale by animateFloatAsState(
        targetValue = if (showFocusedChrome) 1.02f else 1f,
        label = "episodeThumbnailScale",
    )
    val watchedFocus = watchedFocusRequester ?: remember { FocusRequester() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 8.dp)
            .then(if (focusRequester != null && focusEnabled) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusEnabled) {
                    Modifier.focusProperties {
                        focusPropertiesBlock?.invoke(this)
                        if (onToggleWatched != null) {
                            right = watchedFocus
                        }
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (focusEnabled && onMoveUp != null) {
                    Modifier.onKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                            onMoveUp()
                        } else {
                            false
                        }
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (focusEnabled) {
                    Modifier.focusableClickable(
                        onClick = onClick,
                        interactionSource = interactionSource,
                        onFocusChanged = onFocusChanged,
                    )
                } else {
                    Modifier
                },
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Spacer(modifier = Modifier.width(36.dp))

        Box(
            modifier = Modifier
                .scale(thumbnailScale)
                .width(FinStreamDimens.PosterWidthWide)
                .height(thumbnailHeight)
                .then(
                    if (showFocusedChrome) {
                        Modifier.border(2.dp, FinStreamColors.TextPrimary, shape)
                    } else {
                        Modifier
                    },
                )
                .clip(shape)
                .background(FinStreamColors.SurfaceElevated),
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (watched) {
                PosterPlaybackIndicator(progress = 0.99f)
            } else {
                PosterPlaybackIndicator(progress = progress)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp)
                .height(thumbnailHeight),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = FinStreamColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!runtimeLabel.isNullOrBlank()) {
                Text(
                    text = runtimeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = FinStreamColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (!overview.isNullOrBlank()) {
                Text(
                    text = overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = FinStreamColors.TextSecondary,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }

        if (onToggleWatched != null) {
            val watchedInteraction = remember { MutableInteractionSource() }
            val watchedFocused by watchedInteraction.collectIsFocusedAsState()
            Box(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(FinStreamDimens.DetailHeroRatingHitTarget)
                    .then(if (focusEnabled) Modifier.focusRequester(watchedFocus) else Modifier)
                    .then(
                        if (focusEnabled && focusRequester != null) {
                            Modifier.focusProperties {
                                left = focusRequester
                            }
                        } else {
                            Modifier
                        },
                    )
                    .then(
                        if (focusEnabled) {
                            Modifier.focusableClickable(
                                onClick = onToggleWatched,
                                interactionSource = watchedInteraction,
                            )
                        } else {
                            Modifier.clickable(onClick = onToggleWatched)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                FinStreamButtonIconContent(
                    icon = if (watched) FinStreamButtonIcon.EyeOff else FinStreamButtonIcon.Eye,
                    tint = FinStreamColors.TextPrimary.copy(
                        alpha = if (watchedFocused || watched) 1f else 0.65f,
                    ),
                    size = FinStreamDimens.DetailHeroRatingIconSize,
                )
            }
        }
    }
}
