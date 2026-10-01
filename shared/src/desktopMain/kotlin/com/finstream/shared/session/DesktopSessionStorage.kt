package com.finstream.shared.session

import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.DevDefaults
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class DesktopSessionStorage(
    private val json: Json = Json { ignoreUnknownKeys = true },
) : SessionStorage, AppSettingsStorage {
    private val mutex = Mutex()
    private val storageDir = File(System.getProperty("user.home"), ".finstream")
    private val serverFile = File(storageDir, "server.json")
    private val profilesFile = File(storageDir, "profiles.json")
    private val lastActiveProfileFile = File(storageDir, "last_active_profile.json")
    private val deviceIdFile = File(storageDir, "device_id.txt")
    private val settingsFile = File(storageDir, "settings.json")
    private val appSettingsFile = File(storageDir, "app_settings.json")
    private val tokenCrypto = DesktopAccessTokenCrypto(storageDir)

    init {
        storageDir.mkdirs()
    }

    override suspend fun saveServer(server: SavedServer) = mutex.withLock {
        serverFile.writeText(json.encodeToString(server))
    }

    override suspend fun getServer(): SavedServer? = mutex.withLock {
        if (!serverFile.exists()) return null
        runCatching { json.decodeFromString<SavedServer>(serverFile.readText()) }.getOrNull()
    }

    override suspend fun saveProfile(profile: SavedProfile) = mutex.withLock {
        val sealed = profile.copy(accessToken = tokenCrypto.seal(profile.accessToken))
        val profiles = getProfilesInternalRaw().toMutableList()
        val index = profiles.indexOfFirst {
            it.userId == profile.userId && it.serverUrl == profile.serverUrl
        }
        if (index >= 0) {
            profiles[index] = sealed
        } else {
            profiles += sealed
        }
        profilesFile.writeText(json.encodeToString(profiles))
    }

    override suspend fun getProfiles(): List<SavedProfile> = mutex.withLock {
        val raw = getProfilesInternalRaw()
        var needsRewrite = false
        val opened = raw.map { profile ->
            if (profile.accessToken.isNotBlank() && !profile.accessToken.startsWith("enc1:")) {
                needsRewrite = true
            }
            profile.copy(accessToken = tokenCrypto.open(profile.accessToken))
        }
        if (needsRewrite) {
            profilesFile.writeText(
                json.encodeToString(
                    opened.map { it.copy(accessToken = tokenCrypto.seal(it.accessToken)) },
                ),
            )
        }
        opened
    }

    override suspend fun saveLastActiveProfile(userId: String, serverUrl: String) = mutex.withLock {
        lastActiveProfileFile.writeText(json.encodeToString(LastActiveProfile(userId, serverUrl)))
    }

    override suspend fun getLastActiveProfileId(serverUrl: String): String? = mutex.withLock {
        if (!lastActiveProfileFile.exists()) return null
        val stored = runCatching {
            json.decodeFromString<LastActiveProfile>(lastActiveProfileFile.readText())
        }.getOrNull() ?: return null
        if (stored.serverUrl != serverUrl) return null
        stored.userId
    }

    private fun getProfilesInternalRaw(): List<SavedProfile> {
        if (!profilesFile.exists()) return emptyList()
        return runCatching { json.decodeFromString<List<SavedProfile>>(profilesFile.readText()) }
            .getOrDefault(emptyList())
    }

    override suspend fun removeProfile(userId: String, serverUrl: String) = mutex.withLock {
        val profiles = getProfilesInternalRaw().filterNot { it.userId == userId && it.serverUrl == serverUrl }
        profilesFile.writeText(json.encodeToString(profiles))
    }

    override suspend fun getDeviceId(): String = mutex.withLock {
        if (deviceIdFile.exists()) return deviceIdFile.readText()
        val id = UUID.randomUUID().toString()
        deviceIdFile.writeText(id)
        id
    }

    override suspend fun saveAllowInsecureCertificates(allow: Boolean) = mutex.withLock {
        settingsFile.writeText("""{"allowInsecure":$allow}""")
    }

    override suspend fun getAllowInsecureCertificates(): Boolean = mutex.withLock {
        if (!settingsFile.exists()) return false
        settingsFile.readText().contains("true")
    }

    override suspend fun getTmdbApiKey(): String = mutex.withLock {
        DevDefaults.tmdbApiKey(readAppSettings().tmdbApiKey)
    }

    override suspend fun setTmdbApiKey(key: String) = mutex.withLock {
        storageDir.mkdirs()
        val current = readAppSettings()
        appSettingsFile.writeText(json.encodeToString(current.copy(tmdbApiKey = key.trim())))
    }

    override suspend fun getPlaybackSettings(): com.finstream.shared.settings.StoredPlaybackSettings = mutex.withLock {
        val settings = readAppSettings()
        val maxResolution = settings.maxPlaybackResolution?.let {
            com.finstream.shared.settings.MaxPlaybackResolution.fromName(it)
        } ?: com.finstream.shared.settings.MaxPlaybackResolution.fromLegacyQualityName(
            settings.streamingQuality,
        )
        com.finstream.shared.settings.StoredPlaybackSettings(
            maxResolution = maxResolution,
            playbackMode = com.finstream.shared.settings.PlaybackMode.fromName(settings.playbackMode),
            defaultAudioLanguage = com.finstream.shared.settings.DefaultAudioLanguage.fromName(settings.defaultAudioLanguage),
            defaultSubtitlePreference = com.finstream.shared.settings.DefaultSubtitlePreference.fromName(settings.defaultSubtitlePreference),
            autoplayNextEpisode = settings.autoplayNextEpisode,
            startupIntroEnabled = settings.startupIntroEnabled,
            videoEngine = com.finstream.shared.settings.VideoEngine.fromName(settings.videoEngine),
            audioLeveling = com.finstream.shared.settings.AudioLeveling.fromName(settings.audioLeveling),
            matchFrameRate = settings.matchFrameRate,
            screensaverTimeoutMinutes = settings.screensaverTimeoutMinutes,
        )
    }

    override suspend fun setPlaybackSettings(settings: com.finstream.shared.settings.StoredPlaybackSettings) = mutex.withLock {
        storageDir.mkdirs()
        val current = readAppSettings()
        appSettingsFile.writeText(
            json.encodeToString(
                current.copy(
                    maxPlaybackResolution = settings.maxResolution.name,
                    streamingQuality = null,
                    playbackMode = settings.playbackMode.name,
                    defaultAudioLanguage = settings.defaultAudioLanguage.name,
                    defaultSubtitlePreference = settings.defaultSubtitlePreference.name,
                    autoplayNextEpisode = settings.autoplayNextEpisode,
                    startupIntroEnabled = settings.startupIntroEnabled,
                    videoEngine = settings.videoEngine.name,
                    audioLeveling = settings.audioLeveling.name,
                    matchFrameRate = settings.matchFrameRate,
                    screensaverTimeoutMinutes = settings.screensaverTimeoutMinutes,
                ),
            ),
        )
    }

    override suspend fun getBrowseTabConfiguration(userId: String): com.finstream.shared.settings.BrowseTabConfiguration? =
        mutex.withLock {
            readAppSettings().browseConfigs[userId]
        }

    override suspend fun setBrowseTabConfiguration(
        userId: String,
        configuration: com.finstream.shared.settings.BrowseTabConfiguration,
    ) = mutex.withLock {
        storageDir.mkdirs()
        val current = readAppSettings()
        appSettingsFile.writeText(
            json.encodeToString(
                current.copy(
                    browseConfigs = current.browseConfigs + (userId to configuration),
                ),
            ),
        )
    }

    override suspend fun getProfilePickerPromo(
        serverUrl: String,
    ): com.finstream.shared.settings.CachedProfilePickerPromo? = mutex.withLock {
        val normalized = serverUrl.trim().trimEnd('/')
        readAppSettings().profilePickerPromos[normalized]
    }

    override suspend fun setProfilePickerPromo(
        promo: com.finstream.shared.settings.CachedProfilePickerPromo,
    ) = mutex.withLock {
        storageDir.mkdirs()
        val current = readAppSettings()
        val normalized = promo.serverUrl.trim().trimEnd('/')
        appSettingsFile.writeText(
            json.encodeToString(
                current.copy(
                    profilePickerPromos = current.profilePickerPromos + (
                        normalized to promo.copy(serverUrl = normalized)
                        ),
                ),
            ),
        )
    }

    override suspend fun getAppLanguageCode(): String = mutex.withLock {
        readAppSettings().appLanguage
            ?: com.finstream.shared.i18n.AppLanguage.ENGLISH.code
    }

    override suspend fun setAppLanguageCode(code: String) = mutex.withLock {
        storageDir.mkdirs()
        val current = readAppSettings()
        appSettingsFile.writeText(json.encodeToString(current.copy(appLanguage = code)))
    }

    private fun readAppSettings(): DesktopAppSettings {
        if (!appSettingsFile.exists()) return DesktopAppSettings()
        return runCatching {
            json.decodeFromString<DesktopAppSettings>(appSettingsFile.readText())
        }.getOrDefault(DesktopAppSettings())
    }
}

@kotlinx.serialization.Serializable
private data class LastActiveProfile(
    val userId: String,
    val serverUrl: String,
)

@kotlinx.serialization.Serializable
private data class DesktopAppSettings(
    val tmdbApiKey: String = "",
    val maxPlaybackResolution: String? = null,
    val streamingQuality: String? = null,
    val playbackMode: String = com.finstream.shared.settings.PlaybackMode.AUTO.name,
    val defaultAudioLanguage: String = com.finstream.shared.settings.DefaultAudioLanguage.POLISH.name,
    val defaultSubtitlePreference: String = com.finstream.shared.settings.DefaultSubtitlePreference.OFF.name,
    val autoplayNextEpisode: Boolean = true,
    val startupIntroEnabled: Boolean = false,
    val videoEngine: String = com.finstream.shared.settings.VideoEngine.AUTO.name,
    val audioLeveling: String = com.finstream.shared.settings.AudioLeveling.LIGHT.name,
    val matchFrameRate: Boolean = false,
    val screensaverTimeoutMinutes: Int = com.finstream.shared.settings.DEFAULT_SCREENSAVER_TIMEOUT_MINUTES,
    val browseConfigs: Map<String, com.finstream.shared.settings.BrowseTabConfiguration> = emptyMap(),
    val profilePickerPromos: Map<String, com.finstream.shared.settings.CachedProfilePickerPromo> = emptyMap(),
    val appLanguage: String? = null,
)
