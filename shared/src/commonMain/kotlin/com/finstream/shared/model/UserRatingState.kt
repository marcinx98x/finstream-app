package com.finstream.shared.model

const val USER_RATING_LOVE_THRESHOLD = 9.0
const val USER_RATING_LOVE_VALUE = 10.0

enum class UserRatingState {
    None,
    Dislike,
    Like,
    Love,
}

fun UserItemDataDto?.resolveUserRatingState(): UserRatingState {
    val data = this ?: return UserRatingState.None
    val rating = data.rating
    if (rating != null && rating >= USER_RATING_LOVE_THRESHOLD) {
        return UserRatingState.Love
    }
    return when (data.likes) {
        true -> UserRatingState.Like
        false -> UserRatingState.Dislike
        null -> UserRatingState.None
    }
}
