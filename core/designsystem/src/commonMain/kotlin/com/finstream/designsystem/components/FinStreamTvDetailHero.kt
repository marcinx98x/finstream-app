package com.finstream.designsystem.components



import androidx.compose.foundation.background

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.lazy.LazyColumn

import androidx.compose.foundation.lazy.rememberLazyListState

import androidx.compose.material3.Text

import androidx.compose.runtime.Composable

import androidx.compose.runtime.remember

import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.graphics.Brush

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.layout.ContentScale

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.unit.dp

import coil3.compose.AsyncImage

import androidx.compose.ui.focus.FocusRequester

import androidx.compose.ui.focus.focusProperties

import androidx.compose.ui.focus.focusRequester

import com.finstream.designsystem.theme.FinStreamColors

import com.finstream.designsystem.theme.FinStreamDimens

import com.finstream.designsystem.theme.DetailHeroCast

import com.finstream.designsystem.theme.DetailHeroSynopsis

import com.finstream.designsystem.theme.DetailHeroTitle

import com.finstream.shared.model.UserRatingState

import kotlinx.coroutines.launch



@Composable

fun FinStreamTvDetailHero(

    title: String,

    overview: String?,

    castLine: String?,

    backdropUrl: String?,

    logoUrl: String?,

    metadataParts: List<String>,

    playLabel: String,

    favoriteLabel: String,

    isFavorite: Boolean,

    userRatingState: UserRatingState,

    onPlay: () -> Unit,

    onToggleFavorite: () -> Unit,

    onUserRatingSelected: (UserRatingState) -> Unit,

    isPlayed: Boolean = false,

    onTogglePlayed: () -> Unit = {},

    modifier: Modifier = Modifier,

    contentPaddingStart: androidx.compose.ui.unit.Dp = FinStreamDimens.NavContentPadding,

    secondaryActionLabel: String? = null,

    secondaryActionIcon: FinStreamButtonIcon? = null,

    onSecondaryAction: (() -> Unit)? = null,

    playFocusRequester: FocusRequester? = null,

    secondaryFocusRequester: FocusRequester? = null,

    favoriteFocusRequester: FocusRequester? = null,

    ratingLikeFocusRequester: FocusRequester? = null,

    ratingWatchedFocusRequester: FocusRequester? = null,

) {

    val favoriteFocus = favoriteFocusRequester ?: remember { FocusRequester() }

    val secondaryFocus = secondaryFocusRequester ?: remember { FocusRequester() }

    val ratingLikeFocus = ratingLikeFocusRequester ?: remember { FocusRequester() }

    val ratingWatchedFocus = ratingWatchedFocusRequester ?: remember { FocusRequester() }

    val showSecondary = secondaryActionLabel != null && onSecondaryAction != null

    val sectionSpacing = FinStreamDimens.DetailHeroSectionSpacing

    val actionListState = rememberLazyListState()

    val actionScrollScope = rememberCoroutineScope()

    val actionViewportHeight =
        FinStreamDimens.DetailHeroActionButtonBlockHeight * FinStreamDimens.DetailHeroMaxVisibleActionButtons +
            FinStreamDimens.DetailHeroActionButtonSpacing * (FinStreamDimens.DetailHeroMaxVisibleActionButtons - 1)

    val actionButtonWidth = Modifier.fillMaxWidth(FinStreamDimens.DetailHeroActionButtonWidthFraction)



    fun scrollActionToIndex(index: Int) {

        actionScrollScope.launch {

            actionListState.animateScrollToItem(index)

        }

    }



    Box(modifier = modifier.fillMaxSize()) {

        if (backdropUrl != null) {

            AsyncImage(

                model = backdropUrl,

                contentDescription = title,

                contentScale = ContentScale.Crop,

                alignment = Alignment.CenterEnd,

                modifier = Modifier.fillMaxSize(),

            )

        } else {

            Box(

                modifier = Modifier

                    .fillMaxSize()

                    .background(FinStreamColors.SurfaceElevated),

            )

        }



        Box(

            modifier = Modifier

                .fillMaxSize()

                .background(

                    Brush.horizontalGradient(

                        colorStops = arrayOf(

                            0f to FinStreamColors.HeroVignetteStart,

                            0.42f to FinStreamColors.HeroVignetteStart.copy(alpha = 0.75f),

                            0.62f to Color.Transparent,

                        ),

                    ),

                ),

        )

        Box(

            modifier = Modifier

                .fillMaxSize()

                .background(

                    Brush.verticalGradient(

                        colorStops = arrayOf(

                            0f to FinStreamColors.OverlayGradientEnd.copy(alpha = 0.85f),

                            0.35f to Color.Transparent,

                            0.75f to Color.Transparent,

                            1f to Color.Transparent,

                        ),

                    ),

                ),

        )



        Column(

            modifier = Modifier

                .align(Alignment.TopStart)

                .fillMaxWidth(FinStreamDimens.DetailHeroTextWidthFraction)

                .padding(start = contentPaddingStart)

                .padding(top = FinStreamDimens.DetailContentTopPaddingTv),

        ) {

            if (logoUrl != null) {

                AsyncImage(

                    model = logoUrl,

                    contentDescription = title,

                    contentScale = ContentScale.Fit,

                    alignment = Alignment.TopStart,

                    modifier = Modifier

                        .width(FinStreamDimens.DetailHeroLogoWidth)

                        .height(FinStreamDimens.DetailHeroLogoHeight)

                        .padding(bottom = sectionSpacing),

                )

            } else {

                Text(

                    text = title,

                    style = DetailHeroTitle(),

                    color = FinStreamColors.TextPrimary,

                    maxLines = 2,

                    overflow = TextOverflow.Ellipsis,

                )

            }



            Spacer(modifier = Modifier.height(FinStreamDimens.HeroMetadataSpacing))



            FinStreamMetadataLine(

                parts = metadataParts,

                modifier = Modifier.fillMaxWidth(),

            )



            if (!overview.isNullOrBlank()) {

                Text(

                    text = overview,

                    style = DetailHeroSynopsis(),

                    color = FinStreamColors.TextPrimary,

                    maxLines = 3,

                    overflow = TextOverflow.Ellipsis,

                    modifier = Modifier

                        .fillMaxWidth()

                        .padding(top = sectionSpacing),

                )

            }



            if (!castLine.isNullOrBlank()) {

                Text(

                    text = castLine,

                    style = DetailHeroCast(),

                    color = FinStreamColors.TextMuted,

                    maxLines = 2,

                    overflow = TextOverflow.Ellipsis,

                    modifier = Modifier

                        .fillMaxWidth()

                        .padding(top = 6.dp),

                )

            }



            FinStreamDetailRatingRow(

                ratingState = userRatingState,

                onRatingSelected = onUserRatingSelected,

                isPlayed = isPlayed,

                onTogglePlayed = onTogglePlayed,

                likeFocusRequester = ratingLikeFocus,

                watchedFocusRequester = ratingWatchedFocus,

                playFocusRequester = playFocusRequester,

                modifier = Modifier.padding(top = sectionSpacing),

            )



            LazyColumn(

                modifier = Modifier

                    .fillMaxWidth()

                    .height(actionViewportHeight)

                    .padding(top = sectionSpacing),

                state = actionListState,

            ) {

                item(key = "play") {

                    HeroPillButton(

                        text = playLabel,

                        onClick = onPlay,

                        icon = FinStreamButtonIcon.Play,

                        focusRequester = playFocusRequester,

                        ghostUnfocused = true,

                        fullWidth = true,

                        tightVerticalStack = true,

                        focusPropertiesBlock = {

                            up = ratingLikeFocus

                            down = favoriteFocus

                        },

                        onFocusChanged = { focused ->

                            if (focused) scrollActionToIndex(0)

                        },

                        modifier = actionButtonWidth,

                    )

                }



                item(key = "favorite") {

                    HeroPillButton(

                        text = favoriteLabel,

                        onClick = onToggleFavorite,

                        icon = if (isFavorite) FinStreamButtonIcon.Check else FinStreamButtonIcon.Add,

                        focusRequester = favoriteFocus,

                        ghostUnfocused = true,

                        fullWidth = true,

                        tightVerticalStack = true,

                        focusPropertiesBlock = {

                            playFocusRequester?.let { up = it }

                            if (showSecondary) down = secondaryFocus

                        },

                        onFocusChanged = { focused ->

                            if (focused) scrollActionToIndex(1)

                        },

                        modifier = actionButtonWidth.padding(top = FinStreamDimens.DetailHeroActionButtonSpacing),

                    )

                }



                if (showSecondary) {

                    item(key = "secondary") {

                        HeroPillButton(

                            text = secondaryActionLabel!!,

                            onClick = onSecondaryAction!!,

                            icon = secondaryActionIcon,

                            showIcon = secondaryActionIcon != null,

                            focusRequester = secondaryFocus,

                            ghostUnfocused = true,

                            fullWidth = true,

                            tightVerticalStack = true,

                            focusPropertiesBlock = {

                                up = favoriteFocus

                            },

                            onFocusChanged = { focused ->

                                if (focused) scrollActionToIndex(2)

                            },

                            modifier = actionButtonWidth.padding(top = FinStreamDimens.DetailHeroActionButtonSpacing),

                        )

                    }

                }

            }

        }

    }

}


