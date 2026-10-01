package com.finstream.designsystem.components

import androidx.compose.runtime.Composable

/** Warm Coil (or no-op) for nearby poster URLs so tiles paint instantly when scrolled into view. */
@Composable
expect fun PrefetchPosterImages(urls: List<String>)
