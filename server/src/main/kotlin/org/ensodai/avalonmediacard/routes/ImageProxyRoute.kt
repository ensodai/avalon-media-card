package org.ensodai.avalonmediacard.routes

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.utils.io.copyTo
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.service.TmdbProxyService

fun Route.imageProxyRoutes(tmdbProxyService: TmdbProxyService) {
    get("/api/media/image/{size}/{path...}") {
        val size = call.parameters["size"] ?: "w500"
        val pathList = call.parameters.getAll("path")
        if (pathList.isNullOrEmpty()) {
            call.respond(HttpStatusCode.BadRequest, "Missing image path")
            return@get
        }
        val imagePath = pathList.joinToString("/")
        val tmdbUrl = "https://image.tmdb.org/t/p/$size/$imagePath"

        suspendRunCatching {
            val httpClient = tmdbProxyService.getImageHttpClient()
            val response = httpClient.get(tmdbUrl)
            if (response.status.isSuccess()) {
                val contentType = response.contentType() ?: ContentType.Image.JPEG
                call.response.header(HttpHeaders.CacheControl, "public, max-age=604800, immutable")
                call.respondBytesWriter(contentType, response.status) {
                    response.bodyAsChannel().copyTo(this)
                }
            } else {
                call.respond(response.status)
            }
        }.onFailure { e ->
            call.respond(HttpStatusCode.BadGateway, "Failed to fetch image from TMDB: ${e.message.orEmpty()}")
        }
    }
}
