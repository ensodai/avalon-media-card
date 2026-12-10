package org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


@Serializable
data class TmdbResultResponse<T>(
    val results: List<T> = emptyList()
)

@Serializable
data class TmdbPageResultResponse<T>(
    val page: Int,
    val results: List<T> = emptyList(),
    @SerialName("total_pages")
    val totalPages: Int = 0,
    @SerialName("total_results")
    val totalResults: Int = 0
)
