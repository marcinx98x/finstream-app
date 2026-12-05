package com.finstream.android.core.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

class AppUpdateChecker(
    private val config: AppUpdateConfig,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun check(): AppUpdateUiStatus = withContext(Dispatchers.IO) {
        runCatching {
            val body = fetchText(config.manifestUrl)
            val manifest = json.decodeFromString(AppUpdateManifest.serializer(), body)
            val remote = when (config.channel) {
                AppUpdateChannel.Mobile -> manifest.mobile
                AppUpdateChannel.Tv -> manifest.tv
            } ?: return@runCatching AppUpdateUiStatus.Error("Update channel missing in latest.json")

            if (remote.versionCode > config.localVersionCode) {
                AppUpdateUiStatus.Available(remote)
            } else {
                AppUpdateUiStatus.UpToDate
            }
        }.getOrElse { error ->
            AppUpdateUiStatus.Error(error.message ?: "Update check failed")
        }
    }

    private fun fetchText(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "FinStream-Android")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
