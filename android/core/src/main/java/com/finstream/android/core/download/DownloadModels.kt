package com.finstream.android.core.download

import kotlinx.serialization.Serializable

@Serializable
enum class DownloadStatus {
    Queued,
    Downloading,
    Done,
    Failed,
    Cancelled,
}

@Serializable
data class DownloadEntry(
    val itemId: String,
    val title: String,
    val type: String,
    /** Jellyfin user that owns this download. Empty = legacy / orphan. */
    val userId: String = "",
    /** Server URL for the owning session (normalized on write). Empty = legacy / orphan. */
    val serverUrl: String = "",
    val seriesId: String? = null,
    val seriesName: String? = null,
    val seasonId: String? = null,
    val seasonName: String? = null,
    val episodeIndex: Int? = null,
    val status: DownloadStatus = DownloadStatus.Queued,
    val progressPercent: Int = 0,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long = 0,
    val mediaFileName: String? = null,
    val posterFileName: String? = null,
    val errorMessage: String? = null,
    val updatedAtMillis: Long = 0,
    /** Last known playback position for offline / Downloads resume. */
    val lastPlaybackPositionTicks: Long = 0,
) {
    fun hasOwner(): Boolean = userId.isNotBlank() && serverUrl.isNotBlank()

    fun matchesOwner(userId: String, serverUrl: String): Boolean =
        hasOwner() &&
            this.userId == userId &&
            normalizeDownloadServerUrl(this.serverUrl) == normalizeDownloadServerUrl(serverUrl)
}

@Serializable
data class DownloadIndex(
    val schemaVersion: Int = SCHEMA_VERSION,
    val entries: List<DownloadEntry> = emptyList(),
) {
    companion object {
        const val SCHEMA_VERSION = 2
    }
}

fun DownloadEntry.progressLabel(): String = when (status) {
    DownloadStatus.Queued -> "Queued"
    DownloadStatus.Downloading -> when {
        totalBytes > 0L -> "$progressPercent%"
        bytesDownloaded > 0L -> formatDownloadedBytes(bytesDownloaded)
        else -> "…"
    }
    DownloadStatus.Done -> "Downloaded"
    DownloadStatus.Failed -> errorMessage ?: "Failed"
    DownloadStatus.Cancelled -> "Cancelled"
}

fun formatDownloadedBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format("%.2f GB", gb)
}

fun normalizeDownloadServerUrl(url: String): String =
    url.trim().trimEnd('/')

fun downloadServerDirName(serverUrl: String): String {
    val normalized = normalizeDownloadServerUrl(serverUrl)
    return Integer.toHexString(normalized.hashCode())
}
