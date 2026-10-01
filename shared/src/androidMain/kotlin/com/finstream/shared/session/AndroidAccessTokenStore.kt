package com.finstream.shared.session

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores Jellyfin access tokens in EncryptedSharedPreferences (Android Keystore-backed).
 * Profile metadata stays in DataStore without the live token.
 */
internal class AndroidAccessTokenStore(context: Context) {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        PREFS_NAME,
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun put(userId: String, serverUrl: String, accessToken: String) {
        if (accessToken.isBlank() || accessToken == PLACEHOLDER) return
        prefs.edit().putString(key(userId, serverUrl), accessToken).apply()
    }

    fun get(userId: String, serverUrl: String): String? =
        prefs.getString(key(userId, serverUrl), null)

    fun remove(userId: String, serverUrl: String) {
        prefs.edit().remove(key(userId, serverUrl)).apply()
    }

    private fun key(userId: String, serverUrl: String): String =
        "$userId|${serverUrl.trim().trimEnd('/')}"

    companion object {
        const val PLACEHOLDER = "__encrypted__"
        private const val PREFS_NAME = "finstream_access_tokens"
    }
}
