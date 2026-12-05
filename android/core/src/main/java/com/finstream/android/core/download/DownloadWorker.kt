package com.finstream.android.core.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlin.math.roundToInt

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {

    private val store: DownloadStore by inject()
    private val downloadRepository: DownloadRepository by inject()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val itemId = inputData.getString(KEY_ITEM_ID) ?: return@withContext Result.failure()
        val userId = inputData.getString(KEY_USER_ID).orEmpty()
        val serverUrl = inputData.getString(KEY_SERVER_URL).orEmpty()
        if (userId.isBlank() || serverUrl.isBlank()) return@withContext Result.failure()

        val entry = store.get(itemId, userId, serverUrl) ?: return@withContext Result.failure()
        if (!downloadRepository.assertWorkerMayRun(entry)) {
            store.update(itemId, userId, serverUrl) {
                it.copy(
                    status = DownloadStatus.Failed,
                    errorMessage = "Downloads not allowed for this account",
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            return@withContext Result.failure()
        }

        ensureChannel()
        runCatching { setForeground(createForegroundInfo(entry.title, 0, indeterminate = true)) }

        store.update(itemId, userId, serverUrl) {
            it.copy(
                status = DownloadStatus.Downloading,
                progressPercent = 0,
                errorMessage = null,
                updatedAtMillis = System.currentTimeMillis(),
            )
        }

        var lastNotifAt = 0L
        var lastNotifBytes = 0L

        if (runAttemptCount > MAX_ATTEMPTS) {
            store.update(itemId, userId, serverUrl) {
                it.copy(
                    status = DownloadStatus.Failed,
                    errorMessage = "Too many retries",
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            return@withContext Result.failure()
        }

        try {
            val resolved = downloadRepository.resolveDownloadUrl(itemId)
            val mediaName = "media.${resolved.fileExtension}"
            val dir = store.itemDirectory(entry)
            val tempFile = File(dir, "$mediaName.part")
            val destFile = File(dir, mediaName)
            // Keep .part across retries so Range resume can continue multi-GB downloads.

            downloadToFile(resolved.url, tempFile) { percent, downloaded, total ->
                store.update(itemId, userId, serverUrl) {
                    it.copy(
                        status = DownloadStatus.Downloading,
                        progressPercent = percent,
                        bytesDownloaded = downloaded,
                        totalBytes = total,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                }
                setProgress(
                    workDataOf(
                        KEY_PROGRESS to percent,
                        KEY_ITEM_ID to itemId,
                        KEY_BYTES to downloaded,
                    ),
                )
                val now = System.currentTimeMillis()
                val shouldUpdateNotif =
                    now - lastNotifAt >= NOTIF_THROTTLE_MS ||
                        downloaded - lastNotifBytes >= NOTIF_THROTTLE_BYTES
                if (shouldUpdateNotif) {
                    lastNotifAt = now
                    lastNotifBytes = downloaded
                    runCatching {
                        setForeground(
                            createForegroundInfo(
                                title = entry.title,
                                percent = percent,
                                indeterminate = total <= 0L,
                            ),
                        )
                    }
                }
            }

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            store.update(itemId, userId, serverUrl) {
                it.copy(
                    status = DownloadStatus.Done,
                    progressPercent = 100,
                    mediaFileName = mediaName,
                    bytesDownloaded = destFile.length(),
                    totalBytes = destFile.length(),
                    errorMessage = null,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            val doneEntry = store.get(itemId, userId, serverUrl) ?: entry
            downloadRepository.downloadPosterIfPossible(doneEntry)
            runCatching { notifyCompleted(entry.title) }
            Result.success()
        } catch (cancelled: CancellationException) {
            store.update(itemId, userId, serverUrl) {
                it.copy(
                    status = DownloadStatus.Cancelled,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            Result.failure()
        } catch (stopped: IllegalStateException) {
            if (stopped.message == "Cancelled" || isStopped) {
                store.update(itemId, userId, serverUrl) {
                    it.copy(
                        status = DownloadStatus.Cancelled,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                }
                Result.failure()
            } else {
                store.update(itemId, userId, serverUrl) {
                    it.copy(
                        status = DownloadStatus.Failed,
                        errorMessage = stopped.message ?: "Download failed",
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                }
                Result.failure()
            }
        } catch (error: SocketTimeoutException) {
            store.update(itemId, userId, serverUrl) {
                it.copy(
                    status = DownloadStatus.Failed,
                    errorMessage = error.message ?: "Timeout",
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            Result.retry()
        } catch (error: IOException) {
            store.update(itemId, userId, serverUrl) {
                it.copy(
                    status = DownloadStatus.Failed,
                    errorMessage = error.message ?: "Network error",
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            Result.retry()
        } catch (error: Exception) {
            store.update(itemId, userId, serverUrl) {
                it.copy(
                    status = DownloadStatus.Failed,
                    errorMessage = error.message ?: "Download failed",
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            Result.failure()
        }
    }

    private suspend fun downloadToFile(
        url: String,
        dest: File,
        onProgress: suspend (percent: Int, downloaded: Long, total: Long) -> Unit,
    ) {
        val existingBytes = if (dest.exists()) dest.length().coerceAtLeast(0L) else 0L
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "FinStream-Android")
            if (existingBytes > 0L) {
                setRequestProperty("Range", "bytes=$existingBytes-")
            }
        }
        try {
            val code = connection.responseCode
            val append = code == 206 && existingBytes > 0L
            if (code == 200 && existingBytes > 0L) {
                // Server ignored Range — restart cleanly.
                dest.delete()
            } else if (code !in 200..299) {
                error("HTTP $code")
            }
            val contentLength = connection.contentLengthLong.coerceAtLeast(0L)
            val total = when {
                append && contentLength > 0L -> existingBytes + contentLength
                !append && contentLength > 0L -> contentLength
                else -> 0L
            }
            var downloaded = if (append) existingBytes else 0L
            var lastReportedPercent = -1
            var lastReportedBytes = downloaded
            connection.inputStream.use { input ->
                java.io.FileOutputStream(dest, append || code == 206).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        if (isStopped) error("Cancelled")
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
                        val bytesDelta = downloaded - lastReportedBytes
                        if (percent != lastReportedPercent || bytesDelta >= PROGRESS_BYTES_STEP) {
                            lastReportedPercent = percent
                            lastReportedBytes = downloaded
                            onProgress(percent, downloaded, total)
                        }
                    }
                }
            }
            onProgress(100, downloaded, if (total > 0L) total else downloaded)
        } finally {
            connection.disconnect()
        }
    }

    private fun createForegroundInfo(title: String, percent: Int, indeterminate: Boolean): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("FinStream")
            .setContentText(title)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, indeterminate)
            .build()
        val id = NOTIFICATION_ID_BASE + (title.hashCode() and 0xFFFF)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    private fun notifyCompleted(title: String) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("FinStream")
            .setContentText(title)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_DONE_BASE + (title.hashCode() and 0xFFFF), notification)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW),
        )
    }

    companion object {
        const val KEY_ITEM_ID = "itemId"
        const val KEY_USER_ID = "userId"
        const val KEY_SERVER_URL = "serverUrl"
        const val KEY_PROGRESS = "progress"
        const val KEY_BYTES = "bytes"
        const val TAG = "finstream_download"
        private const val CHANNEL_ID = "finstream_downloads"
        private const val NOTIFICATION_ID_BASE = 41000
        private const val NOTIFICATION_DONE_BASE = 42000
        private const val PROGRESS_BYTES_STEP = 256L * 1024L
        private const val NOTIF_THROTTLE_MS = 1_000L
        private const val MAX_ATTEMPTS = 5
        private const val NOTIF_THROTTLE_BYTES = 1L * 1024L * 1024L
    }
}
