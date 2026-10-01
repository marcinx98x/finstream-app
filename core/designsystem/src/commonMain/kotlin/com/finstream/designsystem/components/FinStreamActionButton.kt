package com.finstream.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

enum class FinStreamButtonVariant {
    Primary,
    Secondary,
    IconCircle,
}

enum class FinStreamButtonIcon {
    Play,
    Pause,
    Info,
    Add,
    Check,
    Back,
    Restart,
    NextEpisode,
    Trailer,
    EpisodesMore,
    ThumbDown,
    ThumbUp,
    ThumbUpDouble,
    Download,
    Share,
    Eye,
    EyeOff,
}

@Composable
fun FinStreamTrailerFilmStripIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    Canvas(modifier = modifier.size(size)) {
        val canvasSize = this.size.width
        val stripWidth = canvasSize * 0.78f
        val stripHeight = canvasSize * 0.42f
        val stripLeft = (canvasSize - stripWidth) / 2f
        val stripTop = (canvasSize - stripHeight) / 2f
        val cornerRadius = stripHeight * 0.14f

        drawRoundRect(
            color = tint,
            topLeft = Offset(stripLeft, stripTop),
            size = Size(stripWidth, stripHeight),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
        )

        val holeSize = stripHeight * 0.18f
        val holeCorner = holeSize * 0.2f
        val holeCount = 4
        val holeSpacing = (stripWidth - holeCount * holeSize) / (holeCount + 1)
        val topHoleY = stripTop - holeSize * 0.55f
        val bottomHoleY = stripTop + stripHeight - holeSize * 0.45f

        repeat(holeCount) { index ->
            val holeX = stripLeft + holeSpacing + index * (holeSize + holeSpacing)
            drawRoundRect(
                color = tint,
                topLeft = Offset(holeX, topHoleY),
                size = Size(holeSize, holeSize),
                cornerRadius = CornerRadius(holeCorner, holeCorner),
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(holeX, bottomHoleY),
                size = Size(holeSize, holeSize),
                cornerRadius = CornerRadius(holeCorner, holeCorner),
            )
        }
    }
}

@Composable
fun FinStreamEpisodesStackIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    Canvas(modifier = modifier.size(size)) {
        val canvasSize = this.size.width
        val cardWidth = canvasSize * 0.52f
        val cardHeight = canvasSize * 0.36f
        val cornerRadius = cardHeight * 0.18f
        val offsetStep = canvasSize * 0.14f

        val baseLeft = (canvasSize - cardWidth - offsetStep * 2f) / 2f
        val baseTop = (canvasSize - cardHeight - offsetStep * 2f) / 2f

        repeat(3) { index ->
            val layer = 2 - index
            val left = baseLeft + offsetStep * layer
            val top = baseTop + offsetStep * layer
            drawRoundRect(
                color = tint,
                topLeft = Offset(left, top),
                size = Size(cardWidth, cardHeight),
                cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            )
        }
    }
}


@Composable
fun FinStreamButtonIconContent(
    icon: FinStreamButtonIcon,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    fontSize: TextUnit? = null,
) {
    if (icon == FinStreamButtonIcon.Pause) {
        FinStreamPauseIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.Play) {
        FinStreamPlayIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.Download) {
        FinStreamDownloadIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.Trailer) {
        FinStreamTrailerFilmStripIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.EpisodesMore) {
        FinStreamEpisodesStackIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.Back) {
        FinStreamPlayerBackIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.Restart) {
        FinStreamPlayerRestartIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.NextEpisode) {
        FinStreamPlayerNextEpisodeIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.ThumbDown) {
        FinStreamRatingThumbDownIcon(modifier = modifier, size = size, contentAlpha = tint.alpha)
        return
    }
    if (icon == FinStreamButtonIcon.ThumbUp) {
        FinStreamRatingThumbUpIcon(modifier = modifier, size = size, contentAlpha = tint.alpha)
        return
    }
    if (icon == FinStreamButtonIcon.ThumbUpDouble) {
        FinStreamRatingThumbUpDoubleIcon(modifier = modifier, size = size, contentAlpha = tint.alpha)
        return
    }
    if (icon == FinStreamButtonIcon.Eye) {
        FinStreamEyeIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.EyeOff) {
        FinStreamEyeOffIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.Add) {
        FinStreamAddIcon(modifier = modifier, size = size, tint = tint)
        return
    }
    if (icon == FinStreamButtonIcon.Check) {
        FinStreamCheckIcon(modifier = modifier, size = size, tint = tint)
        return
    }

    val density = LocalDensity.current
    val resolvedFontSize = fontSize ?: with(density) {
        (size * 0.75f).toSp()
    }
    val symbol = when (icon) {
        FinStreamButtonIcon.Info -> "ℹ"
        FinStreamButtonIcon.Share -> "↗"
        FinStreamButtonIcon.Play, FinStreamButtonIcon.Pause, FinStreamButtonIcon.Download,
        FinStreamButtonIcon.Trailer, FinStreamButtonIcon.EpisodesMore,
        FinStreamButtonIcon.Back, FinStreamButtonIcon.Restart, FinStreamButtonIcon.NextEpisode,
        FinStreamButtonIcon.ThumbDown, FinStreamButtonIcon.ThumbUp, FinStreamButtonIcon.ThumbUpDouble,
        FinStreamButtonIcon.Eye, FinStreamButtonIcon.EyeOff,
        FinStreamButtonIcon.Add, FinStreamButtonIcon.Check -> error("handled above")
    }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Text(
            text = symbol,
            color = tint,
            style = TextStyle(
                fontSize = resolvedFontSize,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = resolvedFontSize,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
            ),
        )
    }
}

@Composable
fun FinStreamActionButton(
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: FinStreamButtonVariant = FinStreamButtonVariant.Primary,
    icon: FinStreamButtonIcon? = null,
    useTvSizing: Boolean = false,
    focusable: Boolean = true,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    /** When true, IconCircle looks selected (white fill) even without focus. */
    selected: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val corner = if (useTvSizing) {
        FinStreamDimens.NavPillCorner
    } else {
        FinStreamDimens.BannerButtonCorner
    }
    val shape = if (variant == FinStreamButtonVariant.IconCircle && !useTvSizing) {
        CircleShape
    } else {
        RoundedCornerShape(corner)
    }
    val emphasize = isFocused || (variant == FinStreamButtonVariant.IconCircle && selected)
    val backgroundColor = when (variant) {
        FinStreamButtonVariant.Primary -> FinStreamColors.TextPrimary
        FinStreamButtonVariant.Secondary -> if (emphasize) FinStreamColors.TextPrimary else FinStreamColors.ButtonSecondary
        FinStreamButtonVariant.IconCircle -> if (emphasize) FinStreamColors.TextPrimary else FinStreamColors.ButtonSecondary
    }
    val textColor = when (variant) {
        FinStreamButtonVariant.Primary -> FinStreamColors.ButtonPrimaryText
        FinStreamButtonVariant.Secondary -> if (emphasize) FinStreamColors.ButtonPrimaryText else FinStreamColors.TextPrimary
        FinStreamButtonVariant.IconCircle -> if (emphasize) FinStreamColors.ButtonPrimaryText else FinStreamColors.TextPrimary
    }
    val minHeight = if (useTvSizing) FinStreamDimens.HeroPillHeight else FinStreamDimens.ButtonHeight
    val focusScale by animateFloatAsState(
        targetValue = if (focusable && isFocused) FinStreamDimens.ButtonFocusScale else 1f,
        label = "buttonFocusScale",
    )

    Box(
        modifier = modifier
            .scale(focusScale)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (focusPropertiesBlock != null) Modifier.focusProperties(focusPropertiesBlock) else Modifier)
            .clip(shape)
            .background(backgroundColor)
            .then(
                if (focusable) {
                    Modifier.focusableClickable(onClick = onClick, interactionSource = interactionSource)
                } else {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                },
            )
            .defaultMinSize(
                minHeight = minHeight,
                minWidth = if (variant == FinStreamButtonVariant.IconCircle) minHeight else 0.dp,
            )
            .padding(horizontal = if (variant == FinStreamButtonVariant.IconCircle) 0.dp else 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (variant == FinStreamButtonVariant.IconCircle) {
            FinStreamButtonIconGlyph(icon ?: FinStreamButtonIcon.Add, tint = textColor)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.let {
                    FinStreamButtonIconGlyph(it, tint = textColor)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                if (text != null) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun FinStreamButtonIconGlyph(icon: FinStreamButtonIcon, tint: Color) {
    FinStreamButtonIconContent(
        icon = icon,
        tint = tint,
        size = FinStreamDimens.ButtonIconSize,
        fontSize = 18.sp,
    )
}
