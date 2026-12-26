package org.ensodai.avalonmediacard.plugins.torrserver.domain.model

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.StreamCursor
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.TorrServerFile
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.TorrServerGstProbeInfo
import kotlin.uuid.Uuid

@JvmInline
value class TorrText(val value: String)

@JvmInline
value class TorrHash(val value: String)

@JvmInline
value class TorrUrl(val value: String)

@JvmInline
value class TorrFilePath(val value: String)

@JvmInline
value class TorrSettingKey(val value: String)

@JvmInline
value class TorrSettingValue(val value: String)

@JvmInline
value class TorrFieldKey(val value: String)

@JvmInline
value class TorrLanguageCode(val value: String)

@JvmInline
value class TorrHost(val value: String)

@JvmInline
value class TorrApiKey(val value: String)

@JvmInline
value class TorrQuery(val value: String)

@JvmInline
value class TorrMediaId(val value: String)

@JvmInline
value class TorrStatusText(val value: String)

sealed interface TorrOptionalText {
    data class Present(val text: TorrText) : TorrOptionalText
    data object Absent : TorrOptionalText
}

sealed interface TorrOptionalHash {
    data class Present(val hash: TorrHash) : TorrOptionalHash
    data object Absent : TorrOptionalHash
}

sealed interface TorrOptionalInt {
    data class Present(val value: Int) : TorrOptionalInt
    data object Absent : TorrOptionalInt
}

sealed interface TorrOptionalUserId {
    data class Identified(val userId: Uuid) : TorrOptionalUserId
    data object Anonymous : TorrOptionalUserId
}

sealed interface TorrOptionalEntityType {
    data class Present(val type: EntityType) : TorrOptionalEntityType
    data object Absent : TorrOptionalEntityType
}

sealed interface TorrOptionalMediaId {
    data class Present(val mediaId: TorrMediaId) : TorrOptionalMediaId
    data object Absent : TorrOptionalMediaId
}

sealed interface TorrOptionalFileBytes {
    class Present(val bytes: ByteArray) : TorrOptionalFileBytes
    data object Absent : TorrOptionalFileBytes
}

sealed interface TorrOptionalFiles {
    data class Loaded(val files: List<TorrServerFile>) : TorrOptionalFiles
    data object Missing : TorrOptionalFiles
}

sealed interface TorrOptionalProbeInfo {
    data class Found(val info: TorrServerGstProbeInfo) : TorrOptionalProbeInfo
    data object Missing : TorrOptionalProbeInfo
}

sealed interface TorrOptionalEpisodeItem {
    data class Found(val item: EpisodeItem) : TorrOptionalEpisodeItem
    data object Missing : TorrOptionalEpisodeItem
}

sealed interface TorrOptionalActionResult {
    data class Present(val result: ActionResult) : TorrOptionalActionResult
    data object Absent : TorrOptionalActionResult
}

sealed interface TorrOptionalStreamCursor {
    data class Present(val cursor: StreamCursor) : TorrOptionalStreamCursor
    data object Absent : TorrOptionalStreamCursor
}

sealed interface TorrOptionalTargetStream {
    data class Found(val stream: MediaStream, val cursor: TorrOptionalStreamCursor) : TorrOptionalTargetStream
    data object Missing : TorrOptionalTargetStream
}
