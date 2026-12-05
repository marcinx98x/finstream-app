package com.finstream.shared.testing

import com.finstream.shared.network.SessionUnauthorizedHandler
import com.finstream.shared.network.SkipActiveSessionExpiry
import com.finstream.shared.network.createJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.delay

typealias MockResponder = suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData

fun createMockJsonClient(
    expectSuccess: Boolean = true,
    responder: MockResponder,
): HttpClient =
    HttpClient(MockEngine) {
        this.expectSuccess = expectSuccess
        engine {
            addHandler { request -> responder(request) }
        }
        install(ContentNegotiation) {
            json(createJson())
        }
        HttpResponseValidator {
            validateResponse { response ->
                if (response.status != HttpStatusCode.Unauthorized) return@validateResponse
                if (response.call.attributes.contains(SkipActiveSessionExpiry)) return@validateResponse
                val path = response.call.request.url.encodedPath
                if (path.contains("AuthenticateByName", ignoreCase = true)) return@validateResponse
                SessionUnauthorizedHandler.notifyUnauthorized()
            }
        }
    }

fun jsonOk(body: String): MockResponder = { _ ->
    respond(
        content = ByteReadChannel(body),
        status = HttpStatusCode.OK,
        headers = headersOf(HttpHeaders.ContentType, "application/json"),
    )
}

fun delayedJsonOk(body: String, delayMs: Long): MockResponder = { _ ->
    delay(delayMs)
    respond(
        content = ByteReadChannel(body),
        status = HttpStatusCode.OK,
        headers = headersOf(HttpHeaders.ContentType, "application/json"),
    )
}

fun statusOnly(status: HttpStatusCode): MockResponder = { _ ->
    respondError(status)
}

fun connectionReset(): MockResponder = { _ ->
    error("Connection reset by peer (simulated)")
}
