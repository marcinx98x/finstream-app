package com.finstream.desktop

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.request.prepareHead
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.net.InetSocketAddress
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

/**
 * VLC 3 cannot attach an arbitrary HTTP header. Jellyfin rejects a stream that
 * only carries api_key, so playback goes through localhost and this proxy adds
 * the session Authorization header on every request, including HLS segments.
 *
 * Upstream uses the same Ktor CIO stack as the rest of the desktop app.
 */
internal class DesktopStreamProxy(
    streamUrl: String,
    private val authorizationHeader: String,
) : AutoCloseable {
    private val upstream = URI(streamUrl)
    private val origin = "${upstream.scheme}://${upstream.rawAuthority}"
    private val origins = ConcurrentHashMap.newKeySet<String>().apply { add(origin) }
    private val executor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "finstream-stream-proxy").apply { isDaemon = true }
    }
    private val httpClient = HttpClient(CIO) {
        expectSuccess = false
        followRedirects = true
        install(HttpTimeout) {
            connectTimeoutMillis = 20_000
            // Long-lived media streams — Ktor 3 rejects 0; use infinite sentinel.
            socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
        }
    }
    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private var localUrl: String? = null

    fun start(): String {
        check(localUrl == null) { "Stream proxy already started" }
        server.executor = executor
        server.createContext("/") { exchange -> forward(exchange) }
        server.start()
        val path = upstream.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val query = upstream.rawQuery?.let { "?$it" }.orEmpty()
        val url = "http://127.0.0.1:${server.address.port}$path$query"
        localUrl = url
        return url
    }

    override fun close() {
        runCatching { server.stop(0) }
        runCatching { httpClient.close() }
        executor.shutdownNow()
    }

    private fun forward(exchange: HttpExchange) {
        try {
            val requestPath = exchange.requestURI.let { uri ->
                buildString {
                    append(uri.rawPath ?: uri.path ?: "/")
                    uri.rawQuery?.let { append('?').append(it) }
                }
            }
            val upstreamUrl = origin + requestPath
            val isHead = exchange.requestMethod.equals("HEAD", ignoreCase = true)
            val range = exchange.requestHeaders.getFirst("Range")
            val accept = exchange.requestHeaders.getFirst("Accept")
            val userAgent = exchange.requestHeaders.getFirst("User-Agent") ?: "FinStream"

            runBlocking {
                if (isHead) {
                    httpClient.prepareHead(upstreamUrl) {
                        header(HttpHeaders.Authorization, authorizationHeader)
                        header(HttpHeaders.UserAgent, userAgent)
                        range?.let { header(HttpHeaders.Range, it) }
                        accept?.let { header(HttpHeaders.Accept, it) }
                    }.execute { response ->
                        rememberOrigin(response)
                        writeHeadersOnly(exchange, response)
                    }
                } else {
                    httpClient.prepareGet(upstreamUrl) {
                        header(HttpHeaders.Authorization, authorizationHeader)
                        header(HttpHeaders.UserAgent, userAgent)
                        range?.let { header(HttpHeaders.Range, it) }
                        accept?.let { header(HttpHeaders.Accept, it) }
                    }.execute { response ->
                        rememberOrigin(response)
                        val path = exchange.requestURI.path.orEmpty()
                        val contentType = response.headers[HttpHeaders.ContentType]
                        if (isPlaylist(path, contentType) && response.status.isSuccess()) {
                            val text = response.bodyAsText()
                            val body = rewritePlaylist(text).toByteArray(Charsets.UTF_8)
                            copyResponseHeaders(exchange, response, contentType ?: "application/vnd.apple.mpegurl")
                            exchange.sendResponseHeaders(
                                response.status.value,
                                if (body.isEmpty()) -1L else body.size.toLong(),
                            )
                            if (body.isNotEmpty()) {
                                exchange.responseBody.use { it.write(body) }
                            }
                        } else {
                            copyResponseHeaders(exchange, response, contentType)
                            val length = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
                            exchange.sendResponseHeaders(response.status.value, length)
                            response.bodyAsChannel().toInputStream().use { input ->
                                exchange.responseBody.use { output -> input.transferTo(output) }
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            runCatching { exchange.sendResponseHeaders(502, -1) }
        } finally {
            runCatching { exchange.close() }
        }
    }

    private fun writeHeadersOnly(exchange: HttpExchange, response: HttpResponse) {
        copyResponseHeaders(exchange, response, response.headers[HttpHeaders.ContentType])
        val length = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
        exchange.sendResponseHeaders(response.status.value, length)
    }

    private fun rememberOrigin(response: HttpResponse) {
        val url = response.call.request.url
        val hostPort = if (url.port == url.protocol.defaultPort || url.port <= 0) {
            url.host
        } else {
            "${url.host}:${url.port}"
        }
        origins.add("${url.protocol.name}://$hostPort")
    }

    private fun rewritePlaylist(text: String): String {
        val localOrigin = "http://127.0.0.1:${server.address.port}"
        var rewritten = text
        origins.forEach { upstreamOrigin ->
            rewritten = rewritten.replace(upstreamOrigin, localOrigin)
        }
        return rewritten
    }

    private fun copyResponseHeaders(
        exchange: HttpExchange,
        response: HttpResponse,
        contentType: String?,
    ) {
        contentType?.let { exchange.responseHeaders.add("Content-Type", it) }
        response.headers[HttpHeaders.ContentRange]?.let {
            exchange.responseHeaders.add("Content-Range", it)
        }
        response.headers[HttpHeaders.AcceptRanges]?.let {
            exchange.responseHeaders.add("Accept-Ranges", it)
        }
    }

    private fun isPlaylist(path: String, contentType: String?): Boolean {
        val file = path.substringBefore('?')
        if (file.endsWith(".m3u8", ignoreCase = true) || file.endsWith(".m3u", ignoreCase = true)) {
            return true
        }
        val type = contentType?.lowercase().orEmpty()
        return "mpegurl" in type
    }
}
