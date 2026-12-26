package org.ensodai.avalonmediacard.domain.model

import kotlin.jvm.JvmInline

@JvmInline value class AiSessionId(val value: String)
@JvmInline value class AiSourceId(val value: String)
@JvmInline value class SearchQuery(val value: String)
@JvmInline value class MediaSourceType(val value: String)
@JvmInline value class MediaSourceId(val value: String)
@JvmInline value class ProviderId(val value: String)
@JvmInline value class ActivityDate(val value: String)
@JvmInline value class LanguageCode(val value: String)
@JvmInline value class WatchRoomPin(val value: String)
@JvmInline value class RoomMediaId(val value: String)
@JvmInline value class ReactionEmoji(val value: String)
@JvmInline value class Username(val value: String)
@JvmInline value class PasswordRaw(val value: String)
@JvmInline value class ServiceUrl(val value: String)
@JvmInline value class ApiKey(val value: String)
@JvmInline value class ServiceToken(val value: String)
@JvmInline value class ServerHost(val value: String)
@JvmInline value class ServiceLogin(val value: String)

sealed interface OptionalMediaSourceType {
    data object Absent : OptionalMediaSourceType
    data class Present(val value: MediaSourceType) : OptionalMediaSourceType
}

sealed interface OptionalMediaSourceId {
    data object Absent : OptionalMediaSourceId
    data class Present(val value: MediaSourceId) : OptionalMediaSourceId
}

sealed interface OptionalServiceLogin {
    data object Absent : OptionalServiceLogin
    data class Present(val value: ServiceLogin) : OptionalServiceLogin
}

sealed interface OptionalPasswordRaw {
    data object Absent : OptionalPasswordRaw
    data class Present(val value: PasswordRaw) : OptionalPasswordRaw
}

sealed interface OptionalSeasonNumber {
    data object Absent : OptionalSeasonNumber
    data class Present(val value: Int) : OptionalSeasonNumber
}

sealed interface OptionalEpisodeNumber {
    data object Absent : OptionalEpisodeNumber
    data class Present(val value: Int) : OptionalEpisodeNumber
}
