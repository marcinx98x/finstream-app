package com.finstream.shared.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

private const val HTTP_DISK_CACHE_BYTES = 40L * 1024L * 1024L

private fun OkHttpClient.Builder.applyFinStreamTimeouts(): OkHttpClient.Builder =
    connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)

private fun OkHttpClient.Builder.applyFinStreamCache(): OkHttpClient.Builder {
    return cache(Cache(AndroidHttpDiskCache.resolve(), HTTP_DISK_CACHE_BYTES))
}

private fun OkHttpClient.Builder.applyCleartextLanGuard(): OkHttpClient.Builder =
    addInterceptor(Interceptor { chain ->
        val request = chain.request()
        if (request.isHttps) {
            return@Interceptor chain.proceed(request)
        }
        val host = request.url.host
        if (!isCleartextHostAllowed(host)) {
            throw IOException(
                "Cleartext HTTP is only allowed for private LAN / localhost (blocked: $host)",
            )
        }
        chain.proceed(request)
    })

actual fun createPlatformHttpClient(allowInsecureCertificates: Boolean): HttpClient {
    val okHttpClient = if (allowInsecureCertificates) {
        val trustAllCerts = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            },
        )
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, trustAllCerts, SecureRandom())
        OkHttpClient.Builder()
            .applyFinStreamTimeouts()
            .applyFinStreamCache()
            .applyCleartextLanGuard()
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    } else {
        OkHttpClient.Builder()
            .applyFinStreamTimeouts()
            .applyFinStreamCache()
            .applyCleartextLanGuard()
            .build()
    }

    return HttpClient(OkHttp) {
        engine {
            preconfigured = okHttpClient
        }
    }
}

actual fun isHttpDebugLoggingEnabled(): Boolean =
    try {
        val app = Class.forName("android.app.ActivityThread")
            .getMethod("currentApplication")
            .invoke(null) as? android.content.Context
        val info = app?.applicationInfo
        info != null && (info.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    } catch (_: Throwable) {
        false
    }
