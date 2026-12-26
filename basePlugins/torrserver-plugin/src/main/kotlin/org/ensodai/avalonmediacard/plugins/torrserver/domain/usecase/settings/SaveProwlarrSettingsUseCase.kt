package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrSettingKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.SettingsRepository
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.saveSetting
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveProwlarrSettingsCommand

private const val SETTINGS_SAVE_ERROR_CODE = 500

class SaveProwlarrSettingsUseCase(
    private val context: PluginContext,
    private val repository: SettingsRepository
) {
    suspend fun execute(user: TorrOptionalUserId, cmd: SaveProwlarrSettingsCommand): ActionResult =
        suspendRunCatching {
            cmd.useProwlarr?.let {
                repository.saveSetting(user, TorrSettingKey("use_prowlarr"), TorrOptionalText.Present(TorrText(it)))
            }
            cmd.prowlarrUrl?.let {
                repository.saveSetting(user, TorrSettingKey("prowlarr_url"), TorrOptionalText.Present(TorrText(it)))
            }
            cmd.prowlarrApiKey?.let {
                repository.saveSetting(
                    user,
                    TorrSettingKey("prowlarr_api_key"),
                    TorrOptionalText.Present(TorrText(it))
                )
            }
            ActionResult.ShowNotification(context.i18n.t("status.settings_saved"), "success")
        }.getOrElse { e ->
            ActionResult.Error(SETTINGS_SAVE_ERROR_CODE, e.message ?: "Error saving settings")
        }
}
