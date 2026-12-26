package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings

import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.ConnectionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFieldKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHost
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.ValidationStateStore

private val TORRSERVER_HOST_FIELD = TorrFieldKey("torrserver_host")

data class TorrServerConnectionRequest(
    val host: TorrHost,
    val login: TorrOptionalText,
    val pass: TorrOptionalText,
    val useGstStr: TorrOptionalText
)

class TestTorrServerConnectionUseCase(
    private val context: PluginContext,
    private val repository: TorrServerRepository,
    private val validationStore: ValidationStateStore
) {
    suspend fun execute(
        user: TorrOptionalUserId,
        request: TorrServerConnectionRequest
    ): ActionResult {
        validationStore.setValidationStatus(
            user,
            TORRSERVER_HOST_FIELD,
            ValidationStatus.Pending,
            TorrOptionalText.Present(TorrText(context.i18n.t("status.checking")))
        )
        return if (request.host.value.isBlank()) {
            validationStore.setValidationStatus(
                user,
                TORRSERVER_HOST_FIELD,
                ValidationStatus.Error,
                TorrOptionalText.Present(TorrText(context.i18n.t("status.enter_url")))
            )
            ActionResult.NoOp
        } else {
            applyValidationResult(user, checkServerAndGst(request))
        }
    }

    private suspend fun checkServerAndGst(request: TorrServerConnectionRequest): ConnectionResult {
        val base = when (repository.testConnection(request.host, request.login, request.pass).value) {
            "OK" -> ConnectionResult.Success
            "AUTH_ERROR" -> ConnectionResult.AuthError(
                TorrOptionalText.Present(TorrText(context.i18n.t("status.auth_error")))
            )
            else -> ConnectionResult.NetworkError(
                TorrOptionalText.Present(TorrText(context.i18n.t("status.network_error")))
            )
        }
        val gstRequested = (request.useGstStr as? TorrOptionalText.Present)?.text?.value == "true"
        return if (base is ConnectionResult.Success && gstRequested) {
            when (repository.testGstConnection(request.host, request.login, request.pass).value) {
                "OK" -> ConnectionResult.Success
                "NOT_FOUND" -> ConnectionResult.NetworkError(TorrOptionalText.Present(TorrText("GST not found")))
                "AUTH_ERROR" -> ConnectionResult.AuthError(
                    TorrOptionalText.Present(TorrText(context.i18n.t("status.auth_error")))
                )
                else -> ConnectionResult.NetworkError(
                    TorrOptionalText.Present(TorrText(context.i18n.t("status.network_error")))
                )
            }
        } else {
            base
        }
    }

    private suspend fun applyValidationResult(user: TorrOptionalUserId, result: ConnectionResult): ActionResult =
        when (result) {
            ConnectionResult.Success -> {
                validationStore.setValidationStatus(
                    user,
                    TORRSERVER_HOST_FIELD,
                    ValidationStatus.Success,
                    TorrOptionalText.Present(TorrText(context.i18n.t("status.connected")))
                )
                ActionResult.ShowNotification(context.i18n.t("notification.torrserver_success"), "success")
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
        validationStore.setValidationStatus(user, TORRSERVER_HOST_FIELD, ValidationStatus.Error, resolved)
        return ActionResult.NoOp
    }
}
