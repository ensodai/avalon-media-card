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

    override suspend fun setSessionCollapsed(sessionId: String, collapsed: Boolean): Boolean =
        rpcService.setSessionCollapsed(sessionId, collapsed)

    override suspend fun deleteSession(sessionId: String): Boolean =
        rpcService.deleteSession(sessionId)

    override suspend fun getInputSources(): List<AiInputSourceDto> =
        rpcService.getInputSources()

    override suspend fun getInputSourceItems(sourceId: String): List<AiRecommendationInputItemDto> =
        rpcService.getInputSourceItems(sourceId)

    override suspend fun searchMediaForInput(query: String): List<AiRecommendationInputItemDto> =
        rpcService.searchMediaForInput(query)

    override fun startRecommendationRun(
        request: StartAiRecommendationRequest
    ): Flow<AiRecommendationProgressEvent> =
        rpcService.startRecommendationRun(request)

    override fun attachToSession(sessionId: String): Flow<AiRecommendationProgressEvent> =
        rpcService.attachToSession(sessionId)
}
