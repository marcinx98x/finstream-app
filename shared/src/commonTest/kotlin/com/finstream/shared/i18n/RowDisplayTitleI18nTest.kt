package com.finstream.shared.i18n

import com.finstream.shared.model.ContentRow
import com.finstream.shared.repository.BrowseSlotAssembler
import com.finstream.shared.repository.HomeBrowseParts
import com.finstream.shared.settings.AppBrowseRowKind
import com.finstream.shared.settings.BrowseCategorySlot
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RowDisplayTitleI18nTest {
    private var previous = AppLanguage.ENGLISH

    @BeforeTest
    fun saveLanguage() {
        previous = Strings.language
    }

    @AfterTest
    fun restoreLanguage() {
        Strings.language = previous
    }

    @Test
    fun stockSlotDoesNotFreezeDisplayTitle() {
        val rows = BrowseSlotAssembler.rowsFromHomeSlots(
            slots = listOf(BrowseCategorySlot(AppBrowseRowKind.ContinueWatching)),
            parts = HomeBrowseParts(),
        )
        assertEquals(1, rows.size)
        assertNull(rows[0].displayTitle)
        assertEquals("row_continue_watching", rows[0].titleKey)
    }

    @Test
    fun stockRowTitleFollowsLanguageChange() {
        val row = ContentRow(
            id = "continue_watching",
            titleKey = "row_continue_watching",
            items = emptyList(),
            displayTitle = null,
        )
        Strings.language = AppLanguage.POLISH
        assertEquals("Kontynuuj oglądanie", Strings.rowDisplayTitle(row))
        Strings.language = AppLanguage.ENGLISH
        assertEquals("Continue Watching", Strings.rowDisplayTitle(row))
    }

    @Test
    fun frozenStockDisplayTitleIsIgnoredAfterLanguageChange() {
        Strings.language = AppLanguage.POLISH
        val polishLabel = Strings.rowTitle("row_continue_watching")
        val row = ContentRow(
            id = "continue_watching",
            titleKey = "row_continue_watching",
            items = emptyList(),
            displayTitle = polishLabel,
        )
        Strings.language = AppLanguage.ENGLISH
        assertEquals("Continue Watching", Strings.rowDisplayTitle(row))
    }

    @Test
    fun customDisplayNameWins() {
        val rows = BrowseSlotAssembler.rowsFromHomeSlots(
            slots = listOf(
                BrowseCategorySlot(
                    kind = AppBrowseRowKind.ContinueWatching,
                    customDisplayName = "My Custom Row",
                ),
            ),
            parts = HomeBrowseParts(),
        )
        Strings.language = AppLanguage.ENGLISH
        assertEquals("My Custom Row", Strings.rowDisplayTitle(rows.single()))
        Strings.language = AppLanguage.POLISH
        assertEquals("My Custom Row", Strings.rowDisplayTitle(rows.single()))
    }

    @Test
    fun fromCodeDefaultsToEnglish() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(""))
    }
}
