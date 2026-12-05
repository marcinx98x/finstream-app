package com.finstream.shared.session

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores Jellyfin access tokens in EncryptedSharedPreferences (Android Keystore-backed).
 * Profile metadata stays in DataStore without the live token.
 */
internal class AndroidAccessTokenStore(context: Context) {
    private val prefs: SharedPreferences = createPrefs(context)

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
        private const val TAG = "AccessTokenStore"

        private fun createPrefs(context: Context): SharedPreferences {
            fun build(): SharedPreferences =
                EncryptedSharedPreferences.create(
                    context,
                    PREFS_NAME,
                    MasterKey.Builder(context)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                        .build(),
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )

            return try {
                build()
            } catch (first: Throwable) {
                // Backup restore onto a device without the original Keystore key crashes create().
                Log.w(TAG, "Encrypted prefs unreadable; resetting $PREFS_NAME", first)
                runCatching {
                    context.deleteSharedPreferences(PREFS_NAME)
                }
                try {
                    build()
                } catch (second: Throwable) {
                    Log.e(TAG, "Encrypted prefs still failing; using plain fallback", second)
                    context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
                }
            }
        }
    }
}
