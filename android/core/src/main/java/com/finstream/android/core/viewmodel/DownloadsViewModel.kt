package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.android.core.download.DownloadEntry
import com.finstream.android.core.download.DownloadRepository
import com.finstream.android.core.download.progressLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DownloadsViewModel(
    private val downloadRepository: DownloadRepository,
) : ViewModel() {
    val entries: StateFlow<List<DownloadEntry>> = downloadRepository.entries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hasContent: StateFlow<Boolean> = entries
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun remove(itemId: String) {
        viewModelScope.launch { downloadRepository.remove(itemId) }
    }

    fun retry(itemId: String) {
        viewModelScope.launch { downloadRepository.enqueueItem(itemId) }
    }

    fun localUri(itemId: String): String? = downloadRepository.localPlaybackUri(itemId)

    fun posterUri(entry: DownloadEntry): String? =
        downloadRepository.posterUri(entry)

    fun statusLabel(entry: DownloadEntry): String = entry.progressLabel()
}
