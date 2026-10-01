package com.finstream.shared.settings

import kotlinx.serialization.Serializable

interface AppSettingsStorage {
    suspend fun getTmdbApiKey(): String

    suspend fun setTmdbApiKey(key: String)

    suspend fun getPlaybackSettings(): StoredPlaybackSettings

    suspend fun setPlaybackSettings(settings: StoredPlaybackSettings)

    suspend fun getBrowseTabConfiguration(userId: String): BrowseTabConfiguration?

    suspend fun setBrowseTabConfiguration(userId: String, configuration: BrowseTabConfiguration)

    suspend fun getProfilePickerPromo(serverUrl: String): CachedProfilePickerPromo?

    suspend fun setProfilePickerPromo(promo: CachedProfilePickerPromo)

    suspend fun getAppLanguageCode(): String

    suspend fun setAppLanguageCode(code: String)
}

@Serializable
data class CachedProfilePickerPromo(
    val serverUrl: String,
    val title: String,
    val backdropUrl: String? = null,
    val logoUrl: String? = null,
)
