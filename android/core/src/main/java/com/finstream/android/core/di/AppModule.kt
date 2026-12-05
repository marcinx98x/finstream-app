package com.finstream.android.core.di

import com.finstream.android.core.cast.CastSessionController
import com.finstream.android.core.viewmodel.SettingsViewModel
import com.finstream.android.core.viewmodel.EditProfileViewModel
import com.finstream.android.core.viewmodel.AddProfileViewModel
import com.finstream.android.core.viewmodel.BrowseViewModel
import com.finstream.android.core.viewmodel.CastViewModel
import com.finstream.android.core.viewmodel.CatalogViewModel
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.android.core.viewmodel.DetailViewModel
import com.finstream.android.core.viewmodel.DownloadsViewModel
import com.finstream.android.core.viewmodel.HomeViewModel
import com.finstream.android.core.download.DownloadRepository
import com.finstream.android.core.download.DownloadStore
import com.finstream.android.core.download.PendingPlaybackProgressStore
import com.finstream.android.core.download.PlaybackProgressSync
import com.finstream.android.core.network.AndroidConnectivityMonitor
import com.finstream.android.core.playback.AudioLevelingPreference
import com.finstream.android.core.playback.DecoderBlocklistStore
import com.finstream.android.core.playback.RemotePlayerBridge
import com.finstream.android.core.update.AppUpdateChecker
import com.finstream.android.core.update.AppUpdateDownloader
import com.finstream.android.core.update.AppUpdateInstaller
import com.finstream.android.core.viewmodel.LoginViewModel
import com.finstream.android.core.viewmodel.MyListViewModel
import com.finstream.android.core.viewmodel.PlayerViewModel
import com.finstream.android.core.viewmodel.ProfilesViewModel
import com.finstream.android.core.viewmodel.SearchViewModel
import com.finstream.android.core.viewmodel.ServerViewModel
import com.finstream.android.core.viewmodel.SplashViewModel
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single {
        CastSessionController(
            app = androidApplication(),
            remotePlaybackRepository = get(),
        )
    }
    single { AndroidConnectivityMonitor(androidContext()) }
    single { DownloadStore(androidContext()) }
    single { PendingPlaybackProgressStore(androidContext()) }
    single { DecoderBlocklistStore(androidContext()) }
    single { AudioLevelingPreference(get()) }
    single { RemotePlayerBridge() }
    single { AppUpdateChecker(get()) }
    single { AppUpdateDownloader(androidContext()) }
    single { AppUpdateInstaller(get()) }
    single {
        DownloadRepository(
            context = androidContext(),
            store = get(),
            pendingProgressStore = get(),
            libraryRepository = get(),
            playbackRepository = get(),
            apiClient = get(),
            sessionManager = get(),
        )
    }
    single {
        PlaybackProgressSync(
            context = androidContext(),
            store = get(),
            downloadStore = get(),
            playbackRepository = get(),
            sessionManager = get(),
        ).also { it.scheduleSync() }
    }
    viewModel { params ->
        SplashViewModel(
            authRepository = get(),
            preferRestoreSession = params.getOrNull<Boolean>() ?: false,
        )
    }
    viewModel { ServerViewModel(get()) }
    viewModel { LoginViewModel(get()) }
    viewModel { ProfilesViewModel(get(), get(), get()) }
    viewModel { HomeViewModel(get()) }
    viewModel { BrowseViewModel(get(), get(), get(), get(), get()) }
    viewModel { (catalogType: CatalogType) -> CatalogViewModel(get(), catalogType) }
    viewModel { AddProfileViewModel(get()) }
    viewModel { params ->
        EditProfileViewModel(
            authRepository = get(),
            downloadRepository = get(),
            userId = params.get(),
        )
    }
    viewModel { DetailViewModel(get(), get()) }
    viewModel { SearchViewModel(get()) }
    viewModel { MyListViewModel(get()) }
    viewModel { PlayerViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { DownloadsViewModel(get()) }
    viewModel {
        SettingsViewModel(
            authRepository = get(),
            appSettingsStorage = get(),
            trailerRepository = get(),
            browseSnapshotCache = get(),
            decoderBlocklist = get(),
            libraryRepository = get(),
            audioLevelingPreference = get(),
            appUpdateConfig = get(),
            appUpdateChecker = get(),
            appUpdateDownloader = get(),
            appUpdateInstaller = get(),
        )
    }
    viewModel { CastViewModel(get(), get()) }
}
