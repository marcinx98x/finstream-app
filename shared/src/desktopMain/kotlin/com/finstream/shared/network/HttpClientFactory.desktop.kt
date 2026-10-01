package com.finstream.shared.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.cio.endpoint

actual fun createPlatformHttpClient(allowInsecureCertificates: Boolean): HttpClient {
    return HttpClient(CIO) {
        engine {
            requestTimeout = 60_000
            endpoint {
                connectTimeout = 30_000
                socketTimeout = 60_000
            }
            if (allowInsecureCertificates) {
                https {
                    trustManager = null
                }
            }
        }
    }
}

actual fun isHttpDebugLoggingEnabled(): Boolean =
    System.getProperty("finstream.http.debug", "false").equals("true", ignoreCase = true)

