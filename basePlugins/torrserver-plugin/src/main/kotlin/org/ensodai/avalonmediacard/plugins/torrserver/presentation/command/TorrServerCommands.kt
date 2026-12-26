package org.ensodai.avalonmediacard.plugins.torrserver.presentation.command

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.TemplateAction

private const val LEGACY_PKG = "org.ensodai.avalonmediacard.plugins.torrserver.domain.model"

@Serializable
@SerialName("$LEGACY_PKG.TestProwlarrConnectionCommand")
data class TestProwlarrConnectionCommand(
    @SerialName("prowlarr_url") val url: String = "",
    @SerialName("prowlarr_api_key") val apiKey: String = ""
) : TemplateAction {
    override fun withParameter(key: String, value: Any): TemplateAction = when (key) {
        "prowlarr_url" -> copy(url = value.toString())
        "prowlarr_api_key" -> copy(apiKey = value.toString())
        else -> this
    }
}

@Serializable
@SerialName("$LEGACY_PKG.TestJackettConnectionCommand")
data class TestJackettConnectionCommand(
    @SerialName("jackett_url") val url: String = "",
    @SerialName("jackett_api_key") val apiKey: String = ""
) : TemplateAction {
    override fun withParameter(key: String, value: Any): TemplateAction = when (key) {
        "jackett_url" -> copy(url = value.toString())
        "jackett_api_key" -> copy(apiKey = value.toString())
        else -> this
    }
}

@Serializable
@SerialName("$LEGACY_PKG.TestTorrServerConnectionCommand")
data class TestTorrServerConnectionCommand(
    @SerialName("torrserver_host") val host: String = "",
    @SerialName("torrserver_login") val login: String? = null,
    @SerialName("torrserver_password") val password: String? = null,
    @SerialName("use_torrserver_gst") val useGst: String? = null
) : TemplateAction {
    override fun withParameter(key: String, value: Any): TemplateAction = when (key) {
        "torrserver_host" -> copy(host = value.toString())
        "torrserver_login" -> copy(login = value.toString())
        "torrserver_password" -> copy(password = value.toString())
        "use_torrserver_gst" -> copy(useGst = value.toString())
        else -> this
    }
}

@Serializable
@SerialName("$LEGACY_PKG.SaveTorrServerSettingsCommand")
data class SaveTorrServerSettingsCommand(
    @SerialName("use_torrserver") val useTorrServer: String? = null,
    @SerialName("torrserver_host") val torrserverHost: String? = null,
    @SerialName("torrserver_login") val torrserverLogin: String? = null,
    @SerialName("torrserver_password") val torrserverPassword: String? = null,
    @SerialName("use_torrserver_gst") val useTorrServerGst: String? = null
) : TemplateAction {
    override fun withParameter(key: String, value: Any): TemplateAction = when (key) {
        "use_torrserver" -> copy(useTorrServer = value.toString())
        "torrserver_host" -> copy(torrserverHost = value.toString())
        "torrserver_login" -> copy(torrserverLogin = value.toString())
        "torrserver_password" -> copy(torrserverPassword = value.toString())
        "use_torrserver_gst" -> copy(useTorrServerGst = value.toString())
        else -> this
    }
}

@Serializable
@SerialName("$LEGACY_PKG.SaveProwlarrSettingsCommand")
data class SaveProwlarrSettingsCommand(
    @SerialName("use_prowlarr") val useProwlarr: String? = null,
    @SerialName("prowlarr_url") val prowlarrUrl: String? = null,
    @SerialName("prowlarr_api_key") val prowlarrApiKey: String? = null
) : TemplateAction {
    override fun withParameter(key: String, value: Any): TemplateAction = when (key) {
        "use_prowlarr" -> copy(useProwlarr = value.toString())
        "prowlarr_url" -> copy(prowlarrUrl = value.toString())
        "prowlarr_api_key" -> copy(prowlarrApiKey = value.toString())
        else -> this
    }
}

@Serializable
@SerialName("$LEGACY_PKG.SaveJackettSettingsCommand")
data class SaveJackettSettingsCommand(
    @SerialName("use_jackett") val useJackett: String? = null,
    @SerialName("jackett_url") val jackettUrl: String? = null,
    @SerialName("jackett_api_key") val jackettApiKey: String? = null
) : TemplateAction {
    override fun withParameter(key: String, value: Any): TemplateAction = when (key) {
        "use_jackett" -> copy(useJackett = value.toString())
        "jackett_url" -> copy(jackettUrl = value.toString())
        "jackett_api_key" -> copy(jackettApiKey = value.toString())
        else -> this
    }
}

@Serializable
@SerialName("$LEGACY_PKG.OpenTorrentInspectorCommand")
data class OpenTorrentInspectorCommand(
    val url: String,
    val title: String,
    val mediaId: String? = null,
    val mediaType: EntityType? = null
) : ServerAction

@Serializable
data class RemapFileMeta(
    val fileIndex: Int? = null,
    val fileSize: Long? = null
)

@Serializable
@SerialName("$LEGACY_PKG.RemapTorrentFileCommand")
data class RemapTorrentFileCommand(
    val mediaId: String,
    val hash: String,
    val filePath: String = "",
    val season: Int = 0,
    val episode: Int = 0,
    val fileMeta: RemapFileMeta = RemapFileMeta()
) : TemplateAction {
    val fileIndex: Int? get() = fileMeta.fileIndex
    val fileSize: Long? get() = fileMeta.fileSize

    override fun withParameter(key: String, value: Any): TemplateAction = when (key) {
        "filePath" -> copy(filePath = value.toString())
        "season" -> copy(season = value.toString().toIntOrNull() ?: season)
        "episode" -> copy(episode = value.toString().toIntOrNull() ?: episode)
        else -> this
    }
}

@Serializable
@SerialName("$LEGACY_PKG.ResetMappingCommand")
data class ResetMappingCommand(
    val mediaId: String
) : ServerAction

@Serializable
@SerialName("$LEGACY_PKG.SelectEpisodeCommand")
data class SelectEpisodeCommand(
    val mediaId: String,
    val seasonNumber: Int,
    val episodeNumber: Int
) : ServerAction
