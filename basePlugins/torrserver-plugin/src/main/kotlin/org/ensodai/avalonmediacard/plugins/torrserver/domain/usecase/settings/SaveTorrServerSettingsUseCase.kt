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
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveTorrServerSettingsCommand

private const val TORRSERVER_SETTINGS_ERROR_CODE = 500

class SaveTorrServerSettingsUseCase(
    private val context: PluginContext,
    private val repository: SettingsRepository
) {
    suspend fun execute(user: TorrOptionalUserId, cmd: SaveTorrServerSettingsCommand): ActionResult =
        suspendRunCatching {
            cmd.useTorrServer?.let {
                repository.saveSetting(user, TorrSettingKey("use_torrserver"), TorrOptionalText.Present(TorrText(it)))
            }
            cmd.torrserverHost?.let {
                repository.saveSetting(user, TorrSettingKey("torrserver_host"), TorrOptionalText.Present(TorrText(it)))
            }
            cmd.torrserverLogin?.let {
                repository.saveSetting(user, TorrSettingKey("torrserver_login"), TorrOptionalText.Present(TorrText(it)))
            }
            cmd.torrserverPassword?.let {
                repository.saveSetting(
                    user,
                    TorrSettingKey("torrserver_password"),
                    TorrOptionalText.Present(TorrText(it))
                )
            }
            cmd.useTorrServerGst?.let {
                repository.saveSetting(
                    user,
                    TorrSettingKey("use_torrserver_gst"),
                    TorrOptionalText.Present(TorrText(it))
                )
            }
            ActionResult.ShowNotification(context.i18n.t("status.settings_saved"), "success")
        }.getOrElse { e ->
            ActionResult.Error(TORRSERVER_SETTINGS_ERROR_CODE, e.message ?: "Error saving settings")
        }
}
