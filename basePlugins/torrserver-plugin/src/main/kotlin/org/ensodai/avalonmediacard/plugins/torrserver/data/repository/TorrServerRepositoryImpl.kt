package org.ensodai.avalonmediacard.plugins.torrserver.data.repository

import org.ensodai.avalonmediacard.plugins.torrserver.data.network.TorrServerApiClient
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerFile
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerGstProbeInfo
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import kotlin.uuid.Uuid

class TorrServerRepositoryImpl(
    private val apiClient: TorrServerApiClient
) : TorrServerRepository {

    override suspend fun testConnection(host: String, login: String?, pass: String?): String =
        apiClient.testConnection(host, login, pass)

    override suspend fun testGstConnection(host: String, login: String?, pass: String?): String =
        apiClient.testGstConnection(host, login, pass)

    override suspend fun addTorrent(urlOrMagnet: String, fileBytes: ByteArray?, userId: Uuid?): String? =
        apiClient.addTorrent(urlOrMagnet, fileBytes, userId)

    override suspend fun getFiles(hash: String, userId: Uuid?): List<TorrServerFile>? =
        apiClient.getFiles(hash, userId)

    override suspend fun dropTorrent(hash: String, userId: Uuid?) {
        apiClient.dropTorrent(hash, userId)
    }

    override suspend fun buildStreamUrl(
        hash: String,
        fileIndex: Int?,
        filePath: String,
        userId: Uuid?,
        useGst: Boolean,
        audioTrackIndex: Int?
    ): String = apiClient.buildStreamUrl(hash, fileIndex, filePath, userId, useGst, audioTrackIndex)

    override suspend fun buildSubtitleUrl(hash: String, fileIndex: Int?, trackIndex: Int, userId: Uuid?): String =
        apiClient.buildSubtitleUrl(hash, fileIndex, trackIndex, userId)

    override suspend fun getGstProbe(hash: String, fileIndex: Int?, userId: Uuid?): TorrServerGstProbeInfo? =
        apiClient.getGstProbe(hash, fileIndex, userId)
}
