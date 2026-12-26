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
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveJackettSettingsCommand

private const val SETTINGS_ERROR_CODE = 500

class SaveJackettSettingsUseCase(
    private val context: PluginContext,
    private val repository: SettingsRepository
) {
    suspend fun execute(user: TorrOptionalUserId, cmd: SaveJackettSettingsCommand): ActionResult =
        suspendRunCatching {
            cmd.useJackett?.let {
                repository.saveSetting(user, TorrSettingKey("use_jackett"), TorrOptionalText.Present(TorrText(it)))
            }
            cmd.jackettUrl?.let {
                repository.saveSetting(user, TorrSettingKey("jackett_url"), TorrOptionalText.Present(TorrText(it)))
            }
            cmd.jackettApiKey?.let {
                repository.saveSetting(user, TorrSettingKey("jackett_api_key"), TorrOptionalText.Present(TorrText(it)))
            }
            ActionResult.ShowNotification(context.i18n.t("status.settings_saved"), "success")
        }.getOrElse { e ->
            ActionResult.Error(SETTINGS_ERROR_CODE, e.message ?: "Error saving settings")
        }
}
