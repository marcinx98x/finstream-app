package com.finstream.shared.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class YouTubeSearchResponse(
    @SerialName("items") val items: List<YouTubeSearchItem> = emptyList(),
)

@Serializable
data class YouTubeSearchItem(
    @SerialName("id") val id: YouTubeVideoId? = null,
)

@Serializable
data class YouTubeVideoId(
    @SerialName("videoId") val videoId: String? = null,
)
