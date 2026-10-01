package com.finstream.shared.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Bridge from the shared HttpClient (and ExoPlayer stream errors) to [com.finstream.shared.repository.AuthRepository].
 * Registered once when AuthRepository is constructed.
 */
object SessionUnauthorizedHandler {
    @Volatile
    private var onUnauthorized: (suspend () -> Unit)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun register(handler: suspend () -> Unit) {
        onUnauthorized = handler
    }

    fun notifyUnauthorized() {
        val handler = onUnauthorized ?: return
        scope.launch { handler() }
    }
}
