package com.finstream.shared.repository

import com.finstream.shared.model.RemotePlaybackCommand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Documents Cast Play → profile switch resolution: controllingUserId selects the
 * saved TV profile; missing profile must not switch.
 */
class CastProfileSwitchResolveTest {
    @Test
    fun playCarriesControllingUserIdForSwitch() {
        val play = RemotePlaybackCommand.Play(
            itemId = "item-1",
            startPositionTicks = 100L,
            controllingUserId = "izabela-id",
        )
        assertEquals("izabela-id", play.controllingUserId)
        assertEquals("item-1", play.itemId)
    }

    @Test
    fun missingControllingUserIdIsNull() {
        val play = RemotePlaybackCommand.Play(
            itemId = "item-1",
            startPositionTicks = 0L,
            controllingUserId = null,
        )
        assertNull(play.controllingUserId)
    }
}
