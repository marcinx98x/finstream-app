package com.finstream.shared.model

import com.finstream.shared.playback.TrickplayManifest
import com.finstream.shared.playback.parseTrickplayManifest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AuthenticationResult(
    @SerialName("AccessToken") val accessToken: String,
    @SerialName("User") val user: UserDto,
    @SerialName("ServerId") val serverId: String? = null,
)

@Serializable
data class UserDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null,
    @SerialName("HasPassword") val hasPassword: Boolean = true,
    @SerialName("Policy") val policy: UserPolicy? = null,
)

@Serializable
data class UserPolicy(
    @SerialName("IsAdministrator") val isAdministrator: Boolean = false,
    @SerialName("IsHidden") val isHidden: Boolean = false,
    @SerialName("IsDisabled") val isDisabled: Boolean = false,
    @SerialName("MaxParentalRating") val maxParentalRating: Int? = null,
    @SerialName("BlockUnratedItems") val blockUnratedItems: List<String>? = null,
    @SerialName("AuthenticationProviderId") val authenticationProviderId: String = "",
    @SerialName("PasswordResetProviderId") val passwordResetProviderId: String = "",
    @SerialName("EnableAllFolders") val enableAllFolders: Boolean = true,
    @SerialName("EnableMediaPlayback") val enableMediaPlayback: Boolean = true,
    @SerialName("EnableContentDownloading") val enableContentDownloading: Boolean = true,
) {
    fun withRequiredProviderIds(): UserPolicy = copy(
        authenticationProviderId = authenticationProviderId.ifBlank { DEFAULT_AUTH_PROVIDER },
        passwordResetProviderId = passwordResetProviderId.ifBlank { DEFAULT_PASSWORD_RESET_PROVIDER },
    )

    companion object {
        const val DEFAULT_AUTH_PROVIDER =
            "Jellyfin.Server.Implementations.Users.DefaultAuthenticationProvider"
        const val DEFAULT_PASSWORD_RESET_PROVIDER =
            "Jellyfin.Server.Implementations.Users.DefaultPasswordResetProvider"
    }
}

@Serializable
data class PublicSystemInfo(
    @SerialName("ServerName") val serverName: String? = null,
    @SerialName("Version") val version: String? = null,
    @SerialName("Id") val id: String? = null,
)

@Serializable
data class AuthenticateByNameRequest(
    @SerialName("Username") val username: String,
    @SerialName("Pw") val password: String,
)

@Serializable
data class BaseItemDtoQueryResult(
    @SerialName("Items") val items: List<BaseItemDto> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
)

@Serializable
data class BaseItemDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("Type") val type: String,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("PremiereDate") val premiereDate: String? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("CommunityRating") val communityRating: Float? = null,
    @SerialName("OfficialRating") val officialRating: String? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("ProductionLocations") val productionLocations: List<String> = emptyList(),
    @SerialName("People") val people: List<PersonDto> = emptyList(),
    @SerialName("Studios") val studios: List<NameIdPair> = emptyList(),
    @SerialName("ParentBackdropItemId") val parentBackdropItemId: String? = null,
    @SerialName("ParentBackdropImageTags") val parentBackdropImageTags: List<String> = emptyList(),
    @SerialName("ParentLogoItemId") val parentLogoItemId: String? = null,
    @SerialName("ParentLogoImageTag") val parentLogoImageTag: String? = null,
    @SerialName("ParentPrimaryImageItemId") val parentPrimaryImageItemId: String? = null,
    @SerialName("ParentPrimaryImageTag") val parentPrimaryImageTag: String? = null,
    @SerialName("SeriesPrimaryImageTag") val seriesPrimaryImageTag: String? = null,
    @SerialName("BackdropImageTags") val backdropImageTags: List<String> = emptyList(),
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeasonId") val seasonId: String? = null,
    @SerialName("SeasonName") val seasonName: String? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("UserData") val userData: UserItemDataDto? = null,
    @SerialName("MediaSources") val mediaSources: List<MediaSourceInfo> = emptyList(),
    @SerialName("ChildCount") val childCount: Int? = null,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("RemoteTrailers") val remoteTrailers: List<MediaUrlInfo> = emptyList(),
    @SerialName("LocalTrailerIds") val localTrailerIds: List<String> = emptyList(),
    @SerialName("ProviderIds") val providerIds: Map<String, String> = emptyMap(),
    @SerialName("Is4K") val is4K: Boolean? = null,
    @SerialName("DateCreated") val dateCreated: String? = null,
    @SerialName("Trickplay") val trickplay: Map<String, Map<String, TrickplayManifestDto>>? = null,
)

@Serializable
data class TrickplayManifestDto(
    @SerialName("Width") val width: Int = 0,
    @SerialName("Height") val height: Int = 0,
    @SerialName("TileWidth") val tileWidth: Int = 0,
    @SerialName("TileHeight") val tileHeight: Int = 0,
    @SerialName("ThumbnailCount") val thumbnailCount: Int = 0,
    @SerialName("Interval") val interval: Int = 0,
)

@Serializable
data class TrailerRemoteSearchQuery(
    @SerialName("SearchInfo") val searchInfo: TrailerSearchInfo,
    @SerialName("ItemId") val itemId: String,
)

@Serializable
data class TrailerSearchInfo(
    @SerialName("Name") val name: String,
    @SerialName("Year") val year: Int? = null,
    @SerialName("MetadataLanguage") val metadataLanguage: String = "en",
    @SerialName("ProviderIds") val providerIds: Map<String, String> = emptyMap(),
)

@Serializable
data class RemoteSearchResult(
    @SerialName("Name") val name: String? = null,
    @SerialName("ProviderIds") val providerIds: Map<String, String> = emptyMap(),
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("Overview") val overview: String? = null,
)

@Serializable
data class MediaUrlInfo(
    @SerialName("Url") val url: String,
    @SerialName("Name") val name: String? = null,
)

@Serializable
data class PersonDto(
    @SerialName("Id") val id: String? = null,
    @SerialName("Name") val name: String,
    @SerialName("Role") val role: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null,
)

@Serializable
data class NameIdPair(
    @SerialName("Id") val id: String? = null,
    @SerialName("Name") val name: String,
)

@Serializable
data class UserItemDataDto(
    @SerialName("Played") val played: Boolean = false,
    @SerialName("IsFavorite") val isFavorite: Boolean = false,
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0,
    @SerialName("PlayedPercentage") val playedPercentage: Double? = null,
    @SerialName("PlayCount") val playCount: Int = 0,
    @SerialName("LastPlayedDate") val lastPlayedDate: String? = null,
    @SerialName("Likes") val likes: Boolean? = null,
    @SerialName("Rating") val rating: Double? = null,
)

@Serializable
data class MediaSourceInfo(
    @SerialName("Id") val id: String,
    @SerialName("Container") val container: String? = null,
    @SerialName("Name") val name: String? = null,
    @SerialName("SupportsDirectPlay") val supportsDirectPlay: Boolean = false,
    @SerialName("SupportsDirectStream") val supportsDirectStream: Boolean = false,
    @SerialName("SupportsTranscoding") val supportsTranscoding: Boolean = false,
    @SerialName("MediaStreams") val mediaStreams: List<MediaStream> = emptyList(),
)

@Serializable
data class MediaStream(
    @SerialName("Index") val index: Int,
    @SerialName("Type") val type: String,
    @SerialName("Codec") val codec: String? = null,
    @SerialName("Language") val language: String? = null,
    @SerialName("DisplayTitle") val displayTitle: String? = null,
    @SerialName("IsDefault") val isDefault: Boolean = false,
    @SerialName("IsExternal") val isExternal: Boolean = false,
    @SerialName("Channels") val channels: Int? = null,
    @SerialName("Height") val height: Int? = null,
    @SerialName("Width") val width: Int? = null,
    @SerialName("BitRate") val bitRate: Long? = null,
    @SerialName("Profile") val profile: String? = null,
    @SerialName("Level") val level: Double? = null,
    @SerialName("RealFrameRate") val realFrameRate: Float? = null,
    @SerialName("AverageFrameRate") val averageFrameRate: Float? = null,
)

@Serializable
data class PlaybackInfoResponse(
    @SerialName("MediaSources") val mediaSources: List<MediaSourceInfo> = emptyList(),
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("ErrorCode") val errorCode: String? = null,
)

@Serializable
data class SearchHintResult(
    @SerialName("SearchHints") val searchHints: List<SearchHint> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
)

@Serializable
data class SearchHint(
    @SerialName("ItemId") val itemId: String,
    @SerialName("Name") val name: String,
    @SerialName("Type") val type: String,
    @SerialName("ProductionYear") val productionYear: Int? = null,
)

@Serializable
data class MediaSegmentDto(
    @SerialName("Id") val id: String,
    @SerialName("ItemId") val itemId: String,
    @SerialName("Type") val type: String,
    @SerialName("StartTicks") val startTicks: Long,
    @SerialName("EndTicks") val endTicks: Long,
)

@Serializable
data class MediaSegmentQueryResult(
    @SerialName("Items") val items: List<MediaSegmentDto> = emptyList(),
)

@Serializable
data class PlaybackProgressReport(
    @SerialName("ItemId") val itemId: String,
    @SerialName("PositionTicks") val positionTicks: Long,
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("PlayMethod") val playMethod: String = "DirectStream",
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
)

@Serializable
data class PlaybackStartReport(
    @SerialName("ItemId") val itemId: String,
    @SerialName("PositionTicks") val positionTicks: Long = 0,
    @SerialName("PlayMethod") val playMethod: String = "DirectStream",
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
)

@Serializable
enum class JellyfinItemType(val apiValue: String) {
    Movie("Movie"),
    Series("Series"),
    Season("Season"),
    Episode("Episode"),
    CollectionFolder("CollectionFolder"),
    Folder("Folder"),
    ;

    companion object {
        fun fromApi(value: String): JellyfinItemType? = entries.find { it.apiValue == value }
    }
}

@Serializable
data class MediaItem(
    val id: String,
    val name: String,
    val type: JellyfinItemType,
    val overview: String?,
    val productionYear: Int?,
    val premiereDate: String? = null,
    val runTimeTicks: Long?,
    val officialRating: String?,
    val communityRating: Float? = null,
    val genres: List<String>,
    val productionLocations: List<String>,
    val people: List<PersonDto>,
    val seriesName: String?,
    val seriesId: String?,
    val seasonName: String?,
    val indexNumber: Int?,
    val parentIndexNumber: Int?,
    val playedPercentage: Double?,
    val playbackPositionTicks: Long,
    val isFavorite: Boolean,
    val played: Boolean,
    val lastPlayedDate: String? = null,
    val imageTags: Map<String, String>,
    val backdropImageTags: List<String>,
    val parentBackdropItemId: String?,
    val parentBackdropImageTags: List<String>,
    val parentLogoItemId: String?,
    val parentLogoImageTag: String?,
    val parentPrimaryImageItemId: String?,
    val parentPrimaryImageTag: String?,
    val seriesPrimaryImageTag: String?,
    val childCount: Int?,
    val mediaSources: List<MediaSourceInfo>,
    val remoteTrailers: List<MediaUrlInfo> = emptyList(),
    val localTrailerIds: List<String> = emptyList(),
    val providerIds: Map<String, String> = emptyMap(),
    val is4K: Boolean? = null,
    val dateCreated: String? = null,
    val trickplayManifests: Map<String, TrickplayManifest> = emptyMap(),
    val userRatingState: UserRatingState = UserRatingState.None,
)

fun BaseItemDto.toMediaItem(): MediaItem = MediaItem(
    id = id,
    name = name,
    type = JellyfinItemType.fromApi(type) ?: JellyfinItemType.Movie,
    overview = overview,
    productionYear = productionYear,
    premiereDate = premiereDate,
    runTimeTicks = runTimeTicks,
    officialRating = officialRating,
    communityRating = communityRating,
    genres = genres,
    productionLocations = productionLocations,
    people = people,
    seriesName = seriesName,
    seriesId = seriesId,
    seasonName = seasonName,
    indexNumber = indexNumber,
    parentIndexNumber = parentIndexNumber,
    playedPercentage = userData?.playedPercentage,
    playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
    isFavorite = userData?.isFavorite ?: false,
    played = userData?.played ?: false,
    lastPlayedDate = userData?.lastPlayedDate,
    imageTags = imageTags,
    backdropImageTags = backdropImageTags,
    parentBackdropItemId = parentBackdropItemId,
    parentBackdropImageTags = parentBackdropImageTags,
    parentLogoItemId = parentLogoItemId,
    parentLogoImageTag = parentLogoImageTag,
    parentPrimaryImageItemId = parentPrimaryImageItemId,
    parentPrimaryImageTag = parentPrimaryImageTag,
    seriesPrimaryImageTag = seriesPrimaryImageTag,
    childCount = childCount,
    mediaSources = mediaSources,
    remoteTrailers = remoteTrailers,
    localTrailerIds = localTrailerIds,
    providerIds = providerIds,
    is4K = is4K,
    dateCreated = dateCreated,
    trickplayManifests = trickplay?.mapNotNull { (sourceId, resolutions) ->
        parseTrickplayManifest(
            trickplayBySource = mapOf(sourceId to resolutions),
            mediaSourceId = sourceId,
        )?.let { sourceId to it }
    }?.toMap().orEmpty(),
    userRatingState = userData.resolveUserRatingState(),
)

fun MediaItem.displayTitleForLogo(): String = when (type) {
    JellyfinItemType.Episode -> seriesName?.takeIf { it.isNotBlank() } ?: name
    else -> name
}

@Serializable
data class ContentRow(
    val id: String,
    val titleKey: String,
    val items: List<MediaItem>,
    val displayTitle: String? = null,
)

fun ContentRow.isContinueWatchingRow(): Boolean =
    id == "continue_watching" || titleKey == "row_continue_watching"

data class PagedMediaItems(
    val items: List<MediaItem>,
    val totalCount: Int,
    val startIndex: Int,
    val hasMore: Boolean,
)

const val ALL_MOVIES_ROW_ID = "all_movies"
const val ALL_SERIES_ROW_ID = "all_series"
const val TOP_10_HOME_ROW_ID = "top_10_home"
const val TOP_10_MOVIES_ROW_ID = "top_10_movies"
const val TOP_10_SERIES_ROW_ID = "top_10_series"
const val ROW_TOP_10 = "row_top_10"
const val ROW_TOP_10_MOVIES = "row_top_10_movies"
const val ROW_TOP_10_SERIES = "row_top_10_series"

fun ContentRow.isTop10Row(): Boolean =
    titleKey == ROW_TOP_10 ||
        titleKey == ROW_TOP_10_MOVIES ||
        titleKey == ROW_TOP_10_SERIES

@Serializable
data class HomeScreenData(
    val heroItem: MediaItem?,
    val heroCarouselItems: List<MediaItem> = emptyList(),
    val rows: List<ContentRow>,
    val newEpisodeSeriesIds: Set<String> = emptySet(),
)

data class LocalTrailer(
    val itemId: String,
    val title: String,
)

data class TrailerSource(
    val itemId: String,
    val trailerItemId: String,
    val title: String,
)

/**
 * Browse/hero preview: LocalTrailer or content clip (episode/movie; series falls back to an episode).
 * [maxDurationMs] null = play until natural end (LocalTrailer).
 */
data class PreviewClipSource(
    val browseItemId: String,
    val playbackItemId: String,
    val startPositionTicks: Long = 0L,
    val maxDurationMs: Long? = null,
    val title: String = "",
    val reportPlayback: Boolean = true,
)

enum class TrailerPlaybackStrategy {
    /** Same session/URL path as movies in PlayerViewModel. */
    StandardMoviePath,
    HlsTranscode,
    ProgressiveTranscode,
    Direct,
}

data class PlaybackStream(
    val itemId: String,
    val mediaSourceId: String,
    val url: String,
    val isTranscoded: Boolean,
    val playMethod: PlayMethod,
    val playSessionId: String?,
    val trailerStrategy: TrailerPlaybackStrategy? = null,
    val playbackInfoRetried: Boolean = false,
    /** Codec fingerprint of the source video, used to remember decoder failures across sessions. */
    val videoSignature: String? = null,
    /** Same Authorization value the API calls use. The file URL's api_key is not enough on its own. */
    val authorizationHeader: String? = null,
)

data class MediaSegment(
    val type: String,
    val startTicks: Long,
    val endTicks: Long,
)

data class PlayerAudioTrack(
    val index: Int,
    val label: String,
    val language: String?,
    val isDefault: Boolean,
    val channels: Int? = null,
)

data class PlayerSubtitleTrack(
    val index: Int,
    val label: String,
    val language: String?,
    val isDefault: Boolean,
    val isExternal: Boolean,
)

data class PlaybackSession(
    val stream: PlaybackStream,
    val mediaSource: MediaSourceInfo,
    val audioTracks: List<PlayerAudioTrack>,
    val subtitleTracks: List<PlayerSubtitleTrack>,
    val segments: List<MediaSegment>,
    val selectedAudioIndex: Int?,
    val selectedSubtitleIndex: Int?,
)
