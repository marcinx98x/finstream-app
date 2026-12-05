package com.finstream.shared.api

import com.finstream.shared.model.TmdbCollectionDetails
import com.finstream.shared.model.TmdbMediaKind
import com.finstream.shared.model.TmdbMovieCollection
import com.finstream.shared.model.TmdbMovieDetails
import com.finstream.shared.model.TmdbPagedResponse
import com.finstream.shared.model.TmdbRankedEntry
import com.finstream.shared.network.SkipActiveSessionExpiry
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse

class TmdbApiClient(
    private val resolveHttpClient: () -> HttpClient,
) {
    constructor(httpClient: HttpClient) : this({ httpClient })
    constructor(provider: com.finstream.shared.network.HttpClientProvider) : this({ provider.client })

    private val httpClient: HttpClient
        get() = resolveHttpClient()

    private suspend fun tmdbGet(
        url: String,
        block: HttpRequestBuilder.() -> Unit = {},
    ): HttpResponse =
        httpClient.get(url) {
            // Never treat TMDB 401 as Jellyfin session expiry.
            attributes.put(SkipActiveSessionExpiry, Unit)
            block()
        }

    suspend fun getTrendingAllDay(
        apiKey: String,
        language: String = POLISH_LANGUAGE,
        page: Int = 1,
    ): List<TmdbRankedEntry> {
        val response = tmdbGet("$TMDB_BASE_URL/trending/all/day") {
            parameter("api_key", apiKey)
            parameter("language", language)
            parameter("page", page)
        }.body<TmdbPagedResponse>()
        return response.results.mapNotNull { result ->
            val kind = when (result.mediaType?.lowercase()) {
                "movie" -> TmdbMediaKind.Movie
                "tv" -> TmdbMediaKind.Tv
                else -> return@mapNotNull null
            }
            TmdbRankedEntry(id = result.id, mediaKind = kind)
        }
    }

    suspend fun getPopularMovies(
        apiKey: String,
        region: String = POLAND_REGION,
        language: String = POLISH_LANGUAGE,
        page: Int = 1,
    ): List<TmdbRankedEntry> {
        val response = tmdbGet("$TMDB_BASE_URL/movie/popular") {
            parameter("api_key", apiKey)
            parameter("region", region)
            parameter("language", language)
            parameter("page", page)
        }.body<TmdbPagedResponse>()
        return response.results.map { TmdbRankedEntry(id = it.id, mediaKind = TmdbMediaKind.Movie) }
    }

    suspend fun getPopularTv(
        apiKey: String,
        region: String = POLAND_REGION,
        language: String = POLISH_LANGUAGE,
        page: Int = 1,
    ): List<TmdbRankedEntry> {
        val response = tmdbGet("$TMDB_BASE_URL/tv/popular") {
            parameter("api_key", apiKey)
            parameter("region", region)
            parameter("language", language)
            parameter("page", page)
        }.body<TmdbPagedResponse>()
        return response.results.map { TmdbRankedEntry(id = it.id, mediaKind = TmdbMediaKind.Tv) }
    }

    suspend fun getMovieRecommendations(
        apiKey: String,
        tmdbMovieId: String,
        language: String = POLISH_LANGUAGE,
        page: Int = 1,
    ): List<TmdbRankedEntry> {
        val response = tmdbGet("$TMDB_BASE_URL/movie/$tmdbMovieId/recommendations") {
            parameter("api_key", apiKey)
            parameter("language", language)
            parameter("page", page)
        }.body<TmdbPagedResponse>()
        return response.results.map { TmdbRankedEntry(id = it.id, mediaKind = TmdbMediaKind.Movie) }
    }

    suspend fun getMovieSimilar(
        apiKey: String,
        tmdbMovieId: String,
        language: String = POLISH_LANGUAGE,
        page: Int = 1,
    ): List<TmdbRankedEntry> {
        val response = tmdbGet("$TMDB_BASE_URL/movie/$tmdbMovieId/similar") {
            parameter("api_key", apiKey)
            parameter("language", language)
            parameter("page", page)
        }.body<TmdbPagedResponse>()
        return response.results.map { TmdbRankedEntry(id = it.id, mediaKind = TmdbMediaKind.Movie) }
    }

    suspend fun getMovieCollection(
        apiKey: String,
        tmdbMovieId: String,
        language: String = POLISH_LANGUAGE,
    ): TmdbMovieCollection? {
        val details = tmdbGet("$TMDB_BASE_URL/movie/$tmdbMovieId") {
            parameter("api_key", apiKey)
            parameter("language", language)
        }.body<TmdbMovieDetails>()
        val collectionRef = details.belongsToCollection ?: return null
        val collection = tmdbGet("$TMDB_BASE_URL/collection/${collectionRef.id}") {
            parameter("api_key", apiKey)
            parameter("language", language)
        }.body<TmdbCollectionDetails>()
        return TmdbMovieCollection(
            title = collection.name.ifBlank { collectionRef.name },
            parts = collection.parts.map { TmdbRankedEntry(id = it.id, mediaKind = TmdbMediaKind.Movie) },
        )
    }

    companion object {
        private const val TMDB_BASE_URL = "https://api.themoviedb.org/3"
        const val POLISH_LANGUAGE = "pl-PL"
        const val POLAND_REGION = "PL"
    }
}
