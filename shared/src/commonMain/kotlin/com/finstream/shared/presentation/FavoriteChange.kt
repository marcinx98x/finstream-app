package com.finstream.shared.presentation

import com.finstream.shared.model.MediaItem

sealed class FavoriteChange {
    data class Added(val item: MediaItem) : FavoriteChange()
    data class Removed(val itemId: String) : FavoriteChange()
}
