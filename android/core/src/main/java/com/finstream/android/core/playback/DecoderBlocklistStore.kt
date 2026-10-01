package com.finstream.android.core.playback

import android.content.Context
import android.util.Log

private const val TAG = "DecoderBlocklist"

/**
 * Codec fingerprints this device has already failed to decode, remembered across restarts.
 *
 * The point is latency: without it every play of an unsupported file repeats the whole fallback
 * ladder, and the viewer stares at a black screen for the length of two timeouts before the
 * server is even asked to re-encode. A fingerprint here means the server is asked immediately.
 *
 * Entries are never retired automatically. Once a codec is on the list the app stops attempting
 * direct playback for it, so there is no occasion to discover that it works after all; clearing
 * the list is a deliberate user action in settings.
 */
class DecoderBlocklistStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cached: Set<String> = prefs.getStringSet(KEY_SIGNATURES, null).orEmpty()

    fun signatures(): Set<String> = cached

    fun contains(signature: String): Boolean = signature in cached

    fun remember(signature: String) {
        if (signature.isBlank() || signature in cached) return
        // Oldest entries fall off first: the list describes one fixed piece of hardware, so it
        // converges on a handful of codecs and unbounded growth would only be stale data.
        val next = (cached + signature).toList()
            .takeLast(MAX_ENTRIES)
            .toSet()
        cached = next
        prefs.edit().putStringSet(KEY_SIGNATURES, next).apply()
        Log.i(TAG, "remembered unsupported codec $signature")
    }

    fun clear() {
        if (cached.isEmpty()) return
        cached = emptySet()
        prefs.edit().remove(KEY_SIGNATURES).apply()
        Log.i(TAG, "cleared")
    }

    private companion object {
        const val PREFS_NAME = "finstream_decoder_blocklist"
        const val KEY_SIGNATURES = "signatures"
        const val MAX_ENTRIES = 32
    }
}
