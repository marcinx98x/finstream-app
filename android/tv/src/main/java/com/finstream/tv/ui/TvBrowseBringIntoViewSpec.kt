package com.finstream.tv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec

@OptIn(ExperimentalFoundationApi::class)
class TvBrowseTopBringIntoViewSpec(
    private val topInsetPx: Float,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float = offset - topInsetPx
}

@OptIn(ExperimentalFoundationApi::class)
class TvBrowseConditionalBringIntoViewSpec(
    private val topInsetPx: Float,
    private val suppressVerticalScroll: () -> Boolean,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float = if (suppressVerticalScroll()) {
        0f
    } else {
        offset - topInsetPx
    }
}

@OptIn(ExperimentalFoundationApi::class)
val NoBringIntoViewSpec: BringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float = 0f
}

@OptIn(ExperimentalFoundationApi::class)
val DefaultBringIntoViewSpec: BringIntoViewSpec = object : BringIntoViewSpec {}
