package org.ensodai.avalonmediacard.feature.watchparty.application

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.model.WatchRoomChatMessageDto


/**
 * Ключ группировки сообщений чата комнаты по эпизоду / серии.
 */
data class EpisodeChatKey(
    val season: Int?,
    val episode: Int?
)

/**
 * Параметры нового сообщения чата комнаты совместного просмотра.
 */
data class NewChatMessage(
    val roomId: Uuid,
    val senderUserId: Uuid,
    val senderUsername: String,
    val senderAvatarUrl: String?,
    val text: String,
    val playbackPositionMs: Long,
    val episodeKey: EpisodeChatKey,
    val createdAt: Instant = Clock.System.now()
)

/**
 * In-Memory хранилище сообщений чата комнаты совместного просмотра.
 * Хранит сообщения в памяти на время жизненного цикла сессии с ротацией кольцевого буфера
 * для предотвращения утечек памяти при длительных сессиях.
 */
class WatchRoomChatStore(
    private val maxMessagesPerEpisode: Int = 5000
) {
    private val chatHistoryByEpisode = ConcurrentHashMap<EpisodeChatKey, MutableList<WatchRoomChatMessageDto>>()

    /**
     * Добавление нового сообщения в историю текущей серии.
     */
    fun addMessage(input: NewChatMessage): WatchRoomChatMessageDto {
        val list = chatHistoryByEpisode.computeIfAbsent(input.episodeKey) { ArrayList() }
        val message = WatchRoomChatMessageDto(
            id = Uuid.random(),
            roomId = WatchRoomId(input.roomId),
            senderUserId = UserId(input.senderUserId),
            senderUsername = input.senderUsername,
            senderAvatarUrl = input.senderAvatarUrl,
            text = input.text,
            playbackPositionMs = input.playbackPositionMs,
            season = input.episodeKey.season,
            episode = input.episodeKey.episode,
            createdAt = input.createdAt
        )
        synchronized(list) {
            if (list.size >= maxMessagesPerEpisode) {
                list.removeAt(0)
            }
            list.add(message)
        }
        return message
    }

    /**
     * Получение снимка истории сообщений для конкретной серии.
     */
    fun getHistory(season: Int?, episode: Int?): List<WatchRoomChatMessageDto> {
        val key = EpisodeChatKey(season, episode)
        val list = chatHistoryByEpisode[key] ?: return emptyList()
        return synchronized(list) {
            list.toList()
        }
    }

    /**
     * Полная очистка памяти при закрытии сессии.
     */
    fun clearAll() {
        chatHistoryByEpisode.clear()
    }
}
