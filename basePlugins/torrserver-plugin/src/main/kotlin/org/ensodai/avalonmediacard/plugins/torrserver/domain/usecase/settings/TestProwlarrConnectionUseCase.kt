package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings

import io.ktor.client.HttpClient
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.providers.ProwlarrClient
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.ConnectionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrApiKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFieldKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.ValidationStateStore

private val PROWLARR_URL_FIELD = TorrFieldKey("prowlarr_url")

class TestProwlarrConnectionUseCase(
    private val context: PluginContext,
    private val httpClient: HttpClient,
    private val validationStore: ValidationStateStore
) {
    suspend fun execute(user: TorrOptionalUserId, url: TorrUrl, apiKey: TorrApiKey): ActionResult {
        validationStore.setValidationStatus(
            user,
            PROWLARR_URL_FIELD,
            ValidationStatus.Pending,
            TorrOptionalText.Present(TorrText(context.i18n.t("status.checking")))
        )
        return if (url.value.isBlank()) {
            validationStore.setValidationStatus(
                user,
                PROWLARR_URL_FIELD,
                ValidationStatus.Error,
                TorrOptionalText.Present(TorrText(context.i18n.t("status.enter_url")))
            )
            ActionResult.NoOp
        } else {
            applyConnectionResult(user, ProwlarrClient.testConnection(httpClient, url.value, apiKey.value))
        }
    }

    private suspend fun applyConnectionResult(user: TorrOptionalUserId, result: ConnectionResult): ActionResult =
        when (result) {
            ConnectionResult.Success -> {
                validationStore.setValidationStatus(
                    user,
                    PROWLARR_URL_FIELD,
                    ValidationStatus.Success,
                    TorrOptionalText.Present(TorrText(context.i18n.t("status.connected")))
                )
                ActionResult.ShowNotification(context.i18n.t("notification.prowlarr_success"), "success")
            }
            is ConnectionResult.AuthError -> setErrorStatus(user, result.message, TorrText("status.auth_error"))
            is ConnectionResult.NetworkError -> setErrorStatus(user, result.message, TorrText("status.network_error"))
            is ConnectionResult.UnknownError -> setErrorStatus(user, result.message, TorrText("status.network_error"))
        }

    private suspend fun setErrorStatus(
        user: TorrOptionalUserId,
        message: TorrOptionalText,
        fallbackKey: TorrText
    ): ActionResult {
        val resolved = when (message) {
            is TorrOptionalText.Present -> message
            TorrOptionalText.Absent -> TorrOptionalText.Present(TorrText(context.i18n.t(fallbackKey.value)))
        }
        validationStore.setValidationStatus(user, PROWLARR_URL_FIELD, ValidationStatus.Error, resolved)
        return ActionResult.NoOp
    }
}
