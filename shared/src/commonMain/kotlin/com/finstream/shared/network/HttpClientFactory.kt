package com.finstream.shared.network

import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.AttributeKey
import kotlinx.serialization.json.Json

/**
 * Cast shadow requests use another DeviceId on a saved profile token.
 * A 401 there must not clear the profile that is actually signed in.
 * Also set on TMDB / non-Jellyfin calls that share the same [HttpClient].
 */
internal val SkipActiveSessionExpiry: AttributeKey<Unit> = AttributeKey("SkipActiveSessionExpiry")

expect fun createPlatformHttpClient(allowInsecureCertificates: Boolean): HttpClient

/** True when verbose HTTP logs are allowed (debug builds). */
expect fun isHttpDebugLoggingEnabled(): Boolean

fun createJson(): Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
    explicitNulls = false
}

internal fun redactHttpLogMessage(message: String): String {
    var redacted = message
    redacted = AUTHORIZATION_REGEX.replace(redacted, "$1***")
    redacted = API_KEY_REGEX.replace(redacted, "$1***")
    redacted = EMBY_TOKEN_REGEX.replace(redacted, "$1***")
    return redacted
}

private val AUTHORIZATION_REGEX =
    Regex("""(?i)(Authorization\s*[:=]\s*(?:Bearer\s+)?)(\S+)""")
private val API_KEY_REGEX =
    Regex("""(?i)(api_key=)([^&\s"']+)""")
private val EMBY_TOKEN_REGEX =
    Regex("""(?i)(X-Emby-Token\s*[:=]\s*)(\S+)""")

fun createHttpClient(allowInsecureCertificates: Boolean = false): HttpClient {
    return createPlatformHttpClient(allowInsecureCertificates).config {
        expectSuccess = true
        install(WebSockets)
        install(ContentNegotiation) {
            json(createJson())
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 45_000
            socketTimeoutMillis = 45_000
        }
        install(HttpRequestRetry) {
            maxRetries = 2
            retryIf { request, response ->
                request.method == HttpMethod.Get && response.status.value in 500..599
            }
            retryOnExceptionIf { request, cause ->
                request.method == HttpMethod.Get &&
                    (cause is ConnectTimeoutException || cause.message?.contains("timeout", ignoreCase = true) == true)
            }
            exponentialDelay(base = 500.0, maxDelayMs = 3_000L)
        }
        HttpResponseValidator {
            validateResponse { response ->
                if (response.status != HttpStatusCode.Unauthorized) return@validateResponse
                if (response.call.attributes.contains(SkipActiveSessionExpiry)) return@validateResponse
                val path = response.call.request.url.encodedPath
                if (path.contains("AuthenticateByName", ignoreCase = true)) return@validateResponse
                SessionUnauthorizedHandler.notifyUnauthorized(
                    requestUrl = response.call.request.url.toString(),
                )
            }
        }
        if (isHttpDebugLoggingEnabled()) {
            install(Logging) {
                logger = object : Logger {
                    override fun log(message: String) {
                        println("[FinStream] ${redactHttpLogMessage(message)}")
                    }
                }
                level = LogLevel.INFO
            }
        }
    }
}
