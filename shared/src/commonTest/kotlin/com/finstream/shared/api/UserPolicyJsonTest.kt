package com.finstream.shared.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

class UserPolicyJsonTest {
    @Test
    fun mergeParentalSettings_preservesExistingPolicyFields() {
        val current = buildJsonObject {
            put("EnableAllFolders", JsonPrimitive(false))
            put("EnabledFolders", kotlinx.serialization.json.JsonArray(emptyList()))
            put("EnableMediaPlayback", JsonPrimitive(true))
            put("MaxParentalRating", JsonPrimitive(18))
            put("AuthenticationProviderId", JsonPrimitive("existing-auth"))
            put("PasswordResetProviderId", JsonPrimitive("existing-reset"))
        }

        val merged = UserPolicyJson.mergeParentalSettings(
            policy = current,
            maxParentalRating = 10,
            blockUnratedItems = listOf("Movie", "Episode"),
        )

        assertEquals("false", merged["EnableAllFolders"]?.jsonPrimitive?.content)
        assertEquals(10, merged["MaxParentalRating"]?.jsonPrimitive?.content?.toInt())
        assertEquals(2, merged["BlockUnratedItems"]?.jsonArray?.size)
        assertEquals("existing-auth", merged["AuthenticationProviderId"]?.jsonPrimitive?.content)
        assertEquals("existing-reset", merged["PasswordResetProviderId"]?.jsonPrimitive?.content)
    }

    @Test
    fun mergeParentalSettings_clearsParentalRatingWhenDisabled() {
        val current = buildJsonObject {
            put("MaxParentalRating", JsonPrimitive(12))
            put("BlockUnratedItems", kotlinx.serialization.json.JsonArray(listOf(JsonPrimitive("Movie"))))
        }

        val merged = UserPolicyJson.mergeParentalSettings(
            policy = current,
            maxParentalRating = null,
            blockUnratedItems = emptyList(),
        )

        assertEquals(JsonNull, merged["MaxParentalRating"])
        assertEquals(0, merged["BlockUnratedItems"]?.jsonArray?.size)
    }

    @Test
    fun parseUserPolicy_readsPolicyFromUserPayload() {
        val raw = """
            {
              "Id": "user-1",
              "Policy": {
                "MaxParentalRating": 7,
                "EnableAllFolders": true
              }
            }
        """.trimIndent()

        val policy = UserPolicyJson.parseUserPolicy(raw)

        assertEquals(7, policy["MaxParentalRating"]?.jsonPrimitive?.content?.toInt())
        assertEquals(true, policy["EnableAllFolders"]?.jsonPrimitive?.content?.toBoolean())
    }
}
