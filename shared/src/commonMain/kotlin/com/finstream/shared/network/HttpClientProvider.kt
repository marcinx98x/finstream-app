package com.finstream.shared.network

import io.ktor.client.HttpClient
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds the shared [HttpClient] and recreates it when SSL trust mode changes.
 * Start with secure mode; call [ensureAllowInsecure] before talking to a server
 * whose certificate policy differs from the current client.
 */
class HttpClientProvider(
    initialAllowInsecure: Boolean = false,
) {
    private val mutex = Mutex()
    private var allowInsecure: Boolean = initialAllowInsecure
    private var clientInternal: HttpClient = createHttpClient(initialAllowInsecure)

    val client: HttpClient
        get() = clientInternal

    suspend fun ensureAllowInsecure(allow: Boolean) {
        mutex.withLock {
            if (allow == allowInsecure) return
            val previous = clientInternal
            clientInternal = createHttpClient(allow)
            allowInsecure = allow
            previous.close()
        }
    }
}
