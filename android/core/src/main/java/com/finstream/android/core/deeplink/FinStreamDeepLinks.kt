package com.finstream.android.core.deeplink

import android.content.Context
import android.content.Intent
import android.net.Uri

object FinStreamDeepLinks {
    const val SCHEME = "finstream"
    const val HOST_PLAY = "play"
    const val HOST_DETAIL = "detail"
    const val EXTRA_PENDING = "finstream_pending_deep_link"

    fun playUri(itemId: String, startTicks: Long = 0L): Uri =
        Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST_PLAY)
            .appendPath(itemId)
            .appendQueryParameter("ticks", startTicks.toString())
            .build()

    fun detailUri(itemId: String): Uri =
        Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST_DETAIL)
            .appendPath(itemId)
            .build()

    fun playIntent(context: Context, activityClass: Class<*>, itemId: String, startTicks: Long = 0L): Intent =
        Intent(Intent.ACTION_VIEW, playUri(itemId, startTicks), context, activityClass)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    data class Target(
        val kind: Kind,
        val itemId: String,
        val startTicks: Long = 0L,
    ) {
        enum class Kind { Play, Detail }
    }

    fun parse(uri: Uri?): Target? {
        if (uri == null || uri.scheme != SCHEME) return null
        val itemId = uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return when (uri.host) {
            HOST_PLAY -> Target(
                kind = Target.Kind.Play,
                itemId = itemId,
                startTicks = uri.getQueryParameter("ticks")?.toLongOrNull() ?: 0L,
            )
            HOST_DETAIL -> Target(kind = Target.Kind.Detail, itemId = itemId)
            else -> null
        }
    }
}
