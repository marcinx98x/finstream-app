package com.finstream.shared.api

import com.finstream.shared.model.AuthenticateByNameRequest
import com.finstream.shared.model.AuthenticationResult
import com.finstream.shared.model.BaseItemDtoQueryResult
import com.finstream.shared.model.MediaSegmentQueryResult
import com.finstream.shared.model.DeviceProfile
import com.finstream.shared.model.PlaybackInfoRequest
import com.finstream.shared.model.PlaybackInfoResponse
import com.finstream.shared.model.PlaybackProgressReport
import com.finstream.shared.model.PlaybackStartReport
import com.finstream.shared.model.PublicSystemInfo
import com.finstream.shared.model.RemoteSearchResult
import com.finstream.shared.model.SearchHintResult
import com.finstream.shared.model.TrailerRemoteSearchQuery
import com.finstream.shared.model.TrailerSearchInfo
import com.finstream.shared.model.BaseItemDto
import com.finstream.shared.model.UserDto
import com.finstream.shared.model.UserPolicy
import com.finstream.shared.network.SkipActiveSessionExpiry
import com.finstream.shared.session.ServerSession
import com.finstream.shared.settings.FinStreamClientConfig
import com.finstream.shared.settings.FinStreamGenreCatalogResponse
import com.finstream.shared.settings.FinStreamIdListResponse
import com.finstream.shared.settings.FinStreamMovieCollectionResponse
import com.finstream.shared.settings.FinStreamTop10Fetch
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject

class JellyfinApiClient(
    private val resolveHttpClient: () -> HttpClient,
) {
    constructor(httpClient: HttpClient) : this({ httpClient })
    constructor(provider: com.finstream.shared.network.HttpClientProvider) : this({ provider.client })

    private val httpClient: HttpClient
        get() = resolveHttpClient()

    private fun escapeHeaderValue(value: String): String =
        value.replace("\"", "")

    private fun encodedAccessToken(session: ServerSession): String =
        session.accessToken.encodeURLParameter()

    fun buildAuthorizationHeader(session: ServerSession): String {
        val clientName = escapeHeaderValue(session.clientName)
        val deviceName = escapeHeaderValue(session.deviceName)
        return buildString {
            append("MediaBrowser ")
            append("Token=\"${session.accessToken}\", ")
            append("Client=\"$clientName\", ")
            append("Device=\"$deviceName\", ")
            append("DeviceId=\"${session.deviceId}\", ")
            append("Version=\"${session.clientVersion}\"")
        }
    }

    suspend fun getPublicSystemInfo(serverUrl: String): PublicSystemInfo {
        return httpClient.get("$serverUrl/System/Info/Public").body()
    }

    suspend fun authenticateByName(
        serverUrl: String,
        username: String,
        password: String,
        deviceId: String,
        clientName: String,
        deviceName: String,
        clientVersion: String,
    ): AuthenticationResult {
        return httpClient.post("$serverUrl/Users/AuthenticateByName") {
            contentType(ContentType.Application.Json)
            val safeClientName = escapeHeaderValue(clientName)
            val safeDeviceName = escapeHeaderValue(deviceName)
            header(
                "Authorization",
                "MediaBrowser Client=\"$safeClientName\", Device=\"$safeDeviceName\", DeviceId=\"$deviceId\", Version=\"$clientVersion\"",
            )
            setBody(AuthenticateByNameRequest(username = username, password = password))
        }.body()
    }

    suspend fun getPublicUsers(serverUrl: String): List<UserDto> {
        return httpClient.get("$serverUrl/Users/Public").body()
    }

    suspend fun getUsers(
        session: ServerSession,
        isHidden: Boolean? = null,
        isDisabled: Boolean? = false,
    ): List<UserDto> {
        return httpClient.get("${session.serverUrl}/Users") {
            header("Authorization", buildAuthorizationHeader(session))
            isHidden?.let { parameter("IsHidden", it) }
            isDisabled?.let { parameter("IsDisabled", it) }
        }.body()
    }

    suspend fun validateSession(session: ServerSession): UserDto {
        return httpClient.get("${session.serverUrl}/Users/Me") {
            header("Authorization", buildAuthorizationHeader(session))
        }.body()
    }

    suspend fun getUser(session: ServerSession, userId: String): UserDto {
        return httpClient.get("${session.serverUrl}/Users/$userId") {
            header("Authorization", buildAuthorizationHeader(session))
        }.body()
    }

    suspend fun updateUserPolicy(session: ServerSession, userId: String, policy: UserPolicy) {
        httpClient.post("${session.serverUrl}/Users/$userId/Policy") {
            header("Authorization", buildAuthorizationHeader(session))
            contentType(ContentType.Application.Json)
            setBody(policy.withRequiredProviderIds())
        }
    }

    suspend fun getUserPolicyJson(session: ServerSession, userId: String): JsonObject {
        val rawUserJson = httpClient.get("${session.serverUrl}/Users/$userId") {
            header("Authorization", buildAuthorizationHeader(session))
        }.bodyAsText()
        return UserPolicyJson.parseUserPolicy(rawUserJson)
    }

    suspend fun updateUserPolicyJson(session: ServerSession, userId: String, policy: JsonObject) {
        httpClient.post("${session.serverUrl}/Users/$userId/Policy") {
            header("Authorization", buildAuthorizationHeader(session))
            contentType(ContentType.Application.Json)
            setBody(policy)
        }
    }

    suspend fun getRecentlyWatched(session: ServerSession, limit: Int = 30): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("Filters", "IsPlayed")
            parameter("Recursive", true)
            parameter("IncludeItemTypes", "Movie,Series")
            parameter("SortBy", "DatePlayed")
            parameter("SortOrder", "Descending")
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
        }.body()
    }

    suspend fun getLocalTrailers(session: ServerSession, itemId: String): List<BaseItemDto> {
        return httpClient.get("${session.serverUrl}/Items/$itemId/LocalTrailers") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
        }.body()
    }

    suspend fun searchRemoteTrailers(
        session: ServerSession,
        itemId: String,
        name: String,
        year: Int?,
        providerIds: Map<String, String>,
    ): List<RemoteSearchResult> {
        return httpClient.post("${session.serverUrl}/Items/RemoteSearch/Trailer") {
            header("Authorization", buildAuthorizationHeader(session))
            contentType(ContentType.Application.Json)
            setBody(
                TrailerRemoteSearchQuery(
                    itemId = itemId,
                    searchInfo = TrailerSearchInfo(
                        name = name,
                        year = year,
                        metadataLanguage = "en",
                        providerIds = providerIds,
                    ),
                ),
            )
        }.body()
    }

    suspend fun getViews(session: ServerSession): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Views") {
            header("Authorization", buildAuthorizationHeader(session))
        }.body()
    }

    suspend fun getGenres(
        session: ServerSession,
        includeItemTypes: String = "Movie,Series",
        startIndex: Int = 0,
        limit: Int = 500,
    ): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Genres") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("IncludeItemTypes", includeItemTypes)
            parameter("SortBy", "SortName")
            parameter("SortOrder", "Ascending")
            parameter("Recursive", true)
            parameter("StartIndex", startIndex)
            parameter("Limit", limit)
        }.body()
    }

    suspend fun getResumeItems(session: ServerSession, limit: Int = 20): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items/Resume") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
            parameter("EnableImages", true)
            parameter("MediaTypes", "Video")
            parameter("IncludeItemTypes", "Movie,Episode")
        }.body()
    }

    suspend fun getLatestItems(
        session: ServerSession,
        parentId: String? = null,
        limit: Int = 20,
    ): List<BaseItemDto> {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items/Latest") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
            parentId?.let { parameter("ParentId", it) }
        }.body()
    }

    suspend fun getNextUp(session: ServerSession, limit: Int = 20): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Shows/NextUp") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
            parameter("EnableImages", true)
        }.body()
    }

    suspend fun getFavorites(session: ServerSession, limit: Int = 50): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("Filters", "IsFavorite")
            parameter("Recursive", true)
            parameter("IncludeItemTypes", "Movie,Series")
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
        }.body()
    }

    /** Random movies and series that have a backdrop, for the TV screensaver. */
    suspend fun getRandomBackdropItems(session: ServerSession, limit: Int = 30): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("Recursive", true)
            parameter("IncludeItemTypes", "Movie,Series")
            parameter("ImageTypes", "Backdrop")
            parameter("SortBy", "Random")
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
            parameter("EnableImageTypes", "Backdrop,Logo,Primary")
        }.body()
    }

    suspend fun getItemsByGenre(
        session: ServerSession,
        genre: String,
        limit: Int = 30,
        startIndex: Int = 0,
        includeItemTypes: String = "Movie,Series",
        sortBy: String = "Random",
        sortOrder: String = "Ascending",
    ): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("Genres", genre)
            parameter("Recursive", true)
            parameter("IncludeItemTypes", includeItemTypes)
            parameter("SortBy", sortBy)
            if (sortBy != "Random") {
                parameter("SortOrder", sortOrder)
            }
            parameter("StartIndex", startIndex)
            parameter("Limit", limit)
            parameter("Fields", GENRE_TILE_FIELDS)
        }.body()
    }

    suspend fun getItemsPage(
        session: ServerSession,
        includeItemTypes: String,
        startIndex: Int = 0,
        limit: Int = 100,
        sortBy: String = "PremiereDate",
        sortOrder: String = "Descending",
    ): BaseItemDtoQueryResult = getItemsByType(
        session = session,
        includeItemTypes = includeItemTypes,
        sortBy = sortBy,
        sortOrder = sortOrder,
        limit = limit,
        startIndex = startIndex,
    )

    suspend fun getItemsByType(
        session: ServerSession,
        includeItemTypes: String,
        sortBy: String = "DateCreated",
        sortOrder: String = "Descending",
        limit: Int = 30,
        startIndex: Int = 0,
    ): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("IncludeItemTypes", includeItemTypes)
            parameter("Recursive", true)
            parameter("SortBy", sortBy)
            parameter("SortOrder", sortOrder)
            parameter("StartIndex", startIndex)
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
        }.body()
    }

    suspend fun getPopularItems(session: ServerSession, limit: Int = 20): BaseItemDtoQueryResult =
        getItemsByType(
            session = session,
            includeItemTypes = "Movie,Series",
            sortBy = "PlayCount",
            sortOrder = "Descending",
            limit = limit,
        )

    suspend fun getTopRatedItems(session: ServerSession, limit: Int = 20): BaseItemDtoQueryResult =
        getItemsByType(
            session = session,
            includeItemTypes = "Movie,Series",
            sortBy = "CommunityRating",
            sortOrder = "Descending",
            limit = limit,
        )

    suspend fun getTop10Items(
        session: ServerSession,
        includeItemTypes: String,
        limit: Int = 10,
    ): BaseItemDtoQueryResult =
        getItemsByType(
            session = session,
            includeItemTypes = includeItemTypes,
            sortBy = "PlayCount",
            sortOrder = "Descending",
            limit = limit,
        )

    suspend fun getItemsWithTmdbIds(
        session: ServerSession,
        includeItemTypes: String,
        pageSize: Int = 100,
    ): List<BaseItemDto> {
        val items = mutableListOf<BaseItemDto>()
        var startIndex = 0
        while (true) {
            val page = httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
                header("Authorization", buildAuthorizationHeader(session))
                parameter("IncludeItemTypes", includeItemTypes)
                parameter("Recursive", true)
                parameter("hasTmdbId", true)
                parameter("StartIndex", startIndex)
                parameter("Limit", pageSize)
                parameter("Fields", BROWSE_LIST_FIELDS)
            }.body<BaseItemDtoQueryResult>()
            if (page.items.isEmpty()) break
            items += page.items
            startIndex += page.items.size
            if (page.items.size < pageSize) break
        }
        return items
    }

    suspend fun getUhdItems(session: ServerSession, limit: Int = 30): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("IncludeItemTypes", "Movie,Series")
            parameter("Recursive", true)
            parameter("Is4K", true)
            parameter("SortBy", "PremiereDate")
            parameter("SortOrder", "Descending")
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
        }.body()
    }

    suspend fun getItem(session: ServerSession, itemId: String): BaseItemDto {
        return httpClient.get("${session.serverUrl}/Items/$itemId") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("Fields", DETAIL_FIELDS)
        }.body()
    }

    suspend fun getSeasons(session: ServerSession, seriesId: String): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Shows/$seriesId/Seasons") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("Fields", DEFAULT_FIELDS)
            parameter("SortBy", "IndexNumber")
        }.body()
    }

    suspend fun getEpisodes(
        session: ServerSession,
        seriesId: String,
        seasonId: String? = null,
    ): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Shows/$seriesId/Episodes") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("Fields", EPISODE_LIST_FIELDS)
            seasonId?.let { parameter("SeasonId", it) }
        }.body()
    }

    suspend fun getAdjacentEpisodes(
        session: ServerSession,
        seriesId: String,
        episodeId: String,
        limit: Int = 3,
    ): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Shows/$seriesId/Episodes") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("AdjacentTo", episodeId)
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
        }.body()
    }

    suspend fun getSimilar(session: ServerSession, itemId: String, limit: Int = 20): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Items/$itemId/Similar") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
        }.body()
    }

    suspend fun getItemCollections(session: ServerSession, itemId: String): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Items/$itemId/Collections") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("Fields", BROWSE_LIST_FIELDS)
        }.body()
    }

    suspend fun getCollectionItems(
        session: ServerSession,
        collectionId: String,
        limit: Int = 100,
    ): BaseItemDtoQueryResult {
        return httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("ParentId", collectionId)
            parameter("IncludeItemTypes", "Movie,Video")
            parameter("Recursive", true)
            parameter("SortBy", "PremiereDate,ProductionYear,SortName")
            parameter("SortOrder", "Ascending")
            parameter("Limit", limit)
            parameter("Fields", BROWSE_LIST_FIELDS)
        }.body()
    }

    suspend fun boxSetContainsItem(
        session: ServerSession,
        boxSetId: String,
        itemId: String,
    ): Boolean {
        val result = httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("ParentId", boxSetId)
            parameter("Ids", itemId)
            parameter("Recursive", true)
            parameter("Limit", 1)
            parameter("Fields", "ItemId")
        }.body<BaseItemDtoQueryResult>()
        return result.items.isNotEmpty()
    }

    suspend fun getBoxSets(
        session: ServerSession,
        limit: Int = 100,
        startIndex: Int = 0,
    ): BaseItemDtoQueryResult = getItemsByType(
        session = session,
        includeItemTypes = "BoxSet",
        sortBy = "SortName",
        sortOrder = "Ascending",
        limit = limit,
        startIndex = startIndex,
    )

    suspend fun searchHints(
        session: ServerSession,
        query: String,
        limit: Int = 12,
        startIndex: Int = 0,
        includeItemTypes: String = "Movie,Series,Person",
    ): SearchHintResult {
        return httpClient.get("${session.serverUrl}/Search/Hints") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("SearchTerm", query)
            parameter("UserId", session.user.id)
            parameter("IncludeItemTypes", includeItemTypes)
            parameter("Limit", limit)
            parameter("StartIndex", startIndex)
        }.body()
    }

    suspend fun search(
        session: ServerSession,
        query: String,
        limit: Int = 30,
        startIndex: Int = 0,
    ): SearchHintResult =
        searchHints(session, query, limit, startIndex, includeItemTypes = "Movie,Series")

    suspend fun getPlaybackInfo(
        session: ServerSession,
        itemId: String,
        startPositionTicks: Long = 0,
        maxStreamingBitrate: Long,
        deviceProfile: DeviceProfile,
        enableDirectPlay: Boolean = true,
        enableDirectStream: Boolean = true,
        enableTranscoding: Boolean = true,
        allowVideoStreamCopy: Boolean = true,
        allowAudioStreamCopy: Boolean = true,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
    ): PlaybackInfoResponse {
        val postResponse = runCatching {
            httpClient.post("${session.serverUrl}/Items/$itemId/PlaybackInfo") {
                header("Authorization", buildAuthorizationHeader(session))
                parameter("UserId", session.user.id)
                parameter("StartTimeTicks", startPositionTicks)
                contentType(ContentType.Application.Json)
                setBody(
                    PlaybackInfoRequest(
                        userId = session.user.id,
                        startTimeTicks = startPositionTicks,
                        maxStreamingBitrate = maxStreamingBitrate,
                        deviceProfile = deviceProfile,
                        enableDirectPlay = enableDirectPlay,
                        enableDirectStream = enableDirectStream,
                        enableTranscoding = enableTranscoding,
                        allowVideoStreamCopy = allowVideoStreamCopy,
                        allowAudioStreamCopy = allowAudioStreamCopy,
                        audioStreamIndex = audioStreamIndex,
                        subtitleStreamIndex = subtitleStreamIndex,
                    ),
                )
            }.body<PlaybackInfoResponse>()
        }.getOrNull()

        if (postResponse?.mediaSources?.isNotEmpty() == true) {
            return postResponse
        }

        return httpClient.get("${session.serverUrl}/Items/$itemId/PlaybackInfo") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("UserId", session.user.id)
            parameter("StartTimeTicks", startPositionTicks)
            audioStreamIndex?.let { parameter("AudioStreamIndex", it) }
            subtitleStreamIndex?.let { parameter("SubtitleStreamIndex", it) }
        }.body()
    }

    suspend fun getMediaSegments(session: ServerSession, itemId: String): MediaSegmentQueryResult {
        return httpClient.get("${session.serverUrl}/MediaSegments/$itemId") {
            header("Authorization", buildAuthorizationHeader(session))
        }.body()
    }

    suspend fun reportPlaybackStart(session: ServerSession, report: PlaybackStartReport) {
        httpClient.post("${session.serverUrl}/Sessions/Playing") {
            header("Authorization", buildAuthorizationHeader(session))
            contentType(ContentType.Application.Json)
            setBody(report)
        }
    }

    suspend fun reportPlaybackProgress(session: ServerSession, report: PlaybackProgressReport) {
        httpClient.post("${session.serverUrl}/Sessions/Playing/Progress") {
            header("Authorization", buildAuthorizationHeader(session))
            contentType(ContentType.Application.Json)
            setBody(report)
        }
    }

    suspend fun reportPlaybackStopped(
        session: ServerSession,
        itemId: String,
        positionTicks: Long,
        playSessionId: String?,
        mediaSourceId: String?,
    ) {
        httpClient.post("${session.serverUrl}/Sessions/Playing/Stopped") {
            header("Authorization", buildAuthorizationHeader(session))
            contentType(ContentType.Application.Json)
            setBody(
                PlaybackProgressReport(
                    itemId = itemId,
                    positionTicks = positionTicks,
                    playSessionId = playSessionId,
                    mediaSourceId = mediaSourceId,
                ),
            )
        }
    }

    suspend fun getSessions(
        session: ServerSession,
        controllableByUserId: String? = session.user.id,
        activeWithinSeconds: Int? = 120,
        deviceId: String? = null,
    ): List<com.finstream.shared.model.SessionInfoDto> {
        return httpClient.get("${session.serverUrl}/Sessions") {
            header("Authorization", buildAuthorizationHeader(session))
            controllableByUserId?.let { parameter("controllableByUserId", it) }
            activeWithinSeconds?.let { parameter("activeWithinSeconds", it) }
            deviceId?.let { parameter("deviceId", it) }
        }.body()
    }

    suspend fun postFullCapabilities(
        session: ServerSession,
        capabilities: com.finstream.shared.model.ClientCapabilitiesDto =
            com.finstream.shared.model.ClientCapabilitiesDto(),
        expireSessionOnUnauthorized: Boolean = true,
    ) {
        httpClient.post("${session.serverUrl}/Sessions/Capabilities/Full") {
            header("Authorization", buildAuthorizationHeader(session))
            if (!expireSessionOnUnauthorized) {
                attributes.put(SkipActiveSessionExpiry, Unit)
            }
            contentType(ContentType.Application.Json)
            setBody(capabilities)
        }
    }

    suspend fun remotePlay(
        session: ServerSession,
        targetSessionId: String,
        itemIds: List<String>,
        startPositionTicks: Long = 0L,
        playCommand: String = "PlayNow",
    ) {
        httpClient.post("${session.serverUrl}/Sessions/$targetSessionId/Playing") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("playCommand", playCommand)
            parameter("itemIds", itemIds.joinToString(","))
            parameter("startPositionTicks", startPositionTicks)
        }
    }

    suspend fun remotePlaystate(
        session: ServerSession,
        targetSessionId: String,
        command: String,
        seekPositionTicks: Long? = null,
    ) {
        httpClient.post("${session.serverUrl}/Sessions/$targetSessionId/Playing/$command") {
            header("Authorization", buildAuthorizationHeader(session))
            seekPositionTicks?.let { parameter("seekPositionTicks", it) }
        }
    }

    suspend fun addFavorite(session: ServerSession, itemId: String) {
        httpClient.post("${session.serverUrl}/Users/${session.user.id}/FavoriteItems/$itemId") {
            header("Authorization", buildAuthorizationHeader(session))
        }
    }

    suspend fun removeFavorite(session: ServerSession, itemId: String) {
        httpClient.delete("${session.serverUrl}/Users/${session.user.id}/FavoriteItems/$itemId") {
            header("Authorization", buildAuthorizationHeader(session))
        }
    }

    suspend fun setUserItemRatingLikes(session: ServerSession, itemId: String, likes: Boolean) {
        httpClient.post("${session.serverUrl}/Users/${session.user.id}/Items/$itemId/Rating?likes=$likes") {
            header("Authorization", buildAuthorizationHeader(session))
        }
    }

    suspend fun setUserItemRatingValue(session: ServerSession, itemId: String, rating: Double) {
        httpClient.post("${session.serverUrl}/Users/${session.user.id}/Items/$itemId/Rating?rating=$rating") {
            header("Authorization", buildAuthorizationHeader(session))
        }
    }

    suspend fun clearUserItemRating(session: ServerSession, itemId: String) {
        httpClient.delete("${session.serverUrl}/Users/${session.user.id}/Items/$itemId/Rating") {
            header("Authorization", buildAuthorizationHeader(session))
        }
    }

    suspend fun markPlayed(session: ServerSession, itemId: String) {
        httpClient.post("${session.serverUrl}/Users/${session.user.id}/PlayedItems/$itemId") {
            header("Authorization", buildAuthorizationHeader(session))
        }
    }

    suspend fun markUnplayed(session: ServerSession, itemId: String) {
        httpClient.delete("${session.serverUrl}/Users/${session.user.id}/PlayedItems/$itemId") {
            header("Authorization", buildAuthorizationHeader(session))
        }
    }

    fun imageUrl(
        session: ServerSession,
        itemId: String,
        imageType: String = "Primary",
        maxHeight: Int? = null,
        maxWidth: Int? = null,
        tag: String? = null,
        quality: Int = 90,
        format: String? = "webp",
    ): String = buildString {
        append(session.serverUrl)
        append("/Items/")
        append(itemId)
        append("/Images/")
        append(imageType)
        append("?")
        maxHeight?.let { append("maxHeight=$it&") }
        maxWidth?.let { append("maxWidth=$it&") }
        tag?.let { append("tag=$it&") }
        format?.let { append("format=$it&") }
        append("quality=$quality")
    }

    fun userImageUrl(session: ServerSession, userId: String, tag: String?): String? {
        if (tag == null) return null
        return "${session.serverUrl}/Users/$userId/Images/Primary?tag=$tag&format=webp&quality=90"
    }

    fun buildStreamUrl(
        session: ServerSession,
        itemId: String,
        mediaSourceId: String,
        container: String?,
        playSessionId: String?,
        startPositionTicks: Long = 0,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
    ): String = buildString {
        append(session.serverUrl)
        append("/Videos/")
        append(itemId)
        append("/stream?")
        append("Static=true&")
        append("MediaSourceId=$mediaSourceId&")
        append("DeviceId=${session.deviceId}&")
        playSessionId?.let { append("PlaySessionId=$it&") }
        if (startPositionTicks > 0) append("StartTimeTicks=$startPositionTicks&")
        audioStreamIndex?.let { append("AudioStreamIndex=$it&") }
        subtitleStreamIndex?.let { append("SubtitleStreamIndex=$it&") }
        container?.let { append("Container=$it&") }
        append("api_key=${encodedAccessToken(session)}")
    }

    fun buildHlsUrl(
        session: ServerSession,
        itemId: String,
        mediaSourceId: String,
        playSessionId: String?,
        maxStreamingBitrate: Long,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        enableAdaptiveBitrateStreaming: Boolean = true,
        allowAudioStreamCopy: Boolean = true,
        allowVideoStreamCopy: Boolean = true,
        breakOnNonKeyFrames: Boolean = false,
        maxAudioChannels: Int? = null,
        maxWidth: Int? = null,
        maxHeight: Int? = null,
        videoBitrate: Long? = null,
    ): String = buildString {
        append(session.serverUrl)
        append("/Videos/")
        append(itemId)
        append("/master.m3u8?")
        append("MediaSourceId=$mediaSourceId&")
        append("DeviceId=${session.deviceId}&")
        playSessionId?.let { append("PlaySessionId=$it&") }
        // Do not put StartTimeTicks on the HLS master URL. ExoPlayer/MPV copy query params onto
        // segment requests, and DynamicHlsController.GetDynamicSegment rejects them with
        // "StartTimeTicks is not allowed" (HTTP 400). Resume is handled via PlaybackInfo +
        // client-side seek after load.
        audioStreamIndex?.let { append("AudioStreamIndex=$it&") }
        subtitleStreamIndex?.let { append("SubtitleStreamIndex=$it&") }
        append("VideoCodec=h264&")
        append("AudioCodec=aac&")
        append("SegmentContainer=ts&")
        append("SegmentLength=3&")
        append("MinSegments=1&")
        append("AllowVideoStreamCopy=$allowVideoStreamCopy&")
        append("AllowAudioStreamCopy=$allowAudioStreamCopy&")
        if (breakOnNonKeyFrames) append("BreakOnNonKeyFrames=true&")
        if (maxAudioChannels != null) append("TranscodingMaxAudioChannels=$maxAudioChannels&")
        // Without an explicit target the server has no output bitrate to work with and its
        // resolution normalizer falls back to the lowest tier of its table, which turns a 1080p
        // source into a 416px wide picture. MaxStreamingBitrate alone does not reach that code.
        maxWidth?.let { append("MaxWidth=$it&") }
        maxHeight?.let { append("MaxHeight=$it&") }
        videoBitrate?.let { append("VideoBitrate=$it&") }
        append("MaxStreamingBitrate=$maxStreamingBitrate&")
        append("EnableAdaptiveBitrateStreaming=$enableAdaptiveBitrateStreaming&")
        append("api_key=${encodedAccessToken(session)}")
    }

    fun buildTranscodedStreamUrl(
        session: ServerSession,
        itemId: String,
        mediaSourceId: String,
        playSessionId: String?,
        maxStreamingBitrate: Long,
        startPositionTicks: Long = 0,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        allowAudioStreamCopy: Boolean = true,
        breakOnNonKeyFrames: Boolean = false,
    ): String = buildString {
        append(session.serverUrl)
        append("/Videos/")
        append(itemId)
        append("/stream.mp4?")
        append("Static=false&")
        append("MediaSourceId=$mediaSourceId&")
        append("DeviceId=${session.deviceId}&")
        playSessionId?.let { append("PlaySessionId=$it&") }
        if (startPositionTicks > 0) append("StartTimeTicks=$startPositionTicks&")
        audioStreamIndex?.let { append("AudioStreamIndex=$it&") }
        subtitleStreamIndex?.let { append("SubtitleStreamIndex=$it&") }
        append("VideoCodec=h264&")
        append("AudioCodec=aac&")
        append("VideoBitrate=$maxStreamingBitrate&")
        append("MaxStreamingBitrate=$maxStreamingBitrate&")
        append("AllowVideoStreamCopy=false&")
        append("AllowAudioStreamCopy=$allowAudioStreamCopy&")
        append("EnableAutoStreamCopy=false&")
        append("Context=Streaming&")
        append("TranscodingMaxAudioChannels=2&")
        if (breakOnNonKeyFrames) append("BreakOnNonKeyFrames=true&")
        append("api_key=${encodedAccessToken(session)}")
    }

    fun buildSubtitleUrl(
        session: ServerSession,
        itemId: String,
        mediaSourceId: String,
        streamIndex: Int,
    ): String = buildString {
        append(session.serverUrl)
        append("/Videos/")
        append(itemId)
        append("/")
        append(mediaSourceId)
        append("/Subtitles/")
        append(streamIndex)
        append("/Stream.vtt?api_key=")
        append(encodedAccessToken(session))
    }

    fun buildTrickplayTileUrl(
        session: ServerSession,
        itemId: String,
        width: Int,
        tileIndex: Int,
        mediaSourceId: String,
    ): String = buildString {
        append(session.serverUrl)
        append("/Videos/")
        append(itemId)
        append("/Trickplay/")
        append(width)
        append("/")
        append(tileIndex)
        append(".jpg?MediaSourceId=")
        append(mediaSourceId)
        append("&api_key=")
        append(encodedAccessToken(session))
    }

    /** Returns true when the FinStream Jellyfin plugin responds to Ping. */
    suspend fun pingFinStreamPlugin(session: ServerSession): Boolean =
        runCatching {
            val response = httpClient.get("${session.serverUrl}/FinStream/Ping") {
                header("Authorization", buildAuthorizationHeader(session))
            }
            response.status.value in 200..299
        }.getOrDefault(false)

    /**
     * Admin-managed browse layout from the FinStream plugin (no TMDB key).
     */
    suspend fun getFinStreamBrowseConfig(session: ServerSession): FinStreamClientConfig {
        return httpClient.get("${session.serverUrl}/FinStream/BrowseConfig") {
            header("Authorization", buildAuthorizationHeader(session))
        }.body()
    }

    /**
     * Library genres merged across languages/spellings by the FinStream plugin.
     * Throws on HTTP errors so callers can keep a previous catalog.
     */
    suspend fun getFinStreamGenres(session: ServerSession, lang: String): FinStreamGenreCatalogResponse {
        val response = httpClient.get("${session.serverUrl}/FinStream/Genres") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("lang", lang)
        }
        check(response.status.isSuccess()) { "FinStream/Genres HTTP ${response.status.value}" }
        return response.body()
    }

    /**
     * Cached Top 10 Jellyfin item ids from the FinStream plugin.
     * @param scope home | movies | series
     */
    suspend fun getFinStreamTop10(session: ServerSession, scope: String): FinStreamTop10Fetch {
        return runCatching {
            val httpResponse = httpClient.get("${session.serverUrl}/FinStream/Top10") {
                header("Authorization", buildAuthorizationHeader(session))
                parameter("scope", scope)
            }
            if (!httpResponse.status.isSuccess()) {
                println("[FinStream] Top10 scope=$scope HTTP ${httpResponse.status.value}")
                FinStreamTop10Fetch.Unavailable
            } else {
                val body = httpResponse.body<FinStreamIdListResponse>()
                println("[FinStream] Top10 scope=$scope itemIds=${body.itemIds.size}")
                FinStreamTop10Fetch.Available(body)
            }
        }.getOrElse { error ->
            println("[FinStream] Top10 scope=$scope failed: ${error.message}")
            FinStreamTop10Fetch.Unavailable
        }
    }

    /**
     * Movie recommendations/similar matched to the library (server-side TMDB).
     */
    suspend fun getFinStreamMovieSimilar(session: ServerSession, itemId: String): FinStreamIdListResponse {
        return httpClient.get("${session.serverUrl}/FinStream/MovieSimilar") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("itemId", itemId)
        }.body()
    }

    /**
     * TMDB franchise collection mapped to library ids (server-side cache).
     */
    suspend fun getFinStreamMovieCollection(
        session: ServerSession,
        itemId: String,
    ): FinStreamMovieCollectionResponse {
        return httpClient.get("${session.serverUrl}/FinStream/MovieCollection") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("itemId", itemId)
        }.body()
    }

    /**
     * TVDB official series universe mapped to library ids (server-side cache).
     */
    suspend fun getFinStreamSeriesCollection(
        session: ServerSession,
        itemId: String,
    ): FinStreamMovieCollectionResponse {
        return httpClient.get("${session.serverUrl}/FinStream/SeriesCollection") {
            header("Authorization", buildAuthorizationHeader(session))
            parameter("itemId", itemId)
        }.body()
    }

    /**
     * Loads items by id list, preserving request order when possible.
     * Falls back to per-id [getItem] when the batch Items?Ids= query returns too few rows
     * (common on some Jellyfin 10.11 user library paths even with Recursive=true).
     */
    suspend fun getItemsByIds(
        session: ServerSession,
        ids: List<String>,
        fields: String = BROWSE_LIST_FIELDS,
    ): List<BaseItemDto> {
        if (ids.isEmpty()) return emptyList()
        val batch = runCatching {
            val result = httpClient.get("${session.serverUrl}/Users/${session.user.id}/Items") {
                header("Authorization", buildAuthorizationHeader(session))
                parameter("Ids", ids.joinToString(","))
                // Required on Jellyfin 10.11 UserRootFolder path — without it Ids often returns [].
                parameter("Recursive", true)
                parameter("Limit", ids.size)
                parameter("Fields", fields)
            }.body<BaseItemDtoQueryResult>()
            matchItemsByRequestedIds(ids, result.items)
        }.getOrElse { emptyList() }

        if (batch.size >= ids.size) {
            return batch
        }

        println(
            "[FinStream] getItemsByIds batch weak requested=${ids.size} got=${batch.size}; " +
                "falling back to per-id getItem",
        )
        val have = batch.associateBy { normalizeJellyfinGuid(it.id) }.toMutableMap()
        val missing = ids.filter { normalizeJellyfinGuid(it) !in have }
        coroutineScope {
            missing.map { id ->
                async {
                    runCatching { getItem(session, id) }.getOrNull()?.let { item ->
                        have[normalizeJellyfinGuid(item.id)] = item
                    }
                }
            }.awaitAll()
        }
        return ids.mapNotNull { have[normalizeJellyfinGuid(it)] }
    }

    companion object {
        private const val BROWSE_LIST_FIELDS =
            "Overview,Genres,ProductionLocations,ImageTags,BackdropImageTags,ParentBackdropItemId,ParentBackdropImageTags,ParentLogoItemId,ParentLogoImageTag,ParentPrimaryImageItemId,ParentPrimaryImageTag,SeriesPrimaryImageTag,UserData,SeriesName,SeriesId,SeasonName,IndexNumber,ParentIndexNumber,RunTimeTicks,ProductionYear,PremiereDate,OfficialRating,CommunityRating,Is4K,DateCreated,ProviderIds"
        /** Poster tiles in genre rows: tile metadata + synopsis, without episode-heavy fields. */
        private const val GENRE_TILE_FIELDS =
            "Overview,Genres,ImageTags,BackdropImageTags,ParentLogoItemId,ParentLogoImageTag,ParentPrimaryImageItemId,ParentPrimaryImageTag,SeriesPrimaryImageTag,UserData,SeriesName,SeriesId,RunTimeTicks,ProductionYear,PremiereDate,OfficialRating,CommunityRating,Is4K,ProviderIds"
        private const val EPISODE_LIST_FIELDS = BROWSE_LIST_FIELDS
        private const val DEFAULT_FIELDS =
            "Overview,Genres,ProductionLocations,MediaSources,ImageTags,BackdropImageTags,ParentBackdropItemId,ParentBackdropImageTags,ParentLogoItemId,ParentLogoImageTag,ParentPrimaryImageItemId,ParentPrimaryImageTag,SeriesPrimaryImageTag,UserData,SeriesName,SeriesId,SeasonName,IndexNumber,ParentIndexNumber,RunTimeTicks,ProductionYear,OfficialRating,CommunityRating,People,RemoteTrailers,LocalTrailerIds,Is4K,DateCreated,ProviderIds"
        private const val DETAIL_FIELDS =
            "$DEFAULT_FIELDS,People,Studios,ChildCount,OfficialRating,CommunityRating,Trickplay"
    }
}
