package com.finstream.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

const val DESKTOP_UPDATE_MANIFEST_URL =
    "https://github.com/marcinx98x/finstream-app/releases/latest/download/latest.json"

@Serializable
data class DesktopUpdateManifest(
    val desktop: DesktopUpdatePackageInfo? = null,
)

@Serializable
data class DesktopUpdatePackageInfo(
    val versionName: String,
    val msiUrl: String,
    val changelog: String = "",
)

sealed class DesktopUpdateUiStatus {
    data object Idle : DesktopUpdateUiStatus()
    data object Checking : DesktopUpdateUiStatus()
    data object UpToDate : DesktopUpdateUiStatus()
    data class Available(val info: DesktopUpdatePackageInfo) : DesktopUpdateUiStatus()
    data class Downloading(
        val info: DesktopUpdatePackageInfo,
        val progressPercent: Int,
    ) : DesktopUpdateUiStatus()
    data class Error(
        val message: String,
        val stringKey: com.finstream.shared.i18n.Strings.StringKey? = null,
    ) : DesktopUpdateUiStatus()
}

class DesktopUpdateChecker(
    private val localVersionName: String = DesktopAppVersion.current(),
    private val manifestUrl: String = DESKTOP_UPDATE_MANIFEST_URL,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun check(): DesktopUpdateUiStatus = withContext(Dispatchers.IO) {
        runCatching {
            val body = fetchText(manifestUrl)
            val manifest = json.decodeFromString(DesktopUpdateManifest.serializer(), body)
            val remote = manifest.desktop
                ?: return@runCatching DesktopUpdateUiStatus.Error(
                    message = com.finstream.shared.i18n.S(
                        com.finstream.shared.i18n.Strings.StringKey.UPDATE_CHANNEL_MISSING,
                    ),
                    stringKey = com.finstream.shared.i18n.Strings.StringKey.UPDATE_CHANNEL_MISSING,
                )
            if (DesktopAppVersion.isNewer(remote.versionName, localVersionName)) {
                DesktopUpdateUiStatus.Available(remote)
            } else {
                DesktopUpdateUiStatus.UpToDate
            }
        }.getOrElse { error ->
            DesktopUpdateUiStatus.Error(
                message = error.message ?: com.finstream.shared.i18n.S(
                    com.finstream.shared.i18n.Strings.StringKey.UPDATE_FAILED,
                ),
                stringKey = if (error.message == null) {
                    com.finstream.shared.i18n.Strings.StringKey.UPDATE_FAILED
                } else {
                    null
                },
            )
        }
    }

    private fun fetchText(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "FinStream-Desktop")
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

class DesktopUpdateDownloader {
    suspend fun download(
        info: DesktopUpdatePackageInfo,
        onProgress: (percent: Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(System.getProperty("java.io.tmpdir"), "finstream-updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val dest = File(dir, "FinStream-PC-${info.versionName}.msi")
        downloadToFile(info.msiUrl, dest, onProgress)
        dest
    }

    private fun downloadToFile(
        url: String,
        dest: File,
        onProgress: (percent: Int) -> Unit,
    ) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 180_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "FinStream-Desktop")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code")
            val total = connection.contentLengthLong.coerceAtLeast(0L)
            var downloaded = 0L
            var lastReportedPercent = -1
            connection.inputStream.use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val percent = if (total > 0L) {
                            ((downloaded.toDouble() / total.toDouble()) * 100.0)
                                .roundToInt()
                                .coerceIn(0, 100)
                        } else {
                            0
                        }
                        if (percent != lastReportedPercent) {
                            lastReportedPercent = percent
                            onProgress(percent)
                        }
                    }
                }
            }
            onProgress(100)
        } finally {
            connection.disconnect()
        }
    }
}

object DesktopUpdateInstaller {
    fun launchMsi(msiFile: File) {
        require(msiFile.isFile) { "MSI missing: ${msiFile.absolutePath}" }
        ProcessBuilder(
            "msiexec",
            "/i",
            msiFile.absolutePath,
            "/passive",
            "/norestart",
        ).start()
    }
}
