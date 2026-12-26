package org.ensodai.avalonmediacard.feature.aiRecommendations.api

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.contract.model.AiInputSourceDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationFailure
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationProgressEvent
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.contract.model.StartAiRecommendationRequest
import org.ensodai.avalonmediacard.contract.model.TestAiConnectionRequest
import org.ensodai.avalonmediacard.contract.model.UpdateAdminAiSettingsRequest
import org.ensodai.avalonmediacard.contract.model.UpdatePersonalAiSettingsRequest
import org.ensodai.avalonmediacard.contract.rpc.AiRecommendationsRpcService
import org.ensodai.avalonmediacard.feature.aiRecommendations.application.AiRecommendationRunManager
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiInputSourceId
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiInputSourceParseResult
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiInputSourceWireId
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.AiInputSourceRepository
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.AiRecommendationSessionRepository
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.koin.core.annotation.Factory
import org.koin.core.annotation.InjectedParam

@Suppress("TooManyFunctions")
@Factory
class AiRecommendationsRpcServiceImpl(
    @InjectedParam private val session: RpcSessionContext,
    private val settingsDelegate: AiSettingsRpcDelegate,
    private val sessionRepository: AiRecommendationSessionRepository,
    private val inputSourceRepository: AiInputSourceRepository,
    private val runManager: AiRecommendationRunManager
) : AiRecommendationsRpcService {

    override suspend fun getAiSettings(): AiSettingsStateDto =
        settingsDelegate.getSettings(requireAuthorized(session).userId.value)

    override suspend fun updatePersonalAiSettings(request: UpdatePersonalAiSettingsRequest): AiSettingsStateDto =
        settingsDelegate.updatePersonalSettings(requireAuthorized(session).userId.value, request)

    override suspend fun updateAdminAiSettings(request: UpdateAdminAiSettingsRequest): AiSettingsStateDto =
        settingsDelegate.updateAdminSettings(requireAuthorized(session).userId.value, request)

    override suspend fun testAiConnection(request: TestAiConnectionRequest): AiConnectionTestResultDto =
        settingsDelegate.testConnection(requireAuthorized(session).userId.value, request)

    override suspend fun getRecommendationSessions(): List<AiRecommendationSessionDto> =
        sessionRepository.listSessions(requireAuthorized(session).userId.value)

    override suspend fun setSessionCollapsed(sessionId: String, collapsed: Boolean): Boolean {
        val auth = requireAuthorized(session)
        val parsedId = Uuid.parseOrNull(sessionId) ?: return false
        return sessionRepository.setCollapsed(auth.userId.value, parsedId, collapsed)
    }

    override suspend fun deleteSession(sessionId: String): Boolean {
        val auth = requireAuthorized(session)
        val parsedId = Uuid.parseOrNull(sessionId) ?: return false
        return sessionRepository.deleteSession(auth.userId.value, parsedId)
    }

    override suspend fun getInputSources(): List<AiInputSourceDto> =
        inputSourceRepository.getInputSources(requireAuthorized(session).userId.value)

    override suspend fun getInputSourceItems(sourceId: String): List<AiRecommendationInputItemDto> {
        val auth = requireAuthorized(session)
        val parsedSourceId = when (val parsed = AiInputSourceId.parse(AiInputSourceWireId(sourceId))) {
            is AiInputSourceParseResult.Parsed -> parsed.sourceId
            AiInputSourceParseResult.Unknown ->
                throw IllegalArgumentException("Unknown AI input source id: $sourceId")
        }
        return inputSourceRepository.getInputSourceItems(auth.userId.value, parsedSourceId)
    }

    override suspend fun searchMediaForInput(query: String): List<AiRecommendationInputItemDto> {
        val _ = requireAuthorized(session)
        return inputSourceRepository.searchMediaForInput(query)
    }

    override fun startRecommendationRun(
        request: StartAiRecommendationRequest
    ): Flow<AiRecommendationProgressEvent> {
        val auth = session.state.value as? AuthState.Authorized
        return if (auth == null) {
            flow {
                emit(
                    AiRecommendationProgressEvent.Failed(
                        sessionId = "",
                        failure = AiRecommendationFailure.RequestError.Unauthorized
                    )
                )
            }
        } else {
            runManager.startOrAttach(auth.userId.value, request)
        }
    }

    override fun attachToSession(sessionId: String): Flow<AiRecommendationProgressEvent> {
        val auth = session.state.value as? AuthState.Authorized ?: return flow {}
        return runManager.attach(auth.userId.value, sessionId)
    }
}
