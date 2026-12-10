package org.ensodai.avalonmediacard.database

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.Iso3166CountryCode
import org.ensodai.avalonmediacard.contract.common.Iso639LanguageCode
import org.ensodai.avalonmediacard.contract.common.MediaId
import org.ensodai.avalonmediacard.contract.common.PluginId
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.jetbrains.exposed.v1.core.ColumnTransformer


/**
 * Трансформер Exposed для колонки ISO 3166-1 alpha-2 кода страны.
 */
object Iso3166CountryCodeTransformer : ColumnTransformer<String, Iso3166CountryCode> {
    override fun unwrap(value: Iso3166CountryCode): String = value.value
    override fun wrap(value: String): Iso3166CountryCode = Iso3166CountryCode.of(value)
}

/**
 * Трансформер Exposed для колонки ISO 639-1 кода языка.
 */
object Iso639LanguageCodeTransformer : ColumnTransformer<String, Iso639LanguageCode> {
    override fun unwrap(value: Iso639LanguageCode): String = value.value
    override fun wrap(value: String): Iso639LanguageCode = Iso639LanguageCode.of(value)
}

/**
 * Трансформер Exposed для колонки идентификатора плагина.
 */
object PluginIdTransformer : ColumnTransformer<String, PluginId> {
    override fun unwrap(value: PluginId): String = value.value
    override fun wrap(value: String): PluginId = PluginId.of(value)
}

/**
 * Трансформер Exposed для колонки UUID-идентификатора медиа.
 */
object MediaIdTransformer : ColumnTransformer<Uuid, MediaId> {
    override fun unwrap(value: MediaId): Uuid = value.value
    override fun wrap(value: Uuid): MediaId = MediaId(value)
}

/**
 * Трансформер Exposed для колонки UUID-идентификатора пользователя.
 */
object UserIdTransformer : ColumnTransformer<Uuid, UserId> {
    override fun unwrap(value: UserId): Uuid = value.value
    override fun wrap(value: Uuid): UserId = UserId(value)
}

/**
 * Трансформер Exposed для колонки UUID-идентификатора комнаты Watch Party.
 */
object WatchRoomIdTransformer : ColumnTransformer<Uuid, WatchRoomId> {
    override fun unwrap(value: WatchRoomId): Uuid = value.value
    override fun wrap(value: Uuid): WatchRoomId = WatchRoomId(value)
}

/**
 * Универсальный трансформер Exposed для строковых enum-кодов в БД.
 */
class DbCodeEnumTransformer<E : Enum<E>>(
    private val encode: (E) -> String,
    private val decode: (String) -> E
) : ColumnTransformer<String, E> {
    override fun unwrap(value: E): String = encode(value)
    override fun wrap(value: String): E = decode(value)
}
