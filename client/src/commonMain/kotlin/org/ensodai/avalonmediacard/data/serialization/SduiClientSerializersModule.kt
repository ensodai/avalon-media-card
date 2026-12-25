package org.ensodai.avalonmediacard.data.serialization

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.ActionOpenSources
import org.ensodai.avalonmediacard.contract.slot.ActionOpenUrl
import org.ensodai.avalonmediacard.contract.slot.ActionPlayVideo
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.CreateCustomListCommand
import org.ensodai.avalonmediacard.contract.slot.MarkNotificationsReadCommand
import org.ensodai.avalonmediacard.contract.slot.MarkSeasonWatchedCommand
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.contract.slot.RefreshIntegrationsCommand
import org.ensodai.avalonmediacard.contract.slot.SaveEpisodeProgressCommand
import org.ensodai.avalonmediacard.contract.slot.SaveMovieProgressCommand
import org.ensodai.avalonmediacard.contract.slot.SearchQueryCommand
import org.ensodai.avalonmediacard.contract.slot.SelectSeasonCommand
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SetRatingCommand
import org.ensodai.avalonmediacard.contract.slot.SetStatusCommand
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.ToggleCollectionCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleCustomListCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.contract.slot.UpdateCustomListCommand
import org.ensodai.avalonmediacard.contract.slot.UpdateIntegrationSettingCommand
import org.ensodai.avalonmediacard.contract.slot.UploadCustomTorrentCommand

val SduiClientSerializersModule = SerializersModule {
    polymorphicDefaultDeserializer(SlotData::class) { className ->
        UnknownSlotDeserializer(className)
    }

    // Handle unknown Actions (e.g. from plugins) in SlotData deserialization
    polymorphic(Action::class) {
        defaultDeserializer { className ->
            createUnknownActionDeserializer(className)
        }
        subclass(ActionNavigate::class, ActionNavigate.serializer())
        subclass(ActionPlayVideo::class, ActionPlayVideo.serializer())
        subclass(ActionPreparePlayer::class, ActionPreparePlayer.serializer())
        subclass(ActionOpenSources::class, ActionOpenSources.serializer())
        subclass(ActionOpenUrl::class, ActionOpenUrl.serializer())

        subclass(SearchQueryCommand::class, SearchQueryCommand.serializer())
        subclass(RefreshIntegrationsCommand::class, RefreshIntegrationsCommand.serializer())
        subclass(UpdateIntegrationSettingCommand::class, UpdateIntegrationSettingCommand.serializer())
        subclass(ToggleEpisodeWatchedCommand::class, ToggleEpisodeWatchedCommand.serializer())
        subclass(RateEpisodeCommand::class, RateEpisodeCommand.serializer())
        subclass(SaveEpisodeProgressCommand::class, SaveEpisodeProgressCommand.serializer())
        subclass(SaveMovieProgressCommand::class, SaveMovieProgressCommand.serializer())
        subclass(UploadCustomTorrentCommand::class, UploadCustomTorrentCommand.serializer())
        subclass(ToggleCollectionCommand::class, ToggleCollectionCommand.serializer())
        subclass(SetRatingCommand::class, SetRatingCommand.serializer())
        subclass(SetStatusCommand::class, SetStatusCommand.serializer())
        subclass(ToggleCustomListCommand::class, ToggleCustomListCommand.serializer())
        subclass(CreateCustomListCommand::class, CreateCustomListCommand.serializer())
        subclass(UpdateCustomListCommand::class, UpdateCustomListCommand.serializer())
        subclass(MarkSeasonWatchedCommand::class, MarkSeasonWatchedCommand.serializer())
        subclass(SelectSeasonCommand::class, SelectSeasonCommand.serializer())
        subclass(MarkNotificationsReadCommand::class, MarkNotificationsReadCommand.serializer())
    }

    polymorphic(ServerAction::class) {
        defaultDeserializer { className ->
            createUnknownActionDeserializer(className)
        }
        subclass(SearchQueryCommand::class, SearchQueryCommand.serializer())
        subclass(RefreshIntegrationsCommand::class, RefreshIntegrationsCommand.serializer())
        subclass(UpdateIntegrationSettingCommand::class, UpdateIntegrationSettingCommand.serializer())
        subclass(ToggleEpisodeWatchedCommand::class, ToggleEpisodeWatchedCommand.serializer())
        subclass(RateEpisodeCommand::class, RateEpisodeCommand.serializer())
        subclass(SaveEpisodeProgressCommand::class, SaveEpisodeProgressCommand.serializer())
        subclass(SaveMovieProgressCommand::class, SaveMovieProgressCommand.serializer())
        subclass(UploadCustomTorrentCommand::class, UploadCustomTorrentCommand.serializer())
        subclass(ToggleCollectionCommand::class, ToggleCollectionCommand.serializer())
        subclass(SetRatingCommand::class, SetRatingCommand.serializer())
        subclass(SetStatusCommand::class, SetStatusCommand.serializer())
        subclass(ToggleCustomListCommand::class, ToggleCustomListCommand.serializer())
        subclass(CreateCustomListCommand::class, CreateCustomListCommand.serializer())
        subclass(UpdateCustomListCommand::class, UpdateCustomListCommand.serializer())
        subclass(MarkSeasonWatchedCommand::class, MarkSeasonWatchedCommand.serializer())
        subclass(SelectSeasonCommand::class, SelectSeasonCommand.serializer())
        subclass(MarkNotificationsReadCommand::class, MarkNotificationsReadCommand.serializer())
    }

    // Register a custom top-level serializer for sending ServerActions via kRPC
    contextual(ServerAction::class, ClientServerActionSerializer)
}

private class UnknownSlotDeserializer(
    private val rawKind: String?
) : DeserializationStrategy<SlotData.Unsupported> {
    private val delegate = SlotData.Unsupported.serializer()
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): SlotData.Unsupported {
        val jsonDecoder = decoder as? JsonDecoder
        if (jsonDecoder != null) {
            jsonDecoder.decodeJsonElement().let { }
        } else {
            delegate.deserialize(decoder).let { }
        }
        return SlotData.Unsupported(rawKind = rawKind)
    }
}
