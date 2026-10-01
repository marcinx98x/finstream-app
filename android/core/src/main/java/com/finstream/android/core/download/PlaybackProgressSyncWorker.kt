package com.finstream.android.core.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class PlaybackProgressSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {

    private val progressSync: PlaybackProgressSync by inject()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val allOk = progressSync.flushPendingToServer()
        if (allOk) Result.success() else Result.retry()
    }

    companion object {
        const val TAG = "finstream_playback_progress_sync"
    }
}
