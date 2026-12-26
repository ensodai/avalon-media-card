package org.ensodai.avalonmediacard.plugins.torrserver.domain.repository

import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFilePath
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHost
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalFileBytes
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalFiles
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalProbeInfo
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrStatusText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl

data class TorrStreamUrlRequest(
    val hash: TorrHash,
    val fileIndex: TorrOptionalInt,
    val filePath: TorrFilePath,
    val user: TorrOptionalUserId,
    val useGst: Boolean,
    val audioTrackIndex: TorrOptionalInt
)

interface TorrServerRepository {
    suspend fun testConnection(host: TorrHost, login: TorrOptionalText, pass: TorrOptionalText): TorrStatusText
    suspend fun testGstConnection(host: TorrHost, login: TorrOptionalText, pass: TorrOptionalText): TorrStatusText
    suspend fun addTorrent(
        urlOrMagnet: TorrText,
        fileBytes: TorrOptionalFileBytes,
        user: TorrOptionalUserId
    ): TorrOptionalHash
    suspend fun getFiles(hash: TorrHash, user: TorrOptionalUserId): TorrOptionalFiles
    suspend fun dropTorrent(hash: TorrHash, user: TorrOptionalUserId)
    suspend fun buildStreamUrl(request: TorrStreamUrlRequest): TorrUrl
    suspend fun buildSubtitleUrl(
        hash: TorrHash,
        fileIndex: TorrOptionalInt,
        trackIndex: Int,
        user: TorrOptionalUserId
    ): TorrUrl
    suspend fun getGstProbe(hash: TorrHash, fileIndex: TorrOptionalInt, user: TorrOptionalUserId): TorrOptionalProbeInfo
}
