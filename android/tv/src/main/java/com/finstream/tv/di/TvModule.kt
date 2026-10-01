package com.finstream.tv.di

import com.finstream.android.core.homescreen.TvHomeScreenBridge
import com.finstream.tv.home.TvHomePublisher
import com.finstream.tv.home.TvHomeSync
import com.finstream.tv.screensaver.TvIdleTracker
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val tvModule = module {
    single { TvHomePublisher(androidContext(), get()) }
    single { TvHomeSync(get(), get(), get()) }
    single<TvHomeScreenBridge> { get<TvHomeSync>() }
    single { TvIdleTracker(get(), get(), get()) }
}
