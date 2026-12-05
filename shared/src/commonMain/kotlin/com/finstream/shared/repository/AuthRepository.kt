package com.finstream.shared.repository

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.api.UserPolicyJson
import com.finstream.shared.model.AuthenticationResult
import com.finstream.shared.model.ParentalRatingSettings
import com.finstream.shared.model.PublicSystemInfo
import com.finstream.shared.model.UserDto
import com.finstream.shared.model.UserPolicy
import com.finstream.shared.session.JellyfinClientConfig
import com.finstream.shared.session.MAX_SAVED_PROFILES
import com.finstream.shared.session.SavedProfile
import com.finstream.shared.session.SavedServer
import com.finstream.shared.session.ServerSession
import com.finstream.shared.session.SessionManager
import com.finstream.shared.network.HttpClientProvider
import com.finstream.shared.network.SessionUnauthorizedHandler
import com.finstream.shared.network.resolveReachableServerUrl
import com.finstream.shared.session.SessionStorage
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AuthRepository(
    private val apiClient: JellyfinApiClient,
    private val sessionManager: SessionManager,
    private val sessionStorage: SessionStorage,
    private val jellyfinClientConfig: JellyfinClientConfig,
    private val httpClientProvider: HttpClientProvider,
) {
    private val clientName get() = jellyfinClientConfig.clientName
    private val deviceName get() = jellyfinClientConfig.deviceName
    private val clientVersion get() = jellyfinClientConfig.clientVersion
    val session: StateFlow<ServerSession?> = sessionManager.session

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

    private val unauthorizedMutex = Mutex()

    init {
        SessionUnauthorizedHandler.register {
            handleUnauthorizedFromNetwork()
        }
    }

    /**
     * Clears the in-memory session and notifies UI (Profiles). Idempotent under concurrent 401s.
     */
    suspend fun handleUnauthorizedFromNetwork() {
        unauthorizedMutex.withLock {
            if (sessionManager.currentSession() == null) return
            sessionManager.clearSession()
            _sessionExpired.emit(Unit)
        }
    }

    suspend fun testServerConnection(
        serverUrl: String,
        allowInsecureCertificates: Boolean = false,
    ): ResolvedServerConnection {
        httpClientProvider.ensureAllowInsecure(allowInsecureCertificates)
        var resolvedInfo: PublicSystemInfo? = null
        val resolvedUrl = resolveReachableServerUrl(serverUrl) { url ->
            resolvedInfo = apiClient.getPublicSystemInfo(url)
            resolvedInfo!!
        }
        return ResolvedServerConnection(
            url = resolvedUrl,
            info = resolvedInfo!!,
        )
    }

    suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
        allowInsecureCertificates: Boolean = false,
    ): AuthenticationResult {
        val resolvedUrl = testServerConnection(serverUrl, allowInsecureCertificates).url
        val deviceId = sessionStorage.getDeviceId()
        // Trust mode is needed for the auth call; persist server/profile only after success
        // so a wrong password does not overwrite a working SavedServer.
        httpClientProvider.ensureAllowInsecure(allowInsecureCertificates)
        val result = apiClient.authenticateByName(
            serverUrl = resolvedUrl,
            username = username,
            password = password,
            deviceId = deviceId,
            clientName = clientName,
            deviceName = deviceName,
            clientVersion = clientVersion,
        )
        sessionStorage.saveAllowInsecureCertificates(allowInsecureCertificates)
        sessionStorage.saveServer(
            SavedServer(
                url = resolvedUrl,
                name = resolvedUrl,
                allowInsecureCertificates = allowInsecureCertificates,
            ),
        )
        val serverSession = ServerSession(
            serverUrl = resolvedUrl,
            accessToken = result.accessToken,
            user = result.user,
            deviceId = deviceId,
            clientName = clientName,
            deviceName = deviceName,
            clientVersion = clientVersion,
            allowInsecureCertificates = allowInsecureCertificates,
        )
        sessionManager.setSession(serverSession)
        sessionStorage.saveProfile(
            SavedProfile(
                userId = result.user.id,
                userName = result.user.name,
                serverUrl = resolvedUrl,
                accessToken = result.accessToken,
                imageTag = result.user.primaryImageTag,
                isAdministrator = result.user.policy?.isAdministrator == true,
            ),
        )
        sessionStorage.saveLastActiveProfile(result.user.id, resolvedUrl)
        return result
    }

    suspend fun switchProfile(profile: SavedProfile) {
        val server = sessionStorage.getServer()
        val allowInsecure = server?.allowInsecureCertificates ?: false
        httpClientProvider.ensureAllowInsecure(allowInsecure)
        val session = buildSessionFromProfile(
            profile = profile,
            allowInsecureCertificates = allowInsecure,
        )
        // Set session locally and navigate immediately; validate in background (FinStream/Streamyfin).
        sessionManager.setSession(session)
        sessionStorage.saveLastActiveProfile(profile.userId, profile.serverUrl)
    }

    /** Saved profile on the current server with [userId], or null if not added on this device. */
    suspend fun findSavedProfile(userId: String): SavedProfile? {
        val server = sessionStorage.getServer() ?: return null
        return sessionStorage.getProfiles().firstOrNull {
            it.serverUrl == server.url && it.userId.equals(userId, ignoreCase = true)
        }
    }

    /**
     * Validates the active session after an optimistic [switchProfile].
     * On 401 clears session and emits [sessionExpired].
     */
    fun validateSwitchedProfileInBackground(scope: CoroutineScope) {
        validateRestoredSessionInBackground(scope)
    }

    suspend fun loginOnSavedServer(username: String, password: String): AuthenticationResult {
        val server = sessionStorage.getServer() ?: error("No saved server")
        return login(
            serverUrl = server.url,
            username = username,
            password = password,
            allowInsecureCertificates = server.allowInsecureCertificates,
        )
    }

    suspend fun addProfileOnSavedServer(username: String, password: String): AuthenticationResult {
        val server = sessionStorage.getServer() ?: error("No saved server")
        ensureProfileLimitNotReached()
        httpClientProvider.ensureAllowInsecure(server.allowInsecureCertificates)
        val deviceId = sessionStorage.getDeviceId()
        val result = apiClient.authenticateByName(
            serverUrl = server.url,
            username = username,
            password = password,
            deviceId = deviceId,
            clientName = clientName,
            deviceName = deviceName,
            clientVersion = clientVersion,
        )
        val serverSession = ServerSession(
            serverUrl = server.url,
            accessToken = result.accessToken,
            user = result.user,
            deviceId = deviceId,
            clientName = clientName,
            deviceName = deviceName,
            clientVersion = clientVersion,
            allowInsecureCertificates = server.allowInsecureCertificates,
        )
        sessionManager.setSession(serverSession)
        sessionStorage.saveProfile(
            SavedProfile(
                userId = result.user.id,
                userName = result.user.name,
                serverUrl = server.url,
                accessToken = result.accessToken,
                imageTag = result.user.primaryImageTag,
                isAdministrator = result.user.policy?.isAdministrator == true,
            ),
        )
        sessionStorage.saveLastActiveProfile(result.user.id, server.url)
        return result
    }

    suspend fun canAddProfile(): Boolean =
        getSavedProfilesForCurrentServer().size < MAX_SAVED_PROFILES

    suspend fun getPublicUsersForSavedServer(): List<UserDto> {
        val server = sessionStorage.getServer() ?: return emptyList()
        return apiClient.getPublicUsers(server.url)
    }

    suspend fun getDiscoverableUsersForSavedServer(): List<UserDto> {
        val server = sessionStorage.getServer() ?: return emptyList()
        val savedIds = getSavedProfilesForCurrentServer().map { it.userId }.toSet()

        val publicUsers = runCatching {
            apiClient.getPublicUsers(server.url)
        }.getOrElse { emptyList() }

        val adminUsers = resolveAdminDiscoverySession()?.let { session ->
            runCatching {
                apiClient.getUsers(session, isDisabled = false)
            }.getOrElse { emptyList() }
        } ?: emptyList()

        return (publicUsers + adminUsers)
            .distinctBy { it.id }
            .filterNot { it.id in savedIds }
            .sortedBy { it.name.lowercase() }
    }

    private suspend fun resolveAdminDiscoverySession(): ServerSession? {
        sessionManager.currentSession()
            ?.takeIf { it.user.policy?.isAdministrator == true }
            ?.let { return it }

        val server = sessionStorage.getServer() ?: return null
        val adminProfile = sessionStorage.getProfiles()
            .firstOrNull { it.serverUrl == server.url && it.isAdministrator }
            ?: return null
        return buildSessionFromProfile(adminProfile, server.allowInsecureCertificates)
    }

    fun canManageUserPolicies(): Boolean {
        return sessionManager.currentSession()?.user?.policy?.isAdministrator == true
    }

    /** App settings (language, playback, server UI) — all profiles except kids. */
    fun canAccessAppSettings(): Boolean {
        val maxRating = sessionManager.currentSession()?.user?.policy?.maxParentalRating
        return !ParentalRatingSettings.isChildProfile(maxRating)
    }

    suspend fun refreshCurrentUser(): UserDto? {
        val session = sessionManager.currentSession() ?: return null
        val user = runCatching { apiClient.validateSession(session) }.getOrNull() ?: return null
        sessionManager.setSession(session.copy(user = user))
        return user
    }

    suspend fun getUserForPolicyEdit(userId: String): UserDto {
        val session = requireAdminSession()
        return apiClient.getUser(session, userId)
    }

    suspend fun updateProfileParentalSettings(
        userId: String,
        isChildProfile: Boolean,
        maxParentalAge: Int?,
        blockUnrated: Boolean,
    ): Boolean {
        val session = requireAdminSession()
        val currentPolicy = apiClient.getUserPolicyJson(session, userId)
        val maxRating = if (isChildProfile) {
            maxParentalAge ?: ParentalRatingSettings.DEFAULT_CHILD_AGE
        } else {
            null
        }
        val blockList = if (isChildProfile && blockUnrated) {
            ParentalRatingSettings.defaultBlockUnratedItems
        } else {
            emptyList()
        }
        val updatedPolicy = UserPolicyJson.mergeParentalSettings(
            policy = currentPolicy,
            maxParentalRating = maxRating,
            blockUnratedItems = blockList,
        )
        apiClient.updateUserPolicyJson(session, userId, updatedPolicy)
        return session.user.id == userId
    }

    suspend fun removeProfile(userId: String, serverUrl: String) {
        sessionStorage.removeProfile(userId, serverUrl)
        val current = sessionManager.currentSession()
        if (current?.user?.id == userId && current.serverUrl == serverUrl) {
            sessionManager.clearSession()
        }
    }

    suspend fun removeSavedProfile(userId: String): SavedProfileRemovalResult {
        val profile = sessionStorage.getProfiles().firstOrNull { it.userId == userId }
            ?: error("Profile not found")
        val wasActive = sessionManager.currentSession()?.let { session ->
            session.user.id == userId && session.serverUrl == profile.serverUrl
        } == true
        removeProfile(userId, profile.serverUrl)
        return SavedProfileRemovalResult(
            removedProfile = profile,
            wasActiveProfile = wasActive,
        )
    }

    fun profileImageUrl(profile: SavedProfile): String? {
        val tag = profile.imageTag ?: return null
        return "${profile.serverUrl}/Users/${profile.userId}/Images/Primary?tag=$tag&quality=90"
    }

    suspend fun publicUserImageUrl(user: UserDto): String? {
        val server = sessionStorage.getServer() ?: return null
        return publicUserImageUrl(user, server.url)
    }

    fun publicUserImageUrl(user: UserDto, serverUrl: String): String? {
        val tag = user.primaryImageTag ?: return null
        return "$serverUrl/Users/${user.id}/Images/Primary?tag=$tag&quality=90"
    }

    fun currentProfileImageUrl(): String? {
        val session = sessionManager.currentSession() ?: return null
        return apiClient.userImageUrl(session, session.user.id, session.user.primaryImageTag)
    }

    suspend fun getSavedProfilesForCurrentServer(): List<SavedProfile> {
        val server = sessionStorage.getServer() ?: return emptyList()
        val profiles = sessionStorage.getProfiles().filter { it.serverUrl == server.url }
        return sortProfilesForDisplay(profiles)
    }

    suspend fun syncSavedProfileAdminFlags() {
        val server = sessionStorage.getServer() ?: return
        val profiles = sessionStorage.getProfiles().filter { it.serverUrl == server.url }
        if (profiles.isEmpty()) return
        coroutineScope {
            profiles.map { profile ->
                async { enrichProfileAdminFlag(profile, server) }
            }.awaitAll()
        }
    }

    suspend fun getSavedProfiles(): List<SavedProfile> = sessionStorage.getProfiles()

    suspend fun getSavedServer(): SavedServer? = sessionStorage.getServer()

    /**
     * Session for the first profile added on the current server (storage order).
     * Does not call [SessionManager.setSession] — safe on Who's Watching after logout.
     */
    suspend fun sessionForFirstAddedProfile(): ServerSession? {
        val server = sessionStorage.getServer() ?: return null
        val profile = sessionStorage.getProfiles()
            .firstOrNull { it.serverUrl == server.url }
            ?: return null
        return buildSessionFromProfile(profile, server.allowInsecureCertificates)
    }

    /**
     * Sessions to try for Who's Watching promo images.
     * Prefer the live session (e.g. phone Manage Profiles without logout);
     * after Splash logout, try each saved profile on the current server in storage order
     * without calling [SessionManager.setSession].
     */
    suspend fun sessionsForProfilePickerPromo(): List<ServerSession> {
        sessionManager.currentSession()?.let { return listOf(it) }
        val server = sessionStorage.getServer() ?: return emptyList()
        return sessionStorage.getProfiles()
            .filter { it.serverUrl == server.url }
            .map { buildSessionFromProfile(it, server.allowInsecureCertificates) }
    }

    suspend fun updateServerUrl(
        serverUrl: String,
        allowInsecureCertificates: Boolean,
    ) {
        val resolved = testServerConnection(serverUrl, allowInsecureCertificates)
        sessionStorage.saveAllowInsecureCertificates(allowInsecureCertificates)
        httpClientProvider.ensureAllowInsecure(allowInsecureCertificates)
        sessionStorage.saveServer(
            SavedServer(
                url = resolved.url,
                name = resolved.url,
                allowInsecureCertificates = allowInsecureCertificates,
            ),
        )
        sessionManager.clearSession()
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }

    suspend fun restoreLastSession(): ServerSession? {
        val server = sessionStorage.getServer() ?: return null
        httpClientProvider.ensureAllowInsecure(server.allowInsecureCertificates)
        val profiles = sessionStorage.getProfiles().filter { it.serverUrl == server.url }
        if (profiles.isEmpty()) return null
        val lastActiveUserId = sessionStorage.getLastActiveProfileId(server.url)
        val profile = profiles.firstOrNull { it.userId == lastActiveUserId }
            ?: profiles.first()
        val session = buildSessionFromProfile(
            profile = profile,
            allowInsecureCertificates = server.allowInsecureCertificates,
        )
        sessionManager.setSession(session)
        return sessionManager.currentSession()
    }

    fun validateRestoredSessionInBackground(scope: CoroutineScope) {
        scope.launch {
            val session = sessionManager.currentSession() ?: return@launch
            runCatching { apiClient.validateSession(session) }
                .onSuccess { user ->
                    val activeSession = session.copy(user = user)
                    sessionManager.setSession(activeSession)
                    sessionStorage.saveProfile(
                        SavedProfile(
                            userId = user.id,
                            userName = user.name,
                            serverUrl = session.serverUrl,
                            accessToken = session.accessToken,
                            imageTag = user.primaryImageTag,
                            isAdministrator = user.policy?.isAdministrator == true,
                        ),
                    )
                }
                .onFailure { error ->
                    if (error is ClientRequestException && error.response.status == HttpStatusCode.Unauthorized) {
                        handleUnauthorizedFromNetwork()
                    }
                }
        }
    }

    private suspend fun requireAdminSession(): ServerSession {
        val session = sessionManager.currentSession() ?: error("No session")
        if (!canManageUserPolicies()) {
            error("Admin privileges required")
        }
        return session
    }

    private suspend fun ensureProfileLimitNotReached() {
        if (!canAddProfile()) {
            throw ProfileLimitReachedException()
        }
    }

    private suspend fun enrichProfileAdminFlag(profile: SavedProfile, server: SavedServer): SavedProfile {
        val session = buildSessionFromProfile(
            profile = profile,
            allowInsecureCertificates = server.allowInsecureCertificates,
        )
        return runCatching {
            val user = apiClient.validateSession(session)
            val updated = profile.copy(
                userName = user.name,
                imageTag = user.primaryImageTag,
                isAdministrator = user.policy?.isAdministrator == true,
            )
            if (updated != profile) {
                sessionStorage.saveProfile(updated)
            }
            updated
        }.getOrDefault(profile)
    }

    private suspend fun buildSessionFromProfile(
        profile: SavedProfile,
        allowInsecureCertificates: Boolean,
    ): ServerSession {
        val deviceId = sessionStorage.getDeviceId()
        return ServerSession(
            serverUrl = profile.serverUrl,
            accessToken = profile.accessToken,
            user = UserDto(
                id = profile.userId,
                name = profile.userName,
                primaryImageTag = profile.imageTag,
            ),
            deviceId = deviceId,
            clientName = clientName,
            deviceName = deviceName,
            clientVersion = clientVersion,
            allowInsecureCertificates = allowInsecureCertificates,
        )
    }

    private fun sortProfilesForDisplay(profiles: List<SavedProfile>): List<SavedProfile> {
        return profiles.sortedWith(
            compareByDescending<SavedProfile> { it.isAdministrator }
                .thenBy { it.userName.lowercase() },
        )
    }
}

data class ResolvedServerConnection(
    val url: String,
    val info: PublicSystemInfo,
)

class SessionExpiredException : Exception()

class AdminRequiredException : Exception()

class ProfileLimitReachedException : Exception()

data class SavedProfileRemovalResult(
    val removedProfile: SavedProfile,
    val wasActiveProfile: Boolean,
)
