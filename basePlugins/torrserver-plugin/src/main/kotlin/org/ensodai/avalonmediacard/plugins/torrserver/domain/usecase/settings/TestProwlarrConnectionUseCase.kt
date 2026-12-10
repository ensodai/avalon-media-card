package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings

import io.ktor.client.HttpClient
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.providers.ProwlarrClient
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.ConnectionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.ValidationStateStore
import kotlin.uuid.Uuid

class TestProwlarrConnectionUseCase(
    private val context: PluginContext,
    private val httpClient: HttpClient,
    private val validationStore: ValidationStateStore
) {
    suspend fun execute(userId: Uuid?, url: String, apiKey: String): ActionResult {
        validationStore.setValidationStatus(
            userId,
            "prowlarr_url",
            ValidationStatus.Pending,
            context.i18n.t("status.checking")
        )
        return if (url.isBlank()) {
            validationStore.setValidationStatus(
                userId,
                "prowlarr_url",
                ValidationStatus.Error,
                context.i18n.t("status.enter_url")
            )
            ActionResult.NoOp
        } else {
            applyConnectionResult(userId, ProwlarrClient.testConnection(httpClient, url, apiKey))
        }
    }

    private suspend fun applyConnectionResult(userId: Uuid?, result: ConnectionResult): ActionResult = when (result) {
        is ConnectionResult.Success -> {
            validationStore.setValidationStatus(
                userId,
                "prowlarr_url",
                ValidationStatus.Success,
                context.i18n.t("status.connected")
            )
            ActionResult.ShowNotification(context.i18n.t("notification.prowlarr_success"), "success")
        }
        is ConnectionResult.AuthError -> {
            val msg = result.message ?: context.i18n.t("status.auth_error")
            validationStore.setValidationStatus(userId, "prowlarr_url", ValidationStatus.Error, msg)
            ActionResult.NoOp
        }
        is ConnectionResult.NetworkError -> {
            val msg = result.message ?: context.i18n.t("status.network_error")
            validationStore.setValidationStatus(userId, "prowlarr_url", ValidationStatus.Error, msg)
            ActionResult.NoOp
        }
        else -> ActionResult.NoOp
    }
}
