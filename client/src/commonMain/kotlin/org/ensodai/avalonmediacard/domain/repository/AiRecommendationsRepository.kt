package org.ensodai.avalonmediacard.domain.repository

import kotlinx.coroutines.flow.Flow
import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.contract.model.AiInputSourceDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationProgressEvent
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.contract.model.StartAiRecommendationRequest
import org.ensodai.avalonmediacard.contract.model.TestAiConnectionRequest
import org.ensodai.avalonmediacard.contract.model.UpdateAdminAiSettingsRequest
import org.ensodai.avalonmediacard.contract.model.UpdatePersonalAiSettingsRequest

@Suppress("TooManyFunctions")
interface AiRecommendationsRepository {
    suspend fun getAiSettings(): AiSettingsStateDto
    suspend fun updatePersonalAiSettings(request: UpdatePersonalAiSettingsRequest): AiSettingsStateDto
    suspend fun updateAdminAiSettings(request: UpdateAdminAiSettingsRequest): AiSettingsStateDto
    suspend fun testAiConnection(request: TestAiConnectionRequest): AiConnectionTestResultDto

    suspend fun getRecommendationSessions(): List<AiRecommendationSessionDto>
    suspend fun setSessionCollapsed(sessionId: String, collapsed: Boolean): Boolean
    suspend fun deleteSession(sessionId: String): Boolean

    suspend fun getInputSources(): List<AiInputSourceDto>
    suspend fun getInputSourceItems(sourceId: String): List<AiRecommendationInputItemDto>
    suspend fun searchMediaForInput(query: String): List<AiRecommendationInputItemDto>

    fun startRecommendationRun(request: StartAiRecommendationRequest): Flow<AiRecommendationProgressEvent>
    fun attachToSession(sessionId: String): Flow<AiRecommendationProgressEvent>
}
