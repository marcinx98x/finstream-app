package com.finstream.shared.di

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.api.TmdbApiClient
import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.cache.NoOpBrowseSnapshotCache
import com.finstream.shared.network.HttpClientProvider
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.PlaybackRepository
import com.finstream.shared.repository.MovieDetailExtrasResolver
import com.finstream.shared.repository.BoxSetIndex
import com.finstream.shared.repository.MovieDetailExtrasLoader
import com.finstream.shared.repository.RemotePlaybackRepository
import com.finstream.shared.repository.Top10Resolver
import com.finstream.shared.repository.TrailerRepository
import com.finstream.shared.session.InMemorySessionManager
import com.finstream.shared.session.JellyfinClientConfig
import com.finstream.shared.session.JellyfinWebSocketSession
import com.finstream.shared.session.SessionManager
import com.finstream.shared.session.SessionStorage
import com.finstream.shared.settings.AppSettingsStorage
import org.koin.core.module.Module
import org.koin.dsl.module

fun sharedModule(
    sessionStorage: SessionStorage,
    appSettingsStorage: AppSettingsStorage,
    jellyfinClientConfig: JellyfinClientConfig,
    browseSnapshotCache: BrowseSnapshotCache = NoOpBrowseSnapshotCache(),
): Module = module {
    single<SessionManager> { InMemorySessionManager() }
    single { sessionStorage }
    single { appSettingsStorage }
    single { jellyfinClientConfig }
    single<BrowseSnapshotCache> { browseSnapshotCache }
    single { HttpClientProvider() }
    single { JellyfinApiClient(get<HttpClientProvider>()) }
    single { TmdbApiClient(get<HttpClientProvider>()) }
    single { Top10Resolver(get()) }
    single { BoxSetIndex(get()) }
    single { MovieDetailExtrasResolver(get()) }
    single { MovieDetailExtrasLoader(get(), get()) }
    single { AuthRepository(get(), get(), get(), get(), get()) }
    single { LibraryRepository(get(), get(), get(), get(), get(), get(), get(), get()) }
    single { PlaybackRepository(get(), get(), get()) }
    single { TrailerRepository(get()) }
    single { RemotePlaybackRepository(get(), get()) }
    single {
        JellyfinWebSocketSession(
            apiClient = get(),
            sessionStorage = get(),
            sessionManager = get(),
            jellyfinClientConfig = get(),
            httpClientProvider = get(),
        )
    }
}
