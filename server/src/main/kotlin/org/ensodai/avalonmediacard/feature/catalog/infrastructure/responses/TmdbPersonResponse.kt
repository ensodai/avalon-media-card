package org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


@Serializable
data class TmdbPersonResponse(
    val id: Int,
    val name: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    val biography: String? = null
)
