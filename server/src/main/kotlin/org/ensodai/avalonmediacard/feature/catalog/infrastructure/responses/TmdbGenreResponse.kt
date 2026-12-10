package org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses

import kotlinx.serialization.Serializable


@Serializable
data class TmdbGenreResponse(
    val id: Int = 0,
    val name: String = ""
)
