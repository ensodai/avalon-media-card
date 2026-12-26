package org.ensodai.avalonmediacard.plugins.torrserver.data.repository

import org.ensodai.avalonmediacard.plugins.torrserver.data.network.TorrServerApiClient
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
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrStreamUrlRequest

class TorrServerRepositoryImpl(
    private val apiClient: TorrServerApiClient
) : TorrServerRepository {

    override suspend fun testConnection(
        host: TorrHost,
        login: TorrOptionalText,
        pass: TorrOptionalText
    ): TorrStatusText = TorrStatusText(
        apiClient.testConnection(
            host.value,
            (login as? TorrOptionalText.Present)?.text?.value,
            (pass as? TorrOptionalText.Present)?.text?.value
        )
    )

    override suspend fun testGstConnection(
        host: TorrHost,
        login: TorrOptionalText,
        pass: TorrOptionalText
    ): TorrStatusText = TorrStatusText(
        apiClient.testGstConnection(
            host.value,
            (login as? TorrOptionalText.Present)?.text?.value,
            (pass as? TorrOptionalText.Present)?.text?.value
        )
    )

    override suspend fun addTorrent(
        urlOrMagnet: TorrText,
        fileBytes: TorrOptionalFileBytes,
        user: TorrOptionalUserId
    ): TorrOptionalHash {
        val hash = apiClient.addTorrent(
            urlOrMagnet = urlOrMagnet.value,
            fileBytes = (fileBytes as? TorrOptionalFileBytes.Present)?.bytes,
            userId = (user as? TorrOptionalUserId.Identified)?.userId
        )
        return if (!hash.isNullOrBlank()) TorrOptionalHash.Present(TorrHash(hash)) else TorrOptionalHash.Absent
    }

    override suspend fun getFiles(hash: TorrHash, user: TorrOptionalUserId): TorrOptionalFiles {
        val files = apiClient.getFiles(hash.value, (user as? TorrOptionalUserId.Identified)?.userId)
        return if (files != null) TorrOptionalFiles.Loaded(files) else TorrOptionalFiles.Missing
    }

    override suspend fun dropTorrent(hash: TorrHash, user: TorrOptionalUserId) {
        apiClient.dropTorrent(hash.value, (user as? TorrOptionalUserId.Identified)?.userId)
    }

    override suspend fun buildStreamUrl(request: TorrStreamUrlRequest): TorrUrl = TorrUrl(
        apiClient.buildStreamUrl(
            hash = request.hash.value,
            fileIndex = (request.fileIndex as? TorrOptionalInt.Present)?.value,
            filePath = request.filePath.value,
            userId = (request.user as? TorrOptionalUserId.Identified)?.userId,
            useGst = request.useGst,
            audioTrackIndex = (request.audioTrackIndex as? TorrOptionalInt.Present)?.value
        )
    )

    override suspend fun buildSubtitleUrl(
        hash: TorrHash,
        fileIndex: TorrOptionalInt,
        trackIndex: Int,
        user: TorrOptionalUserId
    ): TorrUrl = TorrUrl(
        apiClient.buildSubtitleUrl(
            hash = hash.value,
            fileIndex = (fileIndex as? TorrOptionalInt.Present)?.value,
            trackIndex = trackIndex,
            userId = (user as? TorrOptionalUserId.Identified)?.userId
        )
    )

    override suspend fun getGstProbe(
        hash: TorrHash,
        fileIndex: TorrOptionalInt,
        user: TorrOptionalUserId
    ): TorrOptionalProbeInfo {
        val probe = apiClient.getGstProbe(
            hash = hash.value,
            fileIndex = (fileIndex as? TorrOptionalInt.Present)?.value,
            userId = (user as? TorrOptionalUserId.Identified)?.userId
        )
        return if (probe != null) TorrOptionalProbeInfo.Found(probe) else TorrOptionalProbeInfo.Missing
    }
}
