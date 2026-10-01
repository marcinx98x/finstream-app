package com.finstream.tv.ui

import com.finstream.android.core.viewmodel.BrowseViewModel
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.displayTitleForLogo
import com.finstream.shared.model.resumePlaybackTicks

fun BrowseViewModel.toFocusedBrowseHero(item: MediaItem): FocusedBrowseHero = FocusedBrowseHero(
    itemId = item.id,
    title = item.displayTitleForLogo(),
    overview = item.overview,
    backdropUrl = backdropUrl(item) ?: posterUrl(item),
    logoUrl = logoUrl(item),
    metadataParts = browseTileMetadataParts(item),
    playbackPositionTicks = item.resumePlaybackTicks(),
)
