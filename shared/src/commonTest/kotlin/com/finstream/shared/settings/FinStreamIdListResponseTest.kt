package com.finstream.shared.settings

import com.finstream.shared.network.createJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class FinStreamIdListResponseTest {
    private val json = createJson()

    @Test
    fun parsesProductionTop10Payload() {
        // Captured from jellyfin.marcincloud.org Dashboard ApiClient (2026-08-04).
        val payload =
            """
            {
              "scope": "home",
              "itemIds": [
                "11111111-1111-1111-1111-111111111111",
                "22222222-2222-2222-2222-222222222222",
                "33333333-3333-3333-3333-333333333333",
                "44444444-4444-4444-4444-444444444444",
                "55555555-5555-5555-5555-555555555555",
                "66666666-6666-6666-6666-666666666666",
                "77777777-7777-7777-7777-777777777777",
                "88888888-8888-8888-8888-888888888888",
                "99999999-9999-9999-9999-999999999999",
                "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
              ],
              "updatedAt": "2026-08-04T10:06:46.2086724Z"
            }
            """.trimIndent()

        val parsed = json.decodeFromString(FinStreamIdListResponse.serializer(), payload)
        assertEquals("home", parsed.scope)
        assertEquals(10, parsed.itemIds.size)
        assertEquals("11111111-1111-1111-1111-111111111111", parsed.itemIds.first())
        assertNotNull(parsed.updatedAt)
        assertEquals("2026-08-04T10:06:46.2086724Z", parsed.updatedAt)
    }

    @Test
    fun parsesPascalCaseItemIdsAlias() {
        val payload =
            """
            {
              "Scope": "movies",
              "ItemIds": ["aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"],
              "UpdatedAt": "2026-08-04T10:06:46.2086724Z"
            }
            """.trimIndent()

        val parsed = json.decodeFromString(FinStreamIdListResponse.serializer(), payload)
        assertEquals("movies", parsed.scope)
        assertEquals(1, parsed.itemIds.size)
    }
}
