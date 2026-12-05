package com.finstream.shared.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.DevDefaults
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "finstream_session")

class AndroidSessionStorage(
    private val context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : SessionStorage, AppSettingsStorage {

    private val tokenStore = AndroidAccessTokenStore(context.applicationContext)

    override suspend fun saveServer(server: SavedServer) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SERVER_URL] = server.url
            prefs[KEY_SERVER_NAME] = server.name
            prefs[KEY_ALLOW_INSECURE] = server.allowInsecureCertificates
        }
    }

    override suspend fun getServer(): SavedServer? {
        val prefs = context.dataStore.data.first()
        val url = prefs[KEY_SERVER_URL] ?: return null
        return SavedServer(
            url = url,
            name = prefs[KEY_SERVER_NAME] ?: url,
            allowInsecureCertificates = prefs[KEY_ALLOW_INSECURE] ?: false,
        )
    }

    override suspend fun saveProfile(profile: SavedProfile) {
        tokenStore.put(profile.userId, profile.serverUrl, profile.accessToken)
        val stored = profile.copy(accessToken = AndroidAccessTokenStore.PLACEHOLDER)
        context.dataStore.edit { prefs ->
            val existing = decodeProfilesRaw(prefs[KEY_PROFILES]).toMutableList()
            val index = existing.indexOfFirst {
                it.userId == profile.userId && it.serverUrl == profile.serverUrl
            }
            if (index >= 0) {
                existing[index] = stored
            } else {
                existing += stored
            }
            prefs[KEY_PROFILES] = json.encodeToString(existing)
        }
    }

    override suspend fun getProfiles(): List<SavedProfile> {
        val prefs = context.dataStore.data.first()
        val raw = decodeProfilesRaw(prefs[KEY_PROFILES])
        var needsRewrite = false
        val hydrated = raw.map { profile ->
            val sealed = tokenStore.get(profile.userId, profile.serverUrl)
            when {
                !sealed.isNullOrBlank() -> profile.copy(accessToken = sealed)
                profile.accessToken.isNotBlank() &&
                    profile.accessToken != AndroidAccessTokenStore.PLACEHOLDER -> {
                    // Migrate plaintext token from older builds into EncryptedSharedPreferences.
                    tokenStore.put(profile.userId, profile.serverUrl, profile.accessToken)
                    needsRewrite = true
                    profile
                }
                else -> profile.copy(accessToken = "")
            }
        }
        if (needsRewrite) {
            context.dataStore.edit { editPrefs ->
                editPrefs[KEY_PROFILES] = json.encodeToString(
                    hydrated.map { it.copy(accessToken = AndroidAccessTokenStore.PLACEHOLDER) },
                )
            }
        }
        return hydrated
    }

    private fun decodeProfilesRaw(raw: String?): List<SavedProfile> {
        if (raw == null) return emptyList()
        return runCatching { json.decodeFromString<List<SavedProfile>>(raw) }.getOrDefault(emptyList())
    }

    override suspend fun removeProfile(userId: String, serverUrl: String) {
        tokenStore.remove(userId, serverUrl)
        context.dataStore.edit { prefs ->
            val profiles = decodeProfilesRaw(prefs[KEY_PROFILES])
                .filterNot { it.userId == userId && it.serverUrl == serverUrl }
            prefs[KEY_PROFILES] = json.encodeToString(profiles)
        }
    }

    override suspend fun saveLastActiveProfile(userId: String, serverUrl: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_ACTIVE_USER_ID] = userId
            prefs[KEY_LAST_ACTIVE_SERVER_URL] = serverUrl
        }
    }

    override suspend fun getLastActiveProfileId(serverUrl: String): String? {
        val prefs = context.dataStore.data.first()
        if (prefs[KEY_LAST_ACTIVE_SERVER_URL] != serverUrl) return null
        return prefs[KEY_LAST_ACTIVE_USER_ID]
    }

    override suspend fun getDeviceId(): String {
        context.dataStore.edit { prefs ->
            if (prefs[KEY_DEVICE_ID].isNullOrBlank()) {
                prefs[KEY_DEVICE_ID] = UUID.randomUUID().toString()
            }
        }
        return context.dataStore.data.first()[KEY_DEVICE_ID]
            ?: error("Device id missing after DataStore edit")
    }

    override suspend fun saveAllowInsecureCertificates(allow: Boolean) {
        context.dataStore.edit { it[KEY_ALLOW_INSECURE] = allow }
    }

    override suspend fun getAllowInsecureCertificates(): Boolean {
        return context.dataStore.data.first()[KEY_ALLOW_INSECURE] ?: false
    }

    override suspend fun getTmdbApiKey(): String {
        val stored = context.dataStore.data.first()[KEY_TMDB_API_KEY].orEmpty()
        return DevDefaults.tmdbApiKey(stored)
    }

    override suspend fun setTmdbApiKey(key: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_TMDB_API_KEY] = key.trim()
        }
    }

    override suspend fun getPlaybackSettings(): com.finstream.shared.settings.StoredPlaybackSettings {
        val prefs = context.dataStore.data.first()
        val maxResolution = prefs[KEY_MAX_PLAYBACK_RESOLUTION]?.let {
            com.finstream.shared.settings.MaxPlaybackResolution.fromName(it)
        } ?: com.finstream.shared.settings.MaxPlaybackResolution.fromLegacyQualityName(
            prefs[KEY_STREAMING_QUALITY],
        )
        return com.finstream.shared.settings.StoredPlaybackSettings(
            maxResolution = maxResolution,
            playbackMode = com.finstream.shared.settings.PlaybackMode.fromName(
                prefs[KEY_PLAYBACK_MODE],
            ),
            defaultAudioLanguage = com.finstream.shared.settings.DefaultAudioLanguage.fromName(
                prefs[KEY_DEFAULT_AUDIO_LANGUAGE],
            ),
            defaultSubtitlePreference = com.finstream.shared.settings.DefaultSubtitlePreference.fromName(
                prefs[KEY_DEFAULT_SUBTITLE_PREFERENCE],
            ),
            autoplayNextEpisode = prefs[KEY_AUTOPLAY_NEXT_EPISODE] ?: true,
            startupIntroEnabled = prefs[KEY_STARTUP_INTRO_ENABLED] ?: false,
            videoEngine = com.finstream.shared.settings.VideoEngine.fromName(
                prefs[KEY_VIDEO_ENGINE],
            ),
            audioLeveling = com.finstream.shared.settings.AudioLeveling.fromName(
                prefs[KEY_AUDIO_LEVELING],
            ),
            matchFrameRate = prefs[KEY_MATCH_FRAME_RATE] ?: false,
            screensaverTimeoutMinutes = prefs[KEY_SCREENSAVER_TIMEOUT_MINUTES]
                ?: com.finstream.shared.settings.DEFAULT_SCREENSAVER_TIMEOUT_MINUTES,
        )
    }

    override suspend fun setPlaybackSettings(settings: com.finstream.shared.settings.StoredPlaybackSettings) {
        context.dataStore.edit { prefs ->
            prefs[KEY_MAX_PLAYBACK_RESOLUTION] = settings.maxResolution.name
            prefs.remove(KEY_STREAMING_QUALITY)
            prefs[KEY_PLAYBACK_MODE] = settings.playbackMode.name
            prefs[KEY_DEFAULT_AUDIO_LANGUAGE] = settings.defaultAudioLanguage.name
            prefs[KEY_DEFAULT_SUBTITLE_PREFERENCE] = settings.defaultSubtitlePreference.name
            prefs[KEY_AUTOPLAY_NEXT_EPISODE] = settings.autoplayNextEpisode
            prefs[KEY_STARTUP_INTRO_ENABLED] = settings.startupIntroEnabled
            prefs[KEY_VIDEO_ENGINE] = settings.videoEngine.name
            prefs[KEY_AUDIO_LEVELING] = settings.audioLeveling.name
            prefs[KEY_MATCH_FRAME_RATE] = settings.matchFrameRate
            prefs[KEY_SCREENSAVER_TIMEOUT_MINUTES] = settings.screensaverTimeoutMinutes
        }
    }

    override suspend fun getBrowseTabConfiguration(userId: String): com.finstream.shared.settings.BrowseTabConfiguration? {
        val prefs = context.dataStore.data.first()
        val raw = prefs[browseConfigKey(userId)] ?: return null
        return runCatching {
            json.decodeFromString<com.finstream.shared.settings.BrowseTabConfiguration>(raw)
        }.getOrNull()
    }

    override suspend fun setBrowseTabConfiguration(
        userId: String,
        configuration: com.finstream.shared.settings.BrowseTabConfiguration,
    ) {
        context.dataStore.edit { prefs ->
            prefs[browseConfigKey(userId)] = json.encodeToString(configuration)
        }
    }

    override suspend fun getProfilePickerPromo(
        serverUrl: String,
    ): com.finstream.shared.settings.CachedProfilePickerPromo? {
        val prefs = context.dataStore.data.first()
        val raw = prefs[profilePickerPromoKey(serverUrl)] ?: return null
        return runCatching {
            json.decodeFromString<com.finstream.shared.settings.CachedProfilePickerPromo>(raw)
        }.getOrNull()
    }

    override suspend fun setProfilePickerPromo(
        promo: com.finstream.shared.settings.CachedProfilePickerPromo,
    ) {
        context.dataStore.edit { prefs ->
            prefs[profilePickerPromoKey(promo.serverUrl)] = json.encodeToString(promo)
        }
    }

    override suspend fun getAppLanguageCode(): String {
        return context.dataStore.data.first()[KEY_APP_LANGUAGE]
            ?: com.finstream.shared.i18n.AppLanguage.ENGLISH.code
    }

    override suspend fun setAppLanguageCode(code: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_APP_LANGUAGE] = code
        }
    }

    companion object {
        private val KEY_SERVER_URL = stringPreferencesKey("server_url")
        private val KEY_SERVER_NAME = stringPreferencesKey("server_name")
        private val KEY_PROFILES = stringPreferencesKey("profiles")
        private val KEY_LAST_ACTIVE_USER_ID = stringPreferencesKey("last_active_user_id")
        private val KEY_LAST_ACTIVE_SERVER_URL = stringPreferencesKey("last_active_server_url")
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
        private val KEY_ALLOW_INSECURE = booleanPreferencesKey("allow_insecure")
        private val KEY_TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        private val KEY_STREAMING_QUALITY = stringPreferencesKey("streaming_quality")
        private val KEY_MAX_PLAYBACK_RESOLUTION = stringPreferencesKey("max_playback_resolution")
        private val KEY_PLAYBACK_MODE = stringPreferencesKey("playback_mode")
        private val KEY_DEFAULT_AUDIO_LANGUAGE = stringPreferencesKey("default_audio_language")
        private val KEY_DEFAULT_SUBTITLE_PREFERENCE = stringPreferencesKey("default_subtitle_preference")
        private val KEY_AUTOPLAY_NEXT_EPISODE = booleanPreferencesKey("autoplay_next_episode")
        private val KEY_STARTUP_INTRO_ENABLED = booleanPreferencesKey("startup_intro_enabled")
        private val KEY_VIDEO_ENGINE = stringPreferencesKey("video_engine")
        private val KEY_AUDIO_LEVELING = stringPreferencesKey("audio_leveling")
        private val KEY_MATCH_FRAME_RATE = booleanPreferencesKey("match_frame_rate")
        private val KEY_SCREENSAVER_TIMEOUT_MINUTES = intPreferencesKey("screensaver_timeout_minutes")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")

        private fun browseConfigKey(userId: String) = stringPreferencesKey("browse_tab_config_$userId")

        private fun profilePickerPromoKey(serverUrl: String): Preferences.Key<String> {
            val normalized = serverUrl.trim().trimEnd('/')
            return stringPreferencesKey("profile_picker_promo_${normalized.hashCode()}")
        }
    }
}
