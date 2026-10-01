package com.finstream.shared.presentation

/**
 * streaming-style title matching: special characters are transparent so typing
 * letters alone can strongly match titles like "X-Men" for query "x" / "xm".
 */
object SearchResultRanker {
    fun normalize(value: String): String =
        buildString(value.length) {
            for (ch in value) {
                if (ch.isLetterOrDigit()) {
                    append(ch.lowercaseChar())
                }
            }
        }

    /**
     * Higher is better. Stable sort should keep original order for equal scores.
     */
    fun score(title: String, query: String): Int {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isEmpty()) return 0

        val normalizedTitle = normalize(title)
        if (normalizedTitle.isEmpty()) return 0

        return when {
            normalizedTitle == normalizedQuery -> 400
            normalizedTitle.startsWith(normalizedQuery) -> 300
            titleWords(title).any { it.startsWith(normalizedQuery) } -> 200
            normalizedTitle.contains(normalizedQuery) -> 100
            else -> 0
        }
    }

    fun <T> rankedByTitle(items: List<T>, query: String, titleOf: (T) -> String): List<T> {
        if (query.isBlank() || items.size <= 1) return items
        return items
            .mapIndexed { index, item ->
                val title = titleOf(item)
                Ranked(item, score(title, query), normalize(title).length, index)
            }
            .sortedWith(
                compareByDescending<Ranked<T>> { it.score }
                    .thenBy { it.normalizedLength }
                    .thenBy { it.originalIndex },
            )
            .map { it.item }
    }

    private data class Ranked<T>(
        val item: T,
        val score: Int,
        val normalizedLength: Int,
        val originalIndex: Int,
    )

    private fun titleWords(title: String): List<String> {
        val words = mutableListOf<String>()
        val current = StringBuilder()
        for (ch in title) {
            if (ch.isLetterOrDigit()) {
                current.append(ch.lowercaseChar())
            } else if (current.isNotEmpty()) {
                words += current.toString()
                current.clear()
            }
        }
        if (current.isNotEmpty()) {
            words += current.toString()
        }
        return words
    }
}
