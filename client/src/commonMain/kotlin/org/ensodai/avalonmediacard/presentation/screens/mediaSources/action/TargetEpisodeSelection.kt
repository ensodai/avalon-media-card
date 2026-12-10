package org.ensodai.avalonmediacard.presentation.screens.mediaSources.action

internal data class TargetEpisodeSelection(
    val providerId: String,
    val sourceId: String,
    val seasonNumber: Int?,
    val episodeNumber: Int?
)
