package com.finstream.tv.home

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.tvprovider.media.tv.PreviewChannel
import androidx.tvprovider.media.tv.PreviewChannelHelper
import androidx.tvprovider.media.tv.PreviewProgram
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.displayTitleForLogo
import com.finstream.shared.model.watchNextLaunchTicks
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.TvHomePublishData
import com.finstream.android.core.deeplink.FinStreamDeepLinks
import com.finstream.tv.MainActivity
import com.finstream.tv.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class PreviewChannelPublishResult(
    val channelId: Long,
    val isBrowsable: Boolean,
    val programCount: Int,
)

/**
 * Publishes Continue Watching to system Watch Next and Newly Added to an app Preview Channel.
 * Requires API 26+; no-ops on older devices.
 */
class TvHomePublisher(
    private val context: Context,
    private val libraryRepository: LibraryRepository,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val helper by lazy { PreviewChannelHelper(context) }

    suspend fun publish(data: TvHomePublishData): PreviewChannelPublishResult? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext null
        purgeStaleArtCacheIfNeeded()
        runCatching { publishWatchNext(data) }
            .onFailure { Log.w(TAG, "Watch Next publish failed", it) }
        runCatching { publishRecentlyAddedChannel(data) }
            .onFailure { Log.w(TAG, "Preview Channel publish failed", it) }
            .getOrNull()
    }

    /**
     * Creates the default Preview Channel (logo required) without session data.
     * Used by INITIALIZE_PROGRAMS after install.
     */
    suspend fun ensureDefaultChannelExists(): Long? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext null
        runCatching { ensureRecentlyAddedChannel() }
            .onFailure { Log.w(TAG, "ensureDefaultChannelExists failed", it) }
            .getOrNull()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext
        runCatching {
            clearWatchNext()
            clearPreviewPrograms()
        }.onFailure { Log.w(TAG, "clearAll failed", it) }
    }

    fun isChannelBrowsable(channelId: Long): Boolean {
        if (channelId <= 0L) return false
        return context.contentResolver.query(
            TvContractCompat.buildChannelUri(channelId),
            arrayOf(TvContractCompat.Channels.COLUMN_BROWSABLE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use false
            val idx = cursor.getColumnIndex(TvContractCompat.Channels.COLUMN_BROWSABLE)
            idx >= 0 && cursor.getInt(idx) == 1
        } ?: false
    }

    private fun publishWatchNext(data: TvHomePublishData) {
        clearWatchNext()
        val now = System.currentTimeMillis()
        var skipped = 0
        data.continueWatching.forEachIndexed { index, item ->
            val artUri = artUri(item, data.accessToken)
            if (artUri == null) {
                skipped++
                return@forEachIndexed
            }
            val type = when (item.type) {
                JellyfinItemType.Episode -> TvContractCompat.PreviewPrograms.TYPE_TV_EPISODE
                JellyfinItemType.Series -> TvContractCompat.PreviewPrograms.TYPE_TV_SERIES
                else -> TvContractCompat.PreviewPrograms.TYPE_MOVIE
            }
            val startTicks = item.watchNextLaunchTicks()
            val watchNextType = if (startTicks > 0L) {
                TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE
            } else {
                TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_NEXT
            }
            val runtimeMs = ((item.runTimeTicks ?: 0L) / 10_000L).coerceAtLeast(0L)
            val positionMs = (startTicks / 10_000L).coerceAtLeast(0L)
            val builder = WatchNextProgram.Builder()
                .setWatchNextType(watchNextType)
                .setType(type)
                .setTitle(item.displayTitleForLogo())
                .setDescription(item.overview?.take(200))
                .setPosterArtUri(artUri)
                .setIntentUri(TvDeepLinks.playUri(item.id, startTicks))
                .setInternalProviderId(item.id)
                .setLastEngagementTimeUtcMillis(now - index)
            if (watchNextType == TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE &&
                runtimeMs > 0L
            ) {
                builder
                    .setDurationMillis(runtimeMs.toInt().coerceAtMost(Int.MAX_VALUE))
                    .setLastPlaybackPositionMillis(positionMs.toInt().coerceAtMost(Int.MAX_VALUE))
            }
            if (item.type == JellyfinItemType.Episode) {
                item.seriesName?.let { builder.setSeasonTitle(it) }
                item.parentIndexNumber?.let { builder.setSeasonNumber(it) }
                item.indexNumber?.let { builder.setEpisodeNumber(it) }
                builder.setEpisodeTitle(item.name)
            }
            helper.publishWatchNextProgram(builder.build())
        }
        if (skipped > 0) {
            Log.w(TAG, "Skipped $skipped Watch Next items without artwork")
        }
    }

    private fun clearWatchNext() {
        context.contentResolver.query(
            TvContractCompat.WatchNextPrograms.CONTENT_URI,
            arrayOf(TvContractCompat.WatchNextPrograms._ID),
            null,
            null,
            null,
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms._ID)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                context.contentResolver.delete(
                    TvContractCompat.buildWatchNextProgramUri(id),
                    null,
                    null,
                )
            }
        }
    }

    private fun publishRecentlyAddedChannel(data: TvHomePublishData): PreviewChannelPublishResult {
        val channelId = ensureRecentlyAddedChannel()
        clearPreviewPrograms(channelId)
        var published = 0
        var skipped = 0
        data.recentlyAdded.forEachIndexed { index, item ->
            val artUri = artUri(item, data.accessToken)
            if (artUri == null) {
                skipped++
                return@forEachIndexed
            }
            val type = when (item.type) {
                JellyfinItemType.Series -> TvContractCompat.PreviewPrograms.TYPE_TV_SERIES
                else -> TvContractCompat.PreviewPrograms.TYPE_MOVIE
            }
            val program = PreviewProgram.Builder()
                .setChannelId(channelId)
                .setType(type)
                .setTitle(item.displayTitleForLogo())
                .setDescription(item.overview?.take(200))
                .setPosterArtUri(artUri)
                .setIntentUri(TvDeepLinks.detailUri(item.id))
                .setInternalProviderId(item.id)
                .setWeight(1_000 - index)
                .build()
            helper.publishPreviewProgram(program)
            published++
        }
        if (skipped > 0) {
            Log.w(TAG, "Skipped $skipped Preview Channel items without artwork")
        }
        if (data.recentlyAdded.isNotEmpty() && published == 0) {
            Log.e(
                TAG,
                "Preview Channel has 0 programs but recentlyAdded=${data.recentlyAdded.size} (all skipped)",
            )
        }
        val browsable = isChannelBrowsable(channelId)
        Log.i(
            TAG,
            "Preview Channel id=$channelId browsable=$browsable programs=$published " +
                "source=${data.recentlyAdded.size} skipped=$skipped",
        )
        TvContractCompat.requestChannelBrowsable(context, channelId)
        return PreviewChannelPublishResult(
            channelId = channelId,
            isBrowsable = isChannelBrowsable(channelId),
            programCount = published,
        )
    }

    private fun ensureRecentlyAddedChannel(): Long {
        findChannelIdByProviderId()?.let { existingId ->
            prefs.edit().putLong(KEY_CHANNEL_ID, existingId).apply()
            TvContractCompat.requestChannelBrowsable(context, existingId)
            return existingId
        }

        val stored = prefs.getLong(KEY_CHANNEL_ID, -1L)
        if (stored > 0L) {
            val existing = runCatching { helper.getPreviewChannel(stored) }.getOrNull()
            if (existing != null && existing.internalProviderId == CHANNEL_PROVIDER_ID) {
                TvContractCompat.requestChannelBrowsable(context, stored)
                return stored
            }
            // Stale prefs / wrong channel — recreate.
            prefs.edit().remove(KEY_CHANNEL_ID).apply()
            Log.w(TAG, "Cleared stale Preview Channel id=$stored")
        }

        val logo = BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
            ?: error("Missing launcher icon for Preview Channel logo")
        val appLinkUri = Intent(Intent.ACTION_MAIN, null, context, MainActivity::class.java)
            .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            .let { Uri.parse(it.toUri(Intent.URI_INTENT_SCHEME)) }
        val channel = PreviewChannel.Builder()
            .setDisplayName(context.getString(R.string.tv_home_channel_recently_added))
            .setLogo(logo)
            .setAppLinkIntentUri(appLinkUri)
            .setInternalProviderId(CHANNEL_PROVIDER_ID)
            .build()
        val channelId = helper.publishDefaultChannel(channel)
        prefs.edit().putLong(KEY_CHANNEL_ID, channelId).apply()
        Log.i(TAG, "Created Preview Channel id=$channelId")
        return channelId
    }

    private fun findChannelIdByProviderId(): Long? {
        val channels = runCatching { helper.allChannels }.getOrNull() ?: return null
        return channels.firstOrNull { it.internalProviderId == CHANNEL_PROVIDER_ID }?.id
    }

    private fun clearPreviewPrograms(channelId: Long = prefs.getLong(KEY_CHANNEL_ID, -1L)) {
        if (channelId <= 0L) return
        context.contentResolver.query(
            TvContractCompat.buildPreviewProgramsUriForChannel(channelId),
            arrayOf(TvContractCompat.PreviewPrograms._ID),
            null,
            null,
            null,
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndex(TvContractCompat.PreviewPrograms._ID)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                context.contentResolver.delete(
                    TvContractCompat.buildPreviewProgramUri(id),
                    null,
                    null,
                )
            }
        }
    }

    private fun artUri(item: MediaItem, accessToken: String): Uri? {
        val url = libraryRepository.continueWatchingImageUrl(item)
            ?: libraryRepository.posterUrl(item)
            ?: return null
        val file = cachePosterArt(item.id, url, accessToken) ?: return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.tvhome.fileprovider",
            file,
        )
        grantArtUriToLaunchers(uri)
        return uri
    }

    private fun grantArtUriToLaunchers(uri: Uri) {
        for (packageName in LAUNCHER_PACKAGES) {
            runCatching {
                context.grantUriPermission(
                    packageName,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
    }

    /**
     * Downloads poster art with an Authorization header (never embeds the token in a launcher URI).
     * Forces JPEG so FileProvider `.jpg` matches bytes the TV launcher can decode.
     */
    private fun cachePosterArt(itemId: String, url: String, accessToken: String): File? {
        val dir = File(context.cacheDir, ART_CACHE_DIR).also { it.mkdirs() }
        val safeId = itemId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dest = File(dir, "$safeId.jpg")
        if (dest.exists() && dest.length() > 0L && isValidJpegFile(dest)) return dest
        dest.delete()
        return runCatching {
            val jpegUrl = forceJpegFormat(url)
            val connection = (URL(jpegUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                if (accessToken.isNotBlank()) {
                    setRequestProperty("Authorization", """MediaBrowser Token="$accessToken"""")
                }
            }
            try {
                connection.inputStream.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
            } finally {
                connection.disconnect()
            }
            if (!dest.exists() || dest.length() <= 0L || !isValidJpegFile(dest)) {
                dest.delete()
                null
            } else {
                dest
            }
        }.getOrElse {
            Log.w(TAG, "Failed to cache TV home art for $itemId", it)
            dest.delete()
            null
        }
    }

    private fun forceJpegFormat(url: String): String {
        val withFormat = if (url.contains(Regex("[?&]format="))) {
            url.replace(Regex("([?&])format=[^&]*"), "$1format=jpg")
        } else {
            val sep = if (url.contains("?")) "&" else "?"
            "$url${sep}format=jpg"
        }
        return withFormat
    }

    private fun isValidJpegFile(file: File): Boolean {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        return opts.outWidth > 0 && opts.outHeight > 0
    }

    /** Drop webp-as-.jpg and other corrupt cache once after ART_CACHE_VERSION bump. */
    private fun purgeStaleArtCacheIfNeeded() {
        val current = prefs.getInt(KEY_ART_CACHE_VERSION, 0)
        if (current >= ART_CACHE_VERSION) return
        val dir = File(context.cacheDir, ART_CACHE_DIR)
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { it.delete() }
        }
        prefs.edit().putInt(KEY_ART_CACHE_VERSION, ART_CACHE_VERSION).apply()
        Log.i(TAG, "Purged TV home art cache (version $current -> $ART_CACHE_VERSION)")
    }

    companion object {
        private const val TAG = "TvHomePublisher"
        private const val PREFS_NAME = "tv_home_publisher"
        private const val KEY_CHANNEL_ID = "recently_added_channel_id"
        private const val KEY_ART_CACHE_VERSION = "art_cache_version"
        private const val ART_CACHE_VERSION = 1
        private const val ART_CACHE_DIR = "tv_home_art"
        private const val CHANNEL_PROVIDER_ID = "finstream_recently_added"
        private val LAUNCHER_PACKAGES = listOf(
            "com.google.android.tvrecommendations",
            "com.google.android.apps.tv.launcherx",
            "com.google.android.leanbacklauncher",
            "com.google.android.tvlauncher",
        )
    }
}

object TvDeepLinks {
    const val SCHEME = FinStreamDeepLinks.SCHEME
    const val HOST_PLAY = FinStreamDeepLinks.HOST_PLAY
    const val HOST_DETAIL = FinStreamDeepLinks.HOST_DETAIL
    const val EXTRA_PENDING = FinStreamDeepLinks.EXTRA_PENDING

    fun playUri(itemId: String, startTicks: Long = 0L): Uri =
        FinStreamDeepLinks.playUri(itemId, startTicks)

    fun detailUri(itemId: String): Uri =
        FinStreamDeepLinks.detailUri(itemId)

    fun playIntent(context: Context, itemId: String, startTicks: Long = 0L): Intent =
        FinStreamDeepLinks.playIntent(context, MainActivity::class.java, itemId, startTicks)

    data class Target(
        val kind: Kind,
        val itemId: String,
        val startTicks: Long = 0L,
    ) {
        enum class Kind { Play, Detail }

        companion object {
            fun from(shared: FinStreamDeepLinks.Target): Target = Target(
                kind = when (shared.kind) {
                    FinStreamDeepLinks.Target.Kind.Play -> Kind.Play
                    FinStreamDeepLinks.Target.Kind.Detail -> Kind.Detail
                },
                itemId = shared.itemId,
                startTicks = shared.startTicks,
            )
        }
    }

    fun parse(uri: Uri?): Target? =
        FinStreamDeepLinks.parse(uri)?.let(Target::from)
}

