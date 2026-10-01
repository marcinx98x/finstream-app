package com.finstream.shared.repository

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.CastTarget
import com.finstream.shared.model.SessionInfoDto
import com.finstream.shared.session.FinStreamClients
import com.finstream.shared.session.SessionManager

class RemotePlaybackRepository(
    private val apiClient: JellyfinApiClient,
    private val sessionManager: SessionManager,
) {
    suspend fun listCastTargets(): List<CastTarget> {
        val session = sessionManager.currentSession() ?: return emptyList()
        val sessions = apiClient.getSessions(
            session = session,
            controllableByUserId = session.user.id,
            activeWithinSeconds = 3600,
        )
        val targets = sessions.mapNotNull { it.toCastTarget(session.user.id, session.deviceId) }
        if (targets.isEmpty()) {
            val summary = sessions.joinToString("; ") { s ->
                "client=${s.client} user=${s.userId} media=${s.supportsMediaControl}" +
                    "/remote=${s.supportsRemoteControl} device=${s.deviceId}"
            }
            println(
                "[FinStream] Cast targets empty: raw=${sessions.size} phoneUser=${session.user.id}" +
                    if (sessions.isEmpty()) "" else " | $summary",
            )
        } else {
            println("[FinStream] Cast targets: raw=${sessions.size} filtered=${targets.size}")
        }
        return targets
    }

    suspend fun playOn(
        targetSessionId: String,
        itemId: String,
        startPositionTicks: Long = 0L,
    ) {
        val session = sessionManager.currentSession() ?: error("Not signed in")
        apiClient.remotePlay(
            session = session,
            targetSessionId = targetSessionId,
            itemIds = listOf(itemId),
            startPositionTicks = startPositionTicks,
        )
    }

    suspend fun pause(targetSessionId: String) =
        playstate(targetSessionId, "Pause")

    suspend fun unpause(targetSessionId: String) =
        playstate(targetSessionId, "Unpause")

    suspend fun stop(targetSessionId: String) =
        playstate(targetSessionId, "Stop")

    suspend fun seek(targetSessionId: String, seekPositionTicks: Long) =
        playstate(targetSessionId, "Seek", seekPositionTicks)

    private suspend fun playstate(
        targetSessionId: String,
        command: String,
        seekPositionTicks: Long? = null,
    ) {
        val session = sessionManager.currentSession() ?: error("Not signed in")
        apiClient.remotePlaystate(
            session = session,
            targetSessionId = targetSessionId,
            command = command,
            seekPositionTicks = seekPositionTicks,
        )
    }

    companion object {
        fun SessionInfoDto.toCastTarget(
            senderUserId: String,
            senderDeviceId: String,
        ): CastTarget? {
            if (!client.equals(FinStreamClients.ANDROID_TV, ignoreCase = true)) return null
            if (userId.isNullOrBlank() || !userId.equals(senderUserId, ignoreCase = true)) return null
            if (deviceId.isNullOrBlank() || deviceId.equals(senderDeviceId, ignoreCase = true)) return null
            if (!supportsMediaControl && !supportsRemoteControl) return null
            return CastTarget(
                sessionId = id,
                deviceName = deviceName?.takeIf { it.isNotBlank() } ?: "FinStream TV",
                deviceId = deviceId,
                userId = userId,
                userName = userName,
            )
        }
    }
}
