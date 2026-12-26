package org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TorrServerAction(
    val action: String,
    val link: String? = null,
    val hash: String? = null,
    @SerialName("save_to_db")
    val saveToDb: Boolean = true
)

@Serializable
data class TorrServerFile(
    val id: Int,
    val path: String,
    val length: Long
)

@Serializable
data class TorrServerFilesResponse(
    @SerialName("file_stats")
    val fileStats: List<TorrServerFile>? = null
)

@Serializable
data class TorrServerGetAction(
    val action: String,
    val hash: String
)

@Serializable
data class TorrServerResponse(
    val hash: String? = null,
    val title: String? = null
)
