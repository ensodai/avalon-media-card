package org.ensodai.avalonmediacard.plugins.samsungtv

import kotlinx.coroutines.launch
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.plugins.samsungtv.domain.RegisterSamsungWidgetCommand
import org.ensodai.avalonmediacard.plugins.samsungtv.domain.SamsungWidgetRegistrar
import org.ensodai.avalonmediacard.plugins.samsungtv.domain.SaveSamsungTvSettingsCommand
import org.ensodai.avalonmediacard.plugins.samsungtv.presentation.SamsungTvScreenRegistry
import org.ensodai.avalonmediacard.plugins.samsungtv.presentation.SamsungTvSettingsPresenter
import java.io.IOException
import kotlin.uuid.Uuid

private const val HTTP_INTERNAL_ERROR = 500

/**
 * Drop-in plugin: registers a Tizen widget for Samsung Smart TV.
 * Publishes `.wgt`, URL Launcher files and Smart Hub preview into `WEB_DIR`
 * so the existing static file server exposes them — no core route is required.
 */
class SamsungTvPlugin : AvalonPlugin {
    override val id: String = SamsungTvPaths.PLUGIN_ID
    override val name: String = "Samsung TV Widget"
    override val version: String = "1.2.2"
    override val author: String = "Avalon Media Card"

    override fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(Action::class) {
            subclass(SaveSamsungTvSettingsCommand::class)
            subclass(RegisterSamsungWidgetCommand::class)
        }
        polymorphic(ServerAction::class) {
            subclass(SaveSamsungTvSettingsCommand::class)
            subclass(RegisterSamsungWidgetCommand::class)
        }
    }

    override fun onInitialize(context: PluginContext) {
        val widgetRegistrar = SamsungWidgetRegistrar(context, version)
        publishInitialResources(context, widgetRegistrar)

        context.scope.launch {
            suspendRunCatching { widgetRegistrar.register() }
                .onFailure { context.logger.error("Failed to register Samsung TV widget", it) }
        }

        val settingsPresenter = SamsungTvSettingsPresenter(id, context)
        SamsungTvScreenRegistry.register(context, id, settingsPresenter)

        context.actions.bind<SaveSamsungTvSettingsCommand> { cmd, userId ->
            saveSettings(context, cmd, userId)
            registerWidgetWithNotification(context, widgetRegistrar, userId, "Failed to refresh Samsung TV widget")
        }

        context.actions.bind<RegisterSamsungWidgetCommand> { _, userId ->
            registerWidgetWithNotification(context, widgetRegistrar, userId, "Failed to register Samsung TV widget")
        }

        context.logger.info("Samsung TV widget plugin initialized")
    }

    private fun publishInitialResources(context: PluginContext, widgetRegistrar: SamsungWidgetRegistrar) {
        try {
            widgetRegistrar.publishBundledResources()
        } catch (e: IOException) {
            context.logger.error("Failed to publish Samsung TV widget files", e)
        } catch (e: IllegalStateException) {
            context.logger.error("Failed to publish Samsung TV widget files", e)
        }
    }

    private suspend fun saveSettings(context: PluginContext, cmd: SaveSamsungTvSettingsCommand, userId: Uuid?) {
        cmd.widgetEnabled?.let {
            context.settings.setBoolean(SamsungTvPaths.SETTING_ENABLED, it.equals("true", ignoreCase = true))
        }
        cmd.publicBaseUrl?.let {
            context.settings.setString(SamsungTvPaths.SETTING_PUBLIC_URL, SamsungTvPaths.normalizeBaseUrl(it))
        }
        if (userId != null) {
            context.settings.setString(SamsungTvPaths.SETTING_PREVIEW_USER, userId.toString())
        }
    }

    private suspend fun registerWidgetWithNotification(
        context: PluginContext,
        widgetRegistrar: SamsungWidgetRegistrar,
        userId: Uuid?,
        failureMessage: String
    ): ActionResult = suspendRunCatching {
        widgetRegistrar.register(userId)
        ActionResult.ShowNotification(context.i18n.t("status.widget_registered"), "success")
    }.getOrElse { error ->
        context.logger.error(failureMessage, error)
        ActionResult.Error(HTTP_INTERNAL_ERROR, error.message ?: "Failed to register Samsung TV widget")
    }
}
