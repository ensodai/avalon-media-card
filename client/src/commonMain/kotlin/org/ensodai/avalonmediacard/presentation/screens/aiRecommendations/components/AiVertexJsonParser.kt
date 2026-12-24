package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val FIELD_PROJECT_ID = "project_id"
private const val FIELD_CLIENT_EMAIL = "client_email"
private const val FIELD_PRIVATE_KEY = "private_key"
private const val MASK_PREFIX_LENGTH = 4
private const val MASK_ELLIPSIS = "…"

internal sealed interface VertexJsonStatus {
    data object Empty : VertexJsonStatus
    data object Invalid : VertexJsonStatus
    data class Valid(
        val projectId: String,
        val maskedEmail: String
    ) : VertexJsonStatus
}

internal fun parseVertexServiceAccountJson(raw: String): VertexJsonStatus {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return VertexJsonStatus.Empty
    return try {
        val obj = Json.parseToJsonElement(trimmed).jsonObject
        val projectId = obj[FIELD_PROJECT_ID]?.jsonPrimitive?.content?.trim().orEmpty()
        val clientEmail = obj[FIELD_CLIENT_EMAIL]?.jsonPrimitive?.content?.trim().orEmpty()
        val privateKey = obj[FIELD_PRIVATE_KEY]?.jsonPrimitive?.content?.trim().orEmpty()
        if (projectId.isEmpty() || clientEmail.isEmpty() || privateKey.isEmpty()) {
            VertexJsonStatus.Invalid
        } else {
            VertexJsonStatus.Valid(
                projectId = projectId,
                maskedEmail = maskServiceAccountEmail(clientEmail)
            )
        }
    } catch (_: SerializationException) {
        VertexJsonStatus.Invalid
    } catch (_: IllegalArgumentException) {
        VertexJsonStatus.Invalid
    }
}

private fun maskServiceAccountEmail(email: String): String {
    val atIndex = email.indexOf('@')
    if (atIndex <= MASK_PREFIX_LENGTH) return email
    val prefix = email.substring(0, MASK_PREFIX_LENGTH)
    val domain = email.substring(atIndex)
    return "$prefix$MASK_ELLIPSIS$domain"
}
