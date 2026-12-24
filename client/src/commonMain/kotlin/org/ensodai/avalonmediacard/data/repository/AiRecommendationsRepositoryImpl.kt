package org.ensodai.avalonmediacard.data.repository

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
import org.ensodai.avalonmediacard.contract.rpc.AiRecommendationsRpcService
import org.ensodai.avalonmediacard.domain.model.AiSessionId
import org.ensodai.avalonmediacard.domain.model.AiSourceId
import org.ensodai.avalonmediacard.domain.model.SearchQuery
import org.ensodai.avalonmediacard.domain.repository.AiRecommendationsRepository
import org.koin.core.annotation.Single

@Suppress("TooManyFunctions")
@Single
class AiRecommendationsRepositoryImpl(
    private val rpcService: AiRecommendationsRpcService
) : AiRecommendationsRepository {

    override suspend fun getAiSettings(): AiSettingsStateDto =
        rpcService.getAiSettings()

    override suspend fun updatePersonalAiSettings(request: UpdatePersonalAiSettingsRequest): AiSettingsStateDto =
        rpcService.updatePersonalAiSettings(request)

    override suspend fun updateAdminAiSettings(request: UpdateAdminAiSettingsRequest): AiSettingsStateDto =
        rpcService.updateAdminAiSettings(request)

    override suspend fun testAiConnection(request: TestAiConnectionRequest): AiConnectionTestResultDto =
        rpcService.testAiConnection(request)

    override suspend fun getRecommendationSessions(): List<AiRecommendationSessionDto> =
        rpcService.getRecommendationSessions()

    override suspend fun setSessionCollapsed(sessionId: AiSessionId, collapsed: Boolean): Boolean =
        rpcService.setSessionCollapsed(sessionId.value, collapsed)

    override suspend fun deleteSession(sessionId: AiSessionId): Boolean =
        rpcService.deleteSession(sessionId.value)

    override suspend fun getInputSources(): List<AiInputSourceDto> =
        rpcService.getInputSources()

    override suspend fun getInputSourceItems(sourceId: AiSourceId): List<AiRecommendationInputItemDto> =
        rpcService.getInputSourceItems(sourceId.value)

    override suspend fun searchMediaForInput(query: SearchQuery): List<AiRecommendationInputItemDto> =
        rpcService.searchMediaForInput(query.value)

    override fun startRecommendationRun(
        request: StartAiRecommendationRequest
    ): Flow<AiRecommendationProgressEvent> =
        rpcService.startRecommendationRun(request)

    override fun attachToSession(sessionId: AiSessionId): Flow<AiRecommendationProgressEvent> =
        rpcService.attachToSession(sessionId.value)
}
