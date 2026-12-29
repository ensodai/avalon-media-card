package org.ensodai.avalonmediacard.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.uri
import io.ktor.server.response.respondText
import kotlinx.coroutines.CancellationException


/**
 * Базовый тип доменных HTTP-исключений для централизованного маппинга через [StatusPages].
 */
sealed class DomainHttpException(
    val statusCode: HttpStatusCode,
    override val message: String
) : RuntimeException(message) {
    class BadRequest(message: String) : DomainHttpException(HttpStatusCode.BadRequest, message)
    class Unauthorized(message: String) : DomainHttpException(HttpStatusCode.Unauthorized, message)
    class Forbidden(message: String) : DomainHttpException(HttpStatusCode.Forbidden, message)
    class NotFound(message: String) : DomainHttpException(HttpStatusCode.NotFound, message)
    class BadGateway(message: String) : DomainHttpException(HttpStatusCode.BadGateway, message)
}

/**
 * Настраивает глобальный перехват и маппинг доменных и необработанных HTTP-исключений.
 */
fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<DomainHttpException> { call, cause ->
            call.respondText(text = cause.message, status = cause.statusCode)
        }
        exception<IllegalArgumentException> { call, cause ->
            call.respondText(text = cause.message ?: "Bad request", status = HttpStatusCode.BadRequest)
        }
        exception<SecurityException> { call, cause ->
            call.respondText(text = cause.message ?: "Forbidden", status = HttpStatusCode.Forbidden)
        }
        exception<CancellationException> { _, cause ->
            throw cause
        }
        exception<Throwable> { call, cause ->
            call.application.log.error("Unhandled HTTP error on {}", call.request.uri, cause)
            call.respondText(text = "Internal server error", status = HttpStatusCode.InternalServerError)
        }
    }
}
