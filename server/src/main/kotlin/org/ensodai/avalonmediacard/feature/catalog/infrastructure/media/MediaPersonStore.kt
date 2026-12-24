package org.ensodai.avalonmediacard.feature.catalog.infrastructure.media

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.MediaImageType
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.database.MediaCreditTable
import org.ensodai.avalonmediacard.database.MediaCreditTranslationTable
import org.ensodai.avalonmediacard.database.MediaImageTable
import org.ensodai.avalonmediacard.database.MediaPersonTable
import org.ensodai.avalonmediacard.database.MediaPersonTranslationTable
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update


/**
 * Инкапсулирует операции чтения/записи персон, профильных фото и кредитов (режиссёр, актёры).
 * Методы вызываются внутри активной транзакции Exposed.
 */
internal class MediaPersonStore {

    fun replaceMediaCredits(
        mediaId: EntityID<Uuid>,
        metadata: MediaMetadata,
        normLang: String
    ) {
        replaceDirectorCredit(mediaId, metadata, normLang)
        replaceCastCredits(mediaId, metadata, normLang)
    }

    fun loadCreditsBundle(mediaIds: List<EntityID<Uuid>>): CreditsBundle {
        val allCredits = MediaCreditTable.selectAll()
            .where { MediaCreditTable.mediaId inList mediaIds }
            .toList()
        val personIds = allCredits.map { it[MediaCreditTable.personId] }.distinct()
        val creditIds = allCredits.map { it[MediaCreditTable.id] }

        val personTranslations = if (personIds.isEmpty()) emptyMap() else {
            MediaPersonTranslationTable.selectAll()
                .where { MediaPersonTranslationTable.personId inList personIds }
                .groupBy { it[MediaPersonTranslationTable.personId] }
        }
        val persons = if (personIds.isEmpty()) emptyMap() else {
            MediaPersonTable.selectAll()
                .where { MediaPersonTable.id inList personIds }
                .associateBy { it[MediaPersonTable.id] }
        }
        val creditTranslations = if (creditIds.isEmpty()) emptyMap() else {
            MediaCreditTranslationTable.selectAll()
                .where { MediaCreditTranslationTable.creditId inList creditIds }
                .groupBy { it[MediaCreditTranslationTable.creditId] }
        }
        val personImages = if (personIds.isEmpty()) emptyMap() else {
            MediaImageTable.selectAll()
                .where {
                    (MediaImageTable.personId inList personIds) and
                        (MediaImageTable.imageType eq MediaImageType.PROFILE)
                }
                .mapNotNull { row -> row[MediaImageTable.personId]?.let { it to row } }
                .toMap()
        }

        return CreditsBundle(
            creditsByMediaId = allCredits.groupBy { it[MediaCreditTable.mediaId] },
            persons = persons,
            personTranslations = personTranslations,
            creditTranslations = creditTranslations,
            personImages = personImages
        )
    }

    private fun replaceDirectorCredit(
        mediaId: EntityID<Uuid>,
        metadata: MediaMetadata,
        normLang: String
    ) {
        MediaCreditTable.deleteWhere {
            (MediaCreditTable.mediaId eq mediaId) and (MediaCreditTable.role eq MediaCatalogRowMapper.ROLE_DIRECTOR)
        }
        val directorId = metadata.directorId ?: return
        val directorName = metadata.director ?: return
        val personId = upsertPerson(
            tmdbId = directorId,
            name = directorName,
            avatarUrl = metadata.directorImageUrl,
            normLang = normLang,
            mediaId = mediaId,
            originalName = null
        )
        MediaCreditTable.insert {
            it[this.mediaId] = mediaId
            it[this.personId] = personId
            it[this.role] = MediaCatalogRowMapper.ROLE_DIRECTOR
        }
    }

    private fun replaceCastCredits(
        mediaId: EntityID<Uuid>,
        metadata: MediaMetadata,
        normLang: String
    ) {
        MediaCreditTable.deleteWhere {
            (MediaCreditTable.mediaId eq mediaId) and (MediaCreditTable.role eq MediaCatalogRowMapper.ROLE_ACTOR)
        }
        val insertedPersonIds = mutableSetOf<EntityID<Uuid>>()
        metadata.cast.forEach { actor ->
            val actorExternalId = actor.id.orEmpty()
            if (actorExternalId.isNotEmpty()) {
                val personId = upsertPerson(
                    tmdbId = actorExternalId,
                    name = actor.name,
                    avatarUrl = actor.profileUrl,
                    normLang = normLang,
                    mediaId = mediaId,
                    originalName = actor.originalName
                )
                if (insertedPersonIds.add(personId)) {
                    val creditId = MediaCreditTable.insert {
                        it[this.mediaId] = mediaId
                        it[this.personId] = personId
                        it[this.role] = MediaCatalogRowMapper.ROLE_ACTOR
                    } get MediaCreditTable.id

                    MediaCreditTranslationTable.insert {
                        it[this.creditId] = creditId
                        it[this.language] = normLang
                        it[characterName] = actor.character?.take(MAX_VARCHAR_LENGTH)
                    }
                }
            }
        }
    }

    private fun upsertPerson(
        tmdbId: String,
        name: String,
        avatarUrl: String?,
        normLang: String,
        mediaId: EntityID<Uuid>,
        originalName: String?
    ): EntityID<Uuid> {
        val safeName = name.take(MAX_VARCHAR_LENGTH)
        val existing = MediaPersonTable.selectAll()
            .where { MediaPersonTable.personId eq tmdbId }
            .firstOrNull()
        val personEntityId = existing?.get(MediaPersonTable.id)
            ?: (MediaPersonTable.insert { it[personId] = tmdbId } get MediaPersonTable.id)

        upsertPersonTranslations(personEntityId, normLang, safeName, originalName)
        avatarUrl?.take(MAX_VARCHAR_LENGTH)?.let { safeAvatar ->
            upsertPersonProfileImage(personEntityId, mediaId, safeAvatar)
        }
        return personEntityId
    }

    private fun upsertPersonTranslations(
        personId: EntityID<Uuid>,
        normLang: String,
        safeName: String,
        originalName: String?
    ) {
        val localized = MediaPersonTranslationTable.selectAll()
            .where {
                (MediaPersonTranslationTable.personId eq personId) and
                    (MediaPersonTranslationTable.language eq normLang)
            }
            .firstOrNull()
        if (localized != null) {
            MediaPersonTranslationTable.update({
                MediaPersonTranslationTable.id eq localized[MediaPersonTranslationTable.id]
            }) {
                it[this.name] = safeName
            }
        } else {
            MediaPersonTranslationTable.insert {
                it[this.personId] = personId
                it[this.language] = normLang
                it[this.name] = safeName
            }
        }

        val safeOriginal = originalName?.take(MAX_VARCHAR_LENGTH)?.takeIf { it.isNotBlank() } ?: return
        if (safeOriginal == safeName) return
        val englishExists = MediaPersonTranslationTable.selectAll()
            .where {
                (MediaPersonTranslationTable.personId eq personId) and
                    (MediaPersonTranslationTable.language eq ENGLISH_LANG)
            }
            .any()
        if (!englishExists) {
            MediaPersonTranslationTable.insert {
                it[this.personId] = personId
                it[this.language] = ENGLISH_LANG
                it[this.name] = safeOriginal
            }
        }
    }

    private fun upsertPersonProfileImage(
        personId: EntityID<Uuid>,
        mediaId: EntityID<Uuid>,
        safeAvatar: String
    ) {
        val existingImage = MediaImageTable.selectAll()
            .where {
                (MediaImageTable.personId eq personId) and
                    (MediaImageTable.imageType eq MediaImageType.PROFILE)
            }
            .firstOrNull()
        if (existingImage == null) {
            MediaImageTable.insert {
                it[this.mediaId] = mediaId
                it[this.personId] = personId
                it[this.imageType] = MediaImageType.PROFILE
                it[this.url] = safeAvatar
            }
        } else {
            MediaImageTable.update({ MediaImageTable.id eq existingImage[MediaImageTable.id] }) {
                it[this.url] = safeAvatar
            }
        }
    }

    private companion object {
        const val MAX_VARCHAR_LENGTH = 255
        const val ENGLISH_LANG = "en"
    }
}
