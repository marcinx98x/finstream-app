package com.finstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.displayTitleForLogo
import kotlinx.coroutines.delay

private const val BACKDROP_FOCUS_DEBOUNCE_MS = 180L

@Composable
fun BrowseBackdropOnFocus(
    isFocused: Boolean,
    hero: FocusedBrowseHero,
) {
    val previewController = LocalTrailerPreviewController.current

    LaunchedEffect(
        isFocused,
        hero.itemId,
        hero.backdropUrl,
        hero.title,
        hero.overview,
        hero.logoUrl,
        hero.metadataParts,
        hero.playbackPositionTicks,
    ) {
        if (isFocused) {
            // Debounce rapid D-pad hops; last focused item wins.
            delay(BACKDROP_FOCUS_DEBOUNCE_MS)
            previewController?.setFocusedBrowseItem(hero)
        }
    }
}

fun buildFocusedBrowseHero(
    item: MediaItem,
    backdropUrl: String?,
    posterUrl: String?,
    logoUrl: String?,
    metadataParts: List<String>,
): FocusedBrowseHero = FocusedBrowseHero(
    itemId = item.id,
    title = item.displayTitleForLogo(),
    overview = item.overview,
    backdropUrl = backdropUrl ?: posterUrl,
    logoUrl = logoUrl,
    metadataParts = metadataParts,
    playbackPositionTicks = item.playbackPositionTicks,
)
