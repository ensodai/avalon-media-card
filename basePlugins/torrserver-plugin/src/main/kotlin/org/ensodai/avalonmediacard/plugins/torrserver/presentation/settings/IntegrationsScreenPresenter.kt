package org.ensodai.avalonmediacard.plugins.torrserver.presentation.settings

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SettingField
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.ValidationStateTracker
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveJackettSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveProwlarrSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveTorrServerSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestJackettConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestProwlarrConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestTorrServerConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.settings.model.SearchEngineState
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.settings.model.TorrServerState
import kotlin.uuid.Uuid

private const val DEFAULT_TORRSERVER_HOST = "http://127.0.0.1:8090"
private const val DEFAULT_PROWLARR_URL = "http://localhost:9696"
private const val DEFAULT_JACKETT_URL = "http://localhost:9117"

private data class TextFieldValidation(
    val validateAction: ServerAction? = null,
    val status: ValidationStatus = ValidationStatus.None,
    val message: String? = null
)

private data class TextFieldMeta(
    val key: String,
    val label: String,
    val placeholder: String,
    val isSensitive: Boolean
)

private data class SearchEngineMeta(
    val prefix: String,
    val urlLabel: String,
    val defaultUrl: String
)

private data class SearchEngineSlotSpec(
    val engine: SearchEngineState,
    val meta: SearchEngineMeta,
    val hasShared: Boolean,
    val validation: TextFieldValidation,
    val saveAction: ServerAction
)

private data class IntegrationsSnapshot(
    val torr: TorrServerState,
    val prowl: SearchEngineState,
    val jack: SearchEngineState,
    val validationStatesMap: Map<String, Map<String, Pair<ValidationStatus, String?>>>
)

class IntegrationsScreenPresenter(
    private val pluginId: String,
    private val context: PluginContext
) {
    val layoutNodes = listOf(
        LayoutNode("${pluginId}_torrserver", SlotId.Integrations),
        LayoutNode("${pluginId}_prowlarr", SlotId.Integrations),
        LayoutNode("${pluginId}_jackett", SlotId.Integrations)
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getIntegrationsSlots(userId: Uuid?): ScreenSlots {
        if (userId == null) {
            return ScreenSlots(layout = emptyList(), flow = emptyFlow())
        }

        val finalSettingsFlow = observeIntegrationsSnapshot(userId)
            .map { snapshot -> buildIntegrationUpdates(userId, snapshot) }
            .flatMapConcat { updates -> flow { updates.forEach { emit(it) } } }

        return ScreenSlots(
            layout = layoutNodes,
            flow = finalSettingsFlow.map { ScreenStreamEvent.Update(it) }
        )
    }

    private fun observeIntegrationsSnapshot(userId: Uuid): Flow<IntegrationsSnapshot> {
        val torrServerFlow = combine(
            context.userSettings.observeBoolean(userId, "use_torrserver", true),
            context.userSettings.observeString(userId, "torrserver_host", DEFAULT_TORRSERVER_HOST),
            context.userSettings.observeString(userId, "torrserver_login", ""),
            context.userSettings.observeString(userId, "torrserver_password", ""),
            context.userSettings.observeBoolean(userId, "use_torrserver_gst", false)
        ) { useTorr, host, login, pass, useGst ->
            TorrServerState(useTorr, host, login, pass, useGst)
        }
        val prowlarrFlow = combine(
            context.userSettings.observeBoolean(userId, "use_prowlarr", false),
            context.userSettings.observeString(userId, "prowlarr_url", DEFAULT_PROWLARR_URL),
            context.userSettings.observeString(userId, "prowlarr_api_key", "")
        ) { useProwl, url, key -> SearchEngineState(useProwl, url, key) }
        val jackettFlow = combine(
            context.userSettings.observeBoolean(userId, "use_jackett", false),
            context.userSettings.observeString(userId, "jackett_url", DEFAULT_JACKETT_URL),
            context.userSettings.observeString(userId, "jackett_api_key", "")
        ) { useJack, url, key -> SearchEngineState(useJack, url, key) }

        return combine(
            torrServerFlow,
            prowlarrFlow,
            jackettFlow,
            ValidationStateTracker.validationStates
        ) { torr, prowl, jack, validationStatesMap ->
            IntegrationsSnapshot(torr, prowl, jack, validationStatesMap)
        }
    }

    private suspend fun buildIntegrationUpdates(
        userId: Uuid,
        snapshot: IntegrationsSnapshot
    ): List<SlotUpdate> {
        val userStates = snapshot.validationStatesMap[userId.toString()].orEmpty()
        val torrStatus = statusFor(snapshot.torr.use, userStates["torrserver_host"])
        val prowlStatus = statusFor(snapshot.prowl.use, userStates["prowlarr_url"])
        val jackStatus = statusFor(snapshot.jack.use, userStates["jackett_url"])

        val hasSharedTorr = context.integrationManager.getTorrServerHost(null) != null
        val hasSharedProwl = context.integrationManager.getProwlarrSettings(null) != null
        val hasSharedJack = context.integrationManager.getJackettSettings(null) != null

        return listOf(
            buildTorrServerSlot(snapshot.torr, torrStatus, userStates["torrserver_host"]?.second, hasSharedTorr),
            buildProwlarrSlot(snapshot.prowl, prowlStatus, userStates["prowlarr_url"]?.second, hasSharedProwl),
            buildJackettSlot(snapshot.jack, jackStatus, userStates["jackett_url"]?.second, hasSharedJack)
        )
    }

    private suspend fun buildTorrServerSlot(
        torr: TorrServerState,
        status: ValidationStatus,
        msg: String?,
        hasShared: Boolean
    ): SlotUpdate {
        val descKey = if (!torr.use && hasShared) {
            "settings.torrserver.shared_desc"
        } else {
            "settings.torrserver.personal_desc"
        }
        return settingsSlotUpdate(
            nodeId = "${pluginId}_torrserver",
            title = context.i18n.t("settings.torrserver.title"),
            description = context.i18n.t(descKey),
            fields = buildTorrServerFields(torr, status, msg),
            saveAction = SaveTorrServerSettingsCommand(),
            status = status
        )
    }

    private suspend fun buildTorrServerFields(
        torr: TorrServerState,
        status: ValidationStatus,
        msg: String?
    ): List<SettingField> = listOf(
        SettingField.Toggle(
            key = "use_torrserver",
            label = context.i18n.t("settings.torrserver.use_personal"),
            value = torr.use,
            onChangeAction = SaveTorrServerSettingsCommand()
        ),
        textField(
            meta = TextFieldMeta(
                key = "torrserver_host",
                label = context.i18n.t("settings.torrserver.address"),
                placeholder = DEFAULT_TORRSERVER_HOST,
                isSensitive = false
            ),
            value = torr.host ?: DEFAULT_TORRSERVER_HOST,
            isEnabled = torr.use,
            validation = TextFieldValidation(
                validateAction = TestTorrServerConnectionCommand(),
                status = status,
                message = msg
            )
        ),
        SettingField.Toggle(
            key = "use_torrserver_gst",
            label = context.i18n.t("settings.torrserver.gst_transcode"),
            value = torr.useGst,
            onChangeAction = SaveTorrServerSettingsCommand()
        )
    ) + buildTorrServerAuthFields(torr)

    private suspend fun buildTorrServerAuthFields(torr: TorrServerState): List<SettingField> = listOf(
        textField(
            meta = TextFieldMeta(
                key = "torrserver_login",
                label = context.i18n.t("settings.torrserver.login"),
                placeholder = context.i18n.t("settings.torrserver.login_placeholder"),
                isSensitive = false
            ),
            value = torr.login.orEmpty(),
            isEnabled = torr.use
        ),
        textField(
            meta = TextFieldMeta(
                key = "torrserver_password",
                label = context.i18n.t("settings.torrserver.password"),
                placeholder = context.i18n.t("settings.torrserver.password_placeholder"),
                isSensitive = true
            ),
            value = torr.pass.orEmpty(),
            isEnabled = torr.use
        )
    )

    private suspend fun buildProwlarrSlot(
        prowl: SearchEngineState,
        status: ValidationStatus,
        msg: String?,
        hasShared: Boolean
    ): SlotUpdate = buildSearchEngineSlot(
        SearchEngineSlotSpec(
            engine = prowl,
            meta = SearchEngineMeta("prowlarr", "URL Prowlarr", DEFAULT_PROWLARR_URL),
            hasShared = hasShared,
            validation = TextFieldValidation(TestProwlarrConnectionCommand(), status, msg),
            saveAction = SaveProwlarrSettingsCommand()
        )
    )

    private suspend fun buildJackettSlot(
        jack: SearchEngineState,
        status: ValidationStatus,
        msg: String?,
        hasShared: Boolean
    ): SlotUpdate = buildSearchEngineSlot(
        SearchEngineSlotSpec(
            engine = jack,
            meta = SearchEngineMeta("jackett", "URL Jackett", DEFAULT_JACKETT_URL),
            hasShared = hasShared,
            validation = TextFieldValidation(TestJackettConnectionCommand(), status, msg),
            saveAction = SaveJackettSettingsCommand()
        )
    )

    private suspend fun buildSearchEngineSlot(spec: SearchEngineSlotSpec): SlotUpdate {
        val prefix = spec.meta.prefix
        val descKey = if (!spec.engine.use && spec.hasShared) {
            "settings.$prefix.shared_desc"
        } else {
            "settings.$prefix.personal_desc"
        }
        return settingsSlotUpdate(
            nodeId = "${pluginId}_$prefix",
            title = context.i18n.t("settings.$prefix.title"),
            description = context.i18n.t(descKey),
            fields = buildSearchEngineFields(spec),
            saveAction = spec.saveAction,
            status = spec.validation.status
        )
    }

    private suspend fun buildSearchEngineFields(spec: SearchEngineSlotSpec): List<SettingField> {
        val prefix = spec.meta.prefix
        val engine = spec.engine
        return listOf(
            SettingField.Toggle(
                key = "use_$prefix",
                label = context.i18n.t("settings.$prefix.use_personal"),
                value = engine.use,
                onChangeAction = spec.saveAction
            ),
            textField(
                meta = TextFieldMeta("${prefix}_url", spec.meta.urlLabel, spec.meta.defaultUrl, isSensitive = false),
                value = engine.url ?: spec.meta.defaultUrl,
                isEnabled = engine.use,
                validation = spec.validation
            ),
            textField(
                meta = TextFieldMeta(
                    key = "${prefix}_api_key",
                    label = context.i18n.t("settings.$prefix.apikey"),
                    placeholder = context.i18n.t("settings.$prefix.apikey_placeholder"),
                    isSensitive = true
                ),
                value = engine.key.orEmpty(),
                isEnabled = engine.use
            )
        )
    }

    private fun textField(
        meta: TextFieldMeta,
        value: String,
        isEnabled: Boolean,
        validation: TextFieldValidation = TextFieldValidation()
    ) = SettingField.TextField(
        key = meta.key,
        label = meta.label,
        value = value,
        placeholder = meta.placeholder,
        isSensitive = meta.isSensitive,
        isEnabled = isEnabled,
        validateAction = validation.validateAction,
        validationStatus = validation.status,
        validationMessage = validation.message
    )

    private suspend fun settingsSlotUpdate(
        nodeId: String,
        title: String,
        description: String,
        fields: List<SettingField>,
        saveAction: org.ensodai.avalonmediacard.contract.slot.ServerAction,
        status: ValidationStatus
    ): SlotUpdate = SlotUpdate(
        slotId = SlotId.Integrations,
        nodeId = nodeId,
        state = SlotState.Content(
            SlotData.SettingsGroup(
                title = title,
                description = description,
                fields = fields,
                saveAction = saveAction,
                saveActionLabel = context.i18n.t("settings.save"),
                isSaveEnabled = true,
                connectionStatus = status
            )
        )
    )
}

private fun statusFor(
    enabled: Boolean,
    entry: Pair<ValidationStatus, String?>?
): ValidationStatus = if (enabled) entry?.first ?: ValidationStatus.None else ValidationStatus.None
