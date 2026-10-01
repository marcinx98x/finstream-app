package com.finstream.shared.network

fun candidateServerUrls(input: String): List<String> {
    val trimmed = input.trim().trimEnd('/')
    if (trimmed.isBlank()) return emptyList()
    return when {
        trimmed.startsWith("https://", ignoreCase = true) -> listOf(trimmed)
        trimmed.startsWith("http://", ignoreCase = true) -> listOf(trimmed)
        else -> listOf("https://$trimmed", "http://$trimmed")
    }
}

suspend fun <T> resolveReachableServerUrl(
    input: String,
    probe: suspend (String) -> T,
): String {
    val candidates = candidateServerUrls(input)
    require(candidates.isNotEmpty()) { "Server URL is required" }

    var lastError: Throwable? = null
    for (candidate in candidates) {
        val result = runCatching { probe(candidate) }
        if (result.isSuccess) {
            return candidate
        }
        lastError = result.exceptionOrNull()
    }
    throw lastError ?: IllegalStateException("Failed to connect to server")
}
