package org.ensodai.avalonmediacard.feature.catalog.infrastructure

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbNetworkException
import org.slf4j.Logger

private const val HTTP_SUCCESS_MIN = 200
private const val HTTP_SUCCESS_MAX = 299

suspend inline fun <reified T> HttpClient.safeGet(
    url: String,
    logger: Logger,
    crossinline block: HttpRequestBuilder.() -> Unit = {}
): T = try {
    val response = get(url) { block() }
    verifySafeGetResponse(url, response, logger)
    response.body<T>()
} catch (e: CancellationException) {
    throw e
} catch (e: TmdbNetworkException) {
    throw e
} catch (e: Exception) {
    throw wrapNetworkFailure(url, logger, e)
}

fun wrapNetworkFailure(url: String, logger: Logger, cause: Exception): TmdbNetworkException {
    val errorMsg = "Network request failed for URL: $url"
    logger.error(errorMsg, cause)
    return TmdbNetworkException(errorMsg, cause)
}

suspend fun verifySafeGetResponse(url: String, response: HttpResponse, logger: Logger) {
    val statusCode = response.status.value
    if (statusCode in HTTP_SUCCESS_MIN..HTTP_SUCCESS_MAX) return
    val errorBody = try {
        response.bodyAsText()
    } catch (e: Exception) {
        logger.debug("Failed to read error body for URL {}: {}", url, e.message)
        ""
    }
    val errorMsg = "HTTP error $statusCode for URL: $url. Response: $errorBody"
    logger.error(errorMsg)
    throw TmdbNetworkException(errorMsg)
}
