package com.finstream.shared.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Bridge from the shared HttpClient (and ExoPlayer stream errors) to [com.finstream.shared.repository.AuthRepository].
 * Registered once when AuthRepository is constructed.
 *
 * Only Jellyfin requests against the active session URL may clear the session — TMDB / other hosts must not.
 */
object SessionUnauthorizedHandler {
    @Volatile
    private var onUnauthorized: (suspend () -> Unit)? = null

    @Volatile
    private var jellyfinServerUrl: String? = null

    @Volatile
    private var accessToken: String? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun register(handler: suspend () -> Unit) {
        onUnauthorized = handler
    }

    /** Keep in sync with [com.finstream.shared.session.SessionManager] so stale 401s are ignored. */
    fun updateActiveSession(serverUrl: String?, token: String?) {
        jellyfinServerUrl = serverUrl?.trim()?.trimEnd('/')
        accessToken = token?.takeIf { it.isNotBlank() }
    }

    fun clearActiveSession() {
        jellyfinServerUrl = null
        accessToken = null
    }

    /**
     * True when [requestUrl] targets the active Jellyfin server (path may follow).
     * Returns false when no session is registered (avoid logging out on stray 401s).
     */
    fun shouldExpireForUrl(requestUrl: String): Boolean {
        val expected = jellyfinServerUrl ?: return false
        val normalizedRequest = requestUrl.trim().substringBefore('?').trimEnd('/')
        if (normalizedRequest.startsWith(expected, ignoreCase = true)) return true
        // Compare host:port when schemes differ (http vs https) after resolveReachableServerUrl.
        val expectedHost = hostPortOf(expected) ?: return false
        val requestHost = hostPortOf(normalizedRequest) ?: return false
        return expectedHost.equals(requestHost, ignoreCase = true)
    }

    fun notifyUnauthorized(requestUrl: String? = null) {
        if (requestUrl != null && !shouldExpireForUrl(requestUrl)) return
        val handler = onUnauthorized ?: return
        scope.launch { handler() }
    }

    /** @deprecated Prefer [notifyUnauthorized] with the request URL. */
    fun notifyUnauthorized() {
        notifyUnauthorized(requestUrl = jellyfinServerUrl)
    }

    private fun hostPortOf(url: String): String? {
        val withoutScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (withoutScheme.isEmpty()) return null
        return withoutScheme.substringBefore('/').takeIf { it.isNotBlank() }
    }
}
