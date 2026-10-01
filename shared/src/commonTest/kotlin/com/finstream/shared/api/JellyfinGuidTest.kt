package com.finstream.shared.api

import com.finstream.shared.model.BaseItemDto
import kotlin.test.Test
import kotlin.test.assertEquals

class JellyfinGuidTest {
    @Test
    fun normalizeStripsDashesAndLowercases() {
        assertEquals(
            "626cff73dea394ee135098e1b1df772e",
            normalizeJellyfinGuid("626cff73-DEA3-94ee-1350-98e1b1df772e"),
        )
        assertEquals(
            "626cff73dea394ee135098e1b1df772e",
            normalizeJellyfinGuid("626cff73dea394ee135098e1b1df772e"),
        )
    }

    @Test
    fun matchItemsByRequestedIds_dashedRequestUndashedResponse() {
        // Production shape: plugin Top10 (dashed) vs Users/Items Id (undashed).
        val requested = listOf(
            "626cff73-dea3-94ee-1350-98e1b1df772e",
            "f6e23528-c022-fef5-f433-9d0605501592",
            "cb3d0244-78e6-a25c-62e1-108b1edf0198",
        )
        val items = listOf(
            dto("cb3d024478e6a25c62e1108b1edf0198", "Odyseja"),
            dto("626cff73dea394ee135098e1b1df772e", "Spider-Man"),
            dto("f6e23528c022fef5f4339d0605501592", "Martwe Zlo"),
        )

        val matched = matchItemsByRequestedIds(requested, items)
        assertEquals(3, matched.size)
        assertEquals(listOf("Spider-Man", "Martwe Zlo", "Odyseja"), matched.map { it.name })
        assertEquals(
            listOf(
                "626cff73dea394ee135098e1b1df772e",
                "f6e23528c022fef5f4339d0605501592",
                "cb3d024478e6a25c62e1108b1edf0198",
            ),
            matched.map { it.id },
        )
    }

    private fun dto(id: String, name: String): BaseItemDto =
        BaseItemDto(id = id, name = name, type = "Movie")
}
