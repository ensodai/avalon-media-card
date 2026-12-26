package org.ensodai.avalonmediacard.rpc

import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import java.util.Base64
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.UpdateGlobalIntegrationSettingsRequest
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository

private const val ADMIN_TEST_TIMEOUT_MS = 6_000L

internal suspend fun readAdminBoolSetting(
    repository: SystemSettingsRepository,
    key: String,
    default: Boolean
): Boolean = repository.getSetting(key)?.toBooleanStrictOrNull() ?: default

internal suspend fun saveGlobalStringSettings(
    repository: SystemSettingsRepository,
    request: UpdateGlobalIntegrationSettingsRequest
) {
    val entries = listOf(
        "tmdb_read_token" to request.tmdbReadToken,
        "torrserver_host" to request.torrServerHost?.trim()?.trimEnd('/'),
        "torrserver_login" to request.torrServerLogin,
        "torrserver_password" to request.torrServerPassword,
        "prowlarr_url" to request.prowlarrUrl?.trim()?.trimEnd('/'),
        "prowlarr_api_key" to request.prowlarrApiKey,
        "jackett_url" to request.jackettUrl?.trim()?.trimEnd('/'),
        "jackett_api_key" to request.jackettApiKey
    )
    entries.forEach { (key, value) ->
        value?.let { repository.saveSetting(key, it.trim()) }
    }
}

internal suspend fun saveGlobalBooleanSettings(
    repository: SystemSettingsRepository,
    request: UpdateGlobalIntegrationSettingsRequest
) {
    val entries = listOf(
        "tmdb_share_with_users" to request.tmdbShareWithUsers,
        "torrserver_share_with_users" to request.torrServerShareWithUsers,
        "torrserver_use_gst" to request.torrServerUseGst,
        "prowlarr_share_with_users" to request.prowlarrShareWithUsers,
        "jackett_share_with_users" to request.jackettShareWithUsers
    )
    entries.forEach { (key, value) ->
        value?.let { repository.saveSetting(key, it.toString()) }
    }
}

internal suspend inline fun probeAdminEndpoint(
    serviceName: String,
    authErrorText: String,
    crossinline requestBlock: suspend () -> HttpResponse
): AdminActionResponse = suspendRunCatching {
    val response = requestBlock()
    when (response.status) {
        HttpStatusCode.OK -> AdminActionResponse(success = true)
        HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden ->
            AdminActionResponse(success = false, error = "Ошибка авторизации $serviceName: $authErrorText")
        else -> AdminActionResponse(
            success = false,
            error = "$serviceName вернул код ошибки ${response.status.value}"
        )
    }
}.getOrElse { e ->
    AdminActionResponse(
        success = false,
        error = "Не удалось подключиться к $serviceName: ${e.message ?: "Сервер недоступен"}"
    )
}

internal suspend inline fun runAdminAction(crossinline block: suspend () -> AdminActionResponse): AdminActionResponse =
    suspendRunCatching { block() }.getOrElse { e ->
        AdminActionResponse(success = false, error = e.message)
    }

internal fun ensureAdminHttpScheme(url: String): String =
    if (url.startsWith("http://") || url.startsWith("https://")) url else "http://$url"

internal fun buildAdminBasicAuth(login: String?, password: String?): String? =
    if (!login.isNullOrBlank() && !password.isNullOrBlank()) {
        val raw = "${login.trim()}:${password.trim()}".toByteArray()
        "Basic " + Base64.getEncoder().encodeToString(raw)
    } else {
        null
    }

internal fun HttpRequestBuilder.applyAdminTestTimeout() {
    timeout { requestTimeoutMillis = ADMIN_TEST_TIMEOUT_MS }
}
