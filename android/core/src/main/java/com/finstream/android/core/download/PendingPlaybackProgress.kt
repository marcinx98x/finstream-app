package com.finstream.android.core.download

import kotlinx.serialization.Serializable

@Serializable
data class PendingPlaybackProgress(
    val itemId: String,
    val positionTicks: Long,
    val userId: String = "",
    val serverUrl: String = "",
    val updatedAtMillis: Long = 0,
) {
    fun hasOwner(): Boolean = userId.isNotBlank() && serverUrl.isNotBlank()

    fun matchesOwner(userId: String, serverUrl: String): Boolean =
        hasOwner() &&
            this.userId == userId &&
            normalizeDownloadServerUrl(this.serverUrl) == normalizeDownloadServerUrl(serverUrl)
}

@Serializable
data class PendingPlaybackProgressIndex(
    val schemaVersion: Int = SCHEMA_VERSION,
    val entries: List<PendingPlaybackProgress> = emptyList(),
) {
    companion object {
        const val SCHEMA_VERSION = 2
    }
}
