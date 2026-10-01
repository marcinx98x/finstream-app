package com.finstream.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.size.Size

/** Decode ceiling for browse poster/backdrop prefetches (avoids full-res decode on scroll). */
private const val PREFETCH_MAX_PX = 960

@Composable
actual fun PrefetchPosterImages(urls: List<String>) {
    if (urls.isEmpty()) return
    val context = LocalContext.current
    val imageLoader = context.imageLoader
    LaunchedEffect(urls) {
        // Enqueue in parallel — Coil ImageLoader handles concurrency internally.
        urls.forEach { url ->
            imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(url)
                    .size(Size(PREFETCH_MAX_PX, PREFETCH_MAX_PX))
                    .build(),
            )
        }
    }
}
