package com.finstream.designsystem.components

import kotlin.test.Test
import kotlin.test.assertEquals

class BrowseSnapRowIndexTest {

    @Test
    fun emptyVisibleItemsReturnsZero() {
        val index = resolveBrowseSnapRowIndex(
            visibleItems = emptyList(),
            viewportStartOffset = 0,
            topOffsetPx = 100,
            showHomeHero = true,
        )
        assertEquals(0, index)
    }

    @Test
    fun heroOnlyWithHomeHeroReturnsZeroWithoutCrash() {
        val index = resolveBrowseSnapRowIndex(
            visibleItems = listOf(
                BrowseSnapVisibleItem(index = 0, offset = 0, size = 400),
            ),
            viewportStartOffset = 0,
            topOffsetPx = 100,
            showHomeHero = true,
        )
        assertEquals(0, index)
    }

    @Test
    fun scrollRoomKeyIgnoredTreatedAsEmpty() {
        val index = resolveBrowseSnapRowIndex(
            visibleItems = listOf(
                BrowseSnapVisibleItem(
                    index = 99,
                    offset = 0,
                    size = 200,
                    key = "browse_bottom_scroll_room",
                ),
            ),
            viewportStartOffset = 0,
            topOffsetPx = 100,
            showHomeHero = false,
        )
        assertEquals(0, index)
    }

    @Test
    fun nearestRowWithoutHero() {
        val index = resolveBrowseSnapRowIndex(
            visibleItems = listOf(
                BrowseSnapVisibleItem(index = 0, offset = -50, size = 200),
                BrowseSnapVisibleItem(index = 1, offset = 160, size = 200),
            ),
            viewportStartOffset = 0,
            topOffsetPx = 100,
            showHomeHero = false,
        )
        assertEquals(1, index)
    }
}
