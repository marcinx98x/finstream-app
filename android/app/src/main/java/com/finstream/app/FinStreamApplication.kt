package com.finstream.app

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import com.finstream.android.core.di.appModule
import com.finstream.android.core.homescreen.NoOpTvHomeScreenBridge
import com.finstream.android.core.homescreen.TvHomeScreenBridge
import com.finstream.android.core.update.AppUpdateChannel
import com.finstream.android.core.update.AppUpdateConfig
import com.finstream.shared.cache.AndroidBrowseSnapshotCache
import com.finstream.shared.di.sharedModule
import com.finstream.shared.network.AndroidHttpDiskCache
import com.finstream.shared.playback.createPlatformDeviceProfile
import com.finstream.shared.playback.initAndroidPlaybackCapabilities
import com.finstream.shared.session.AndroidSessionStorage
import com.finstream.shared.settings.MaxPlaybackResolution
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

private const val IMAGE_DISK_CACHE_BYTES = 100L * 1024L * 1024L

class FinStreamApplication : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        AndroidHttpDiskCache.rootDirectory = cacheDir.resolve("okhttp_cache")
        SingletonImageLoader.setSafe(this)
        initAndroidPlaybackCapabilities(this)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            createPlatformDeviceProfile(MaxPlaybackResolution.AUTO.maxBitrateBps)
        }
        val storage = AndroidSessionStorage(this@FinStreamApplication)
        val browseSnapshotCache = AndroidBrowseSnapshotCache(this@FinStreamApplication)
        startKoin {
            androidContext(this@FinStreamApplication)
            modules(
                sharedModule(storage, storage, JellyfinClientConfigFactory.create(), browseSnapshotCache),
                appModule,
                module {
                    single<TvHomeScreenBridge> { NoOpTvHomeScreenBridge }
                    single {
                        AppUpdateConfig(
                            channel = AppUpdateChannel.Mobile,
                            localVersionCode = BuildConfig.VERSION_CODE,
                            localVersionName = BuildConfig.VERSION_NAME,
                            fileProviderAuthority = "${BuildConfig.APPLICATION_ID}.update.fileprovider",
                        )
                    }
                },
            )
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            com.finstream.shared.i18n.Strings.language =
                com.finstream.shared.i18n.AppLanguage.fromCode(storage.getAppLanguageCode())
        }
    }

    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, percent = 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                    .build()
            }
            .build()
}
