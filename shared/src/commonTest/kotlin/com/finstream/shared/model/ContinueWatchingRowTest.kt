package com.finstream.shared.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContinueWatchingRowTest {

    @Test
    fun detectsById() {
        val row = ContentRow(
            id = "continue_watching",
            titleKey = "row_continue_watching",
            items = emptyList(),
        )
        assertTrue(row.isContinueWatchingRow())
    }

    @Test
    fun detectsByTitleKeyAlone() {
        val row = ContentRow(
            id = "custom_slot",
            titleKey = "row_continue_watching",
            items = emptyList(),
        )
        assertTrue(row.isContinueWatchingRow())
    }

    @Test
    fun rejectsWrongTitleKeyCheckUsedPreviously() {
        val row = ContentRow(
            id = "continue_watching",
            titleKey = "row_continue_watching",
            items = emptyList(),
        )
        assertFalse(row.titleKey == "continue_watching")
        assertTrue(row.isContinueWatchingRow())
    }

    @Test
    fun rejectsOtherRows() {
        val row = ContentRow(
            id = "popular",
            titleKey = "row_popular",
            items = emptyList(),
        )
        assertFalse(row.isContinueWatchingRow())
    }
}
