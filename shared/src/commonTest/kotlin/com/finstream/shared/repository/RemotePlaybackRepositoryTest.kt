package com.finstream.shared.repository

import com.finstream.shared.model.SessionInfoDto
import com.finstream.shared.session.FinStreamClients
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RemotePlaybackRepositoryTest {
    @Test
    fun acceptsFinStreamTvSameUser() {
        val target = session(
            client = FinStreamClients.ANDROID_TV,
            userId = "juzef",
            deviceId = "tv-1",
        ).let {
            RemotePlaybackRepository.Companion.run {
                it.toCastTarget(senderUserId = "juzef", senderDeviceId = "phone-1")
            }
        }
        assertEquals("tv-1", target?.deviceId)
        assertEquals("Living Room", target?.deviceName)
    }

    @Test
    fun rejectsDifferentUser() {
        val target = session(
            client = FinStreamClients.ANDROID_TV,
            userId = "maria",
            deviceId = "tv-1",
        ).let {
            RemotePlaybackRepository.Companion.run {
                it.toCastTarget(senderUserId = "juzef", senderDeviceId = "phone-1")
            }
        }
        assertNull(target)
    }

    @Test
    fun rejectsPhoneClient() {
        val target = session(
            client = FinStreamClients.ANDROID,
            userId = "juzef",
            deviceId = "phone-2",
        ).let {
            RemotePlaybackRepository.Companion.run {
                it.toCastTarget(senderUserId = "juzef", senderDeviceId = "phone-1")
            }
        }
        assertNull(target)
    }

    @Test
    fun rejectsOwnDevice() {
        val target = session(
            client = FinStreamClients.ANDROID_TV,
            userId = "juzef",
            deviceId = "phone-1",
        ).let {
            RemotePlaybackRepository.Companion.run {
                it.toCastTarget(senderUserId = "juzef", senderDeviceId = "phone-1")
            }
        }
        assertNull(target)
    }

    private fun session(
        client: String,
        userId: String,
        deviceId: String,
    ) = SessionInfoDto(
        id = "sess-1",
        userId = userId,
        userName = userId,
        client = client,
        deviceId = deviceId,
        deviceName = "Living Room",
        supportsRemoteControl = true,
        supportsMediaControl = true,
    )
}
