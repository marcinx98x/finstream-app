package com.finstream.shared.presentation

/**
 * Expands alphanumeric queries so Jellyfin SearchTerm can match titles that
 * require punctuation (e.g. "xmen" → "x-men" / "x men" for "X-Men").
 */
object SearchQueryExpander {
    private const val MinLength = 3
    private const val MaxLength = 12

    fun variants(query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.length !in MinLength..MaxLength) return listOf(trimmed).filter { it.isNotEmpty() }
        if (!trimmed.all { it.isLetterOrDigit() }) return listOf(trimmed)

        val expanded = linkedSetOf(trimmed)
        for (i in 1 until trimmed.length) {
            val left = trimmed.substring(0, i)
            val right = trimmed.substring(i)
            expanded += "$left-$right"
            expanded += "$left $right"
        }
        return expanded.toList()
    }
}
