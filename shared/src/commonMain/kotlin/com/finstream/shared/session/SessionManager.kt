package com.finstream.shared.session

import com.finstream.shared.model.UserDto
import com.finstream.shared.network.SessionUnauthorizedHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

data class ServerSession(
    val serverUrl: String,
    val accessToken: String,
    val user: UserDto,
    val deviceId: String,
    val clientName: String,
    val deviceName: String,
    val clientVersion: String,
    val allowInsecureCertificates: Boolean = false,
)

@Serializable
data class SavedServer(
    val url: String,
    val name: String,
    val allowInsecureCertificates: Boolean = false,
)

@Serializable
data class SavedProfile(
    val userId: String,
    val userName: String,
    val serverUrl: String,
    val accessToken: String,
    val imageTag: String? = null,
    val isAdministrator: Boolean = false,
)

const val MAX_SAVED_PROFILES = 5

interface SessionStorage {
    suspend fun saveServer(server: SavedServer)
    suspend fun getServer(): SavedServer?
    suspend fun saveProfile(profile: SavedProfile)
    suspend fun getProfiles(): List<SavedProfile>
    suspend fun removeProfile(userId: String, serverUrl: String)
    suspend fun saveLastActiveProfile(userId: String, serverUrl: String)
    suspend fun getLastActiveProfileId(serverUrl: String): String?
    suspend fun getDeviceId(): String
    suspend fun saveAllowInsecureCertificates(allow: Boolean)
    suspend fun getAllowInsecureCertificates(): Boolean
}

interface SessionManager {
    val session: StateFlow<ServerSession?>
    suspend fun setSession(session: ServerSession)
    suspend fun clearSession()
    fun currentSession(): ServerSession?
}

class InMemorySessionManager : SessionManager {
    private val _session = MutableStateFlow<ServerSession?>(null)
    override val session: StateFlow<ServerSession?> = _session

    override suspend fun setSession(session: ServerSession) {
        _session.value = session
        SessionUnauthorizedHandler.updateActiveSession(session.serverUrl, session.accessToken)
    }

    override suspend fun clearSession() {
        _session.value = null
        SessionUnauthorizedHandler.clearActiveSession()
    }

    override fun currentSession(): ServerSession? = _session.value
}
