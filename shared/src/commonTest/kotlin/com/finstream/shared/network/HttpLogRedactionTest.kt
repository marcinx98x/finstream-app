package com.finstream.shared.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class HttpLogRedactionTest {
    @Test
    fun redactsAuthorizationApiKeyAndEmbyToken() {
        val raw = """
            Authorization: Bearer secret-token
            GET /Items?api_key=abc123&foo=1
            X-Emby-Token: emby-secret
        """.trimIndent()
        val redacted = redactHttpLogMessage(raw)
        assertFalse(redacted.contains("secret-token"))
        assertFalse(redacted.contains("abc123"))
        assertFalse(redacted.contains("emby-secret"))
        assertEquals(
            """
            Authorization: Bearer ***
            GET /Items?api_key=***&foo=1
            X-Emby-Token: ***
            """.trimIndent(),
            redacted,
        )
    }
}
