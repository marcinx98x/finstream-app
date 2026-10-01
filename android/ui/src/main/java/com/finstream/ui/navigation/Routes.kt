package com.finstream.ui.navigation

object Routes {
    const val SPLASH = "splash"
    const val SERVER = "server"
    const val LOGIN = "login"
    const val PROFILES = "profiles"
    const val ADD_PROFILE = "add_profile?userId={userId}"

    fun addProfile(userId: String? = null): String =
        if (userId.isNullOrBlank()) {
            "add_profile?userId="
        } else {
            "add_profile?userId=$userId"
        }
    const val EDIT_PROFILE = "edit_profile/{userId}"
    const val HOME = "home"
    const val DETAIL = "detail/{itemId}?season={season}&episode={episode}"
    const val SEARCH = "search"
    const val MY_LIST = "my_list"
    const val DOWNLOADS = "downloads"
    const val CATALOG = "catalog/{type}"
    const val PLAYER = "player/{itemId}?startTicks={startTicks}"
    const val SETTINGS = "settings"
    const val TRAILER = "trailer?trailerItemId={trailerItemId}&title={title}"

    fun detail(
        itemId: String,
        preferredSeasonNumber: Int? = null,
        focusEpisodeId: String? = null,
    ): String {
        val params = buildList {
            if (preferredSeasonNumber != null) add("season=$preferredSeasonNumber")
            if (!focusEpisodeId.isNullOrBlank()) add("episode=$focusEpisodeId")
        }
        return if (params.isEmpty()) {
            "detail/$itemId"
        } else {
            "detail/$itemId?${params.joinToString("&")}"
        }
    }
    fun editProfile(userId: String) = "edit_profile/$userId"
    fun catalog(type: String) = "catalog/$type"
    fun player(itemId: String, startTicks: Long = 0) = "player/$itemId?startTicks=$startTicks"
    fun trailer(trailerItemId: String, title: String): String {
        val encodedTrailerItemId = java.net.URLEncoder.encode(trailerItemId, Charsets.UTF_8.name())
        val encodedTitle = java.net.URLEncoder.encode(title, Charsets.UTF_8.name())
        return "trailer?trailerItemId=$encodedTrailerItemId&title=$encodedTitle"
    }
}
