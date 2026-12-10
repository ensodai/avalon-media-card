package org.ensodai.avalonmediacard.plugins.torrserver.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JackettResponse(
    @SerialName("Results")
    val results: List<JackettResult> = emptyList()
)

fun ProwlarrResult.toJackettResult(): JackettResult = JackettResult(
    title = title,
    link = downloadUrl,
    magnetUri = if (infoUrl?.startsWith("magnet:") == true) infoUrl else null,
    size = size,
    seeders = seeders,
    peers = seeders + leechers,
    tracker = indexer
)
