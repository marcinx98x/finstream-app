package com.finstream.shared.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TmdbPagedResponse(
    val results: List<TmdbMediaResult> = emptyList(),
)

@Serializable
data class TmdbMediaResult(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
)

enum class TmdbMediaKind {
    Movie,
    Tv,
}

data class TmdbRankedEntry(
    val id: Int,
    val mediaKind: TmdbMediaKind,
)

@Serializable
data class TmdbMovieDetails(
    @SerialName("belongs_to_collection") val belongsToCollection: TmdbCollectionRef? = null,
)

@Serializable
data class TmdbCollectionRef(
    val id: Int,
    val name: String = "",
)

@Serializable
data class TmdbCollectionDetails(
    val id: Int,
    val name: String = "",
    val parts: List<TmdbCollectionPart> = emptyList(),
)

@Serializable
data class TmdbCollectionPart(
    val id: Int,
)

data class TmdbMovieCollection(
    val title: String,
    val parts: List<TmdbRankedEntry>,
)
