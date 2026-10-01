package com.finstream.shared.api

import com.finstream.shared.model.UserPolicy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object UserPolicyJson {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = true
        encodeDefaults = true
        isLenient = true
    }

    fun parseUserPolicy(rawUserJson: String): JsonObject {
        val user = json.parseToJsonElement(rawUserJson).jsonObject
        return user["Policy"]?.jsonObject ?: JsonObject(emptyMap())
    }

    fun mergeParentalSettings(
        policy: JsonObject,
        maxParentalRating: Int?,
        blockUnratedItems: List<String>,
    ): JsonObject = ensureRequiredProviderIds(
        buildJsonObject {
            policy.forEach { (key, value) ->
                if (key != "MaxParentalRating" && key != "BlockUnratedItems") {
                    put(key, value)
                }
            }
            if (maxParentalRating != null) {
                put("MaxParentalRating", JsonPrimitive(maxParentalRating))
            } else {
                put("MaxParentalRating", JsonNull)
            }
            put(
                "BlockUnratedItems",
                JsonArray(blockUnratedItems.map { JsonPrimitive(it) }),
            )
        },
    )

    private fun ensureRequiredProviderIds(policy: JsonObject): JsonObject {
        val authProvider = policy["AuthenticationProviderId"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: UserPolicy.DEFAULT_AUTH_PROVIDER
        val passwordResetProvider = policy["PasswordResetProviderId"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: UserPolicy.DEFAULT_PASSWORD_RESET_PROVIDER

        return buildJsonObject {
            policy.forEach { (key, value) -> put(key, value) }
            put("AuthenticationProviderId", JsonPrimitive(authProvider))
            put("PasswordResetProviderId", JsonPrimitive(passwordResetProvider))
        }
    }
}
