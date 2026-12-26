package org.ensodai.avalonmediacard.database

import org.jetbrains.exposed.v1.core.Table


/**
 * Таблица-связка "Медиа <-> Страна производства (ISO 3166-1 alpha-2)".
 * Используется для аналитики географии просмотров на экране статистики.
 */
object MediaCountryTable : Table("media_countries") {
    val mediaId = reference("media_id", MediaTable)
    val countryCode = varchar("country_code", COL_LEN_COUNTRY)

    override val primaryKey = PrimaryKey(mediaId, countryCode, name = "pk_media_countries")
}
