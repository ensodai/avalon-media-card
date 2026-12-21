package org.ensodai.avalonmediacard.data.rpc

import kotlinx.coroutines.flow.Flow
import kotlinx.rpc.withService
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

@Suppress("TooManyFunctions")
class ReconnectingAiRecommendationsRpcService(
    private val connectionManager: RpcConnectionManager,
    private val executor: RpcCallExecutor
) : AiRecommendationsRpcService {

    private suspend fun getService(): AiRecommendationsRpcService =
        connectionManager.getActiveClient().withService()

    override suspend fun getAiSettings(): AiSettingsStateDto =
        executor.execute("getAiSettings", getService = { getService() }) { getAiSettings() }

    override suspend fun updatePersonalAiSettings(request: UpdatePersonalAiSettingsRequest): AiSettingsStateDto =
        executor.execute("updatePersonalAiSettings", getService = { getService() }) {
            updatePersonalAiSettings(request)
        }

    override suspend fun updateAdminAiSettings(request: UpdateAdminAiSettingsRequest): AiSettingsStateDto =
        executor.execute("updateAdminAiSettings", getService = { getService() }) {
            updateAdminAiSettings(request)
        }

    override suspend fun testAiConnection(request: TestAiConnectionRequest): AiConnectionTestResultDto =
        executor.execute("testAiConnection", getService = { getService() }) { testAiConnection(request) }

    override suspend fun getRecommendationSessions(): List<AiRecommendationSessionDto> =
        executor.execute("getRecommendationSessions", getService = { getService() }) {
            getRecommendationSessions()
        }

    override suspend fun setSessionCollapsed(sessionId: String, collapsed: Boolean): Boolean =
        executor.execute("setSessionCollapsed", getService = { getService() }) {
            setSessionCollapsed(sessionId, collapsed)
        }

    override suspend fun deleteSession(sessionId: String): Boolean =
        executor.execute("deleteSession", getService = { getService() }) {
            deleteSession(sessionId)
        }

    override suspend fun getInputSources(): List<AiInputSourceDto> =
        executor.execute("getInputSources", getService = { getService() }) { getInputSources() }

    override suspend fun getInputSourceItems(sourceId: String): List<AiRecommendationInputItemDto> =
        executor.execute("getInputSourceItems", getService = { getService() }) {
            getInputSourceItems(sourceId)
        }

    override suspend fun searchMediaForInput(query: String): List<AiRecommendationInputItemDto> =
        executor.execute("searchMediaForInput", getService = { getService() }) {
            searchMediaForInput(query)
        }

    override fun startRecommendationRun(
        request: StartAiRecommendationRequest
    ): Flow<AiRecommendationProgressEvent> =
        executor.executeFlow("startRecommendationRun", getService = { getService() }) {
            startRecommendationRun(request)
        }

    override fun attachToSession(sessionId: String): Flow<AiRecommendationProgressEvent> =
        executor.executeFlow("attachToSession($sessionId)", getService = { getService() }) {
            attachToSession(sessionId)
        }
}
