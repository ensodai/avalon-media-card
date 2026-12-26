package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.jetbrains.exposed.v1.core.ReferenceOption

object AiRecommendationSessionTable : BaseUuidTable("ai_recommendation_sessions") {
    val userId = uuid("user_id").references(UserTable.id, onDelete = ReferenceOption.CASCADE)
    val title = varchar("title", COL_LEN_STANDARD)
    val targetMediaType = enumerationByName("target_media_type", COL_LEN_CODE, AiTargetMediaType::class)
    val userNote = text("user_note").nullable()
    val inputItemsJson = text("input_items_json")
    val redThreadSummary = text("red_thread_summary").nullable()
    val latentProfileJson = text("latent_profile_json").nullable()
    val resultsJson = text("results_json").nullable()
    val status = enumerationByName("status", COL_LEN_TAG, AiRecommendationSessionStatus::class)
    val errorMessage = text("error_message").nullable()
    val isCollapsed = bool("is_collapsed").default(false)

    init {
        index("ai_rec_sessions_user_created", false, userId, createdAt)
    }
}

