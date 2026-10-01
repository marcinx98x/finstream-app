package com.finstream.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.designsystem.components.TilePosterLogoOverlay
import com.finstream.designsystem.components.TileTitleLogoSize
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.components.rememberTvFocusState
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

@Composable
fun FinStreamTvSearchResultTile(
    hero: FocusedBrowseHero,
    imageUrl: String?,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val focusState = rememberTvFocusState()
    val isFocused = focusState.isFocused

    BrowseBackdropOnFocus(
        isFocused = isFocused,
        hero = hero,
    )

    val scale by animateFloatAsState(
        targetValue = if (isFocused) FinStreamDimens.PosterFocusScale else 1f,
        label = "searchResultScale",
    )

    Box(
        modifier = modifier
            .width(FinStreamDimens.PosterWidthWide)
            .height(FinStreamDimens.PosterHeightWide)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
            .then(
                if (isFocused) {
                    Modifier.border(
                        2.dp,
                        FinStreamColors.TextPrimary,
                        RoundedCornerShape(FinStreamDimens.TileCorner),
                    )
                } else {
                    Modifier
                },
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (focusPropertiesBlock != null) Modifier.focusProperties(focusPropertiesBlock) else Modifier)
            .focusableClickable(
                onClick = onClick,
                interactionSource = focusState.interactionSource,
                onFocusChanged = { focused ->
                    focusState.isFocused = focused
                    onFocusChanged?.invoke(focused)
                },
            ),
    ) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FinStreamColors.SurfaceElevated),
            )
        }

        if (hero.logoUrl != null) {
            TilePosterLogoOverlay(
                title = hero.title,
                logoUrl = hero.logoUrl,
                size = TileTitleLogoSize.Compact,
                showTextFallback = false,
            )
        }

        PosterPlaybackIndicator(progress = progress)
    }
}
