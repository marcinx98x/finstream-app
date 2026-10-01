package com.finstream.shared.model

import com.finstream.shared.i18n.Strings

object ParentalRatingSettings {
    const val DEFAULT_CHILD_AGE = 10

    val ageOptions: List<Int?> = listOf(null, 2, 7, 10, 12, 16, 18)

    val defaultBlockUnratedItems = listOf(
        "Movie",
        "Episode",
        "MusicVideo",
        "Trailer",
        "Book",
        "Music",
        "Game",
        "Photo",
    )

    fun isChildProfile(maxParentalRating: Int?): Boolean = maxParentalRating != null

    fun ageLabel(age: Int?): String = when (age) {
        null -> Strings.get(Strings.StringKey.AGE_RATING_ALL)
        2 -> Strings.get(Strings.StringKey.AGE_RATING_2)
        7 -> Strings.get(Strings.StringKey.AGE_RATING_7)
        10 -> Strings.get(Strings.StringKey.AGE_RATING_10)
        12 -> Strings.get(Strings.StringKey.AGE_RATING_12)
        16 -> Strings.get(Strings.StringKey.AGE_RATING_16)
        18 -> Strings.get(Strings.StringKey.AGE_RATING_18)
        else -> "$age+"
    }
}
