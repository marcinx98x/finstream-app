package com.finstream.shared.presentation

import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.model.MediaItem

private const val MY_LIST_ROW_ID = "my_list"

fun patchHomeScreenDataForFavoriteChange(
    data: HomeScreenData,
    change: FavoriteChange,
): HomeScreenData = data.copy(rows = patchMyListRow(data.rows, change))

fun patchMyListItems(
    items: List<MediaItem>,
    change: FavoriteChange,
): List<MediaItem> = when (change) {
    is FavoriteChange.Added -> {
        if (items.any { it.id == change.item.id }) items
        else listOf(change.item) + items
    }
    is FavoriteChange.Removed -> items.filter { it.id != change.itemId }
}

private fun patchMyListRow(
    rows: List<ContentRow>,
    change: FavoriteChange,
): List<ContentRow> = when (change) {
    is FavoriteChange.Added -> addToMyListRow(rows, change.item)
    is FavoriteChange.Removed -> removeFromMyListRow(rows, change.itemId)
}

private fun addToMyListRow(rows: List<ContentRow>, item: MediaItem): List<ContentRow> {
    val mutable = rows.toMutableList()
    val index = mutable.indexOfFirst { it.id == MY_LIST_ROW_ID }
    if (index >= 0) {
        val row = mutable[index]
        if (row.items.any { it.id == item.id }) return rows
        mutable[index] = row.copy(items = listOf(item) + row.items)
    } else {
        val newRow = ContentRow(MY_LIST_ROW_ID, "row_my_list", listOf(item))
        val continueIndex = mutable.indexOfFirst { it.id == "continue_watching" }
        val insertAt = if (continueIndex >= 0) continueIndex + 1 else 0
        mutable.add(insertAt, newRow)
    }
    return mutable
}

private fun removeFromMyListRow(rows: List<ContentRow>, itemId: String): List<ContentRow> {
    val mutable = rows.toMutableList()
    val index = mutable.indexOfFirst { it.id == MY_LIST_ROW_ID }
    if (index < 0) return rows
    val row = mutable[index]
    val filtered = row.items.filter { it.id != itemId }
    if (filtered.isEmpty()) {
        mutable.removeAt(index)
    } else {
        mutable[index] = row.copy(items = filtered)
    }
    return mutable
}
