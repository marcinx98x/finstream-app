package com.finstream.shared.cache

import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.model.MediaItem

fun HomeScreenData.toDiskSnapshot(): HomeScreenData = copy(
    heroItem = heroItem?.toDiskSnapshot(),
    heroCarouselItems = heroCarouselItems.map { it.toDiskSnapshot() },
    rows = rows.map { it.toDiskSnapshot() },
)

private fun ContentRow.toDiskSnapshot(): ContentRow = copy(
    items = items.map { it.toDiskSnapshot() },
)

fun MediaItem.toDiskSnapshot(): MediaItem = copy(
    people = emptyList(),
    mediaSources = emptyList(),
    remoteTrailers = emptyList(),
    providerIds = emptyMap(),
    trickplayManifests = emptyMap(),
    localTrailerIds = emptyList(),
)
