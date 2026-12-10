package org.ensodai.avalonmediacard.feature.sync.application.processors

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.ExternalDataSyncProvider
import org.ensodai.avalonmediacard.auth.TraktSettings
import org.ensodai.avalonmediacard.contract.model.IntegrationService


@Deprecated("Unused Trakt sync context; retained only for deprecated sync processors.")
data class SyncContext(
    val userId: Uuid,
    val service: IntegrationService,
    val isFirstSync: Boolean,
    val accessToken: String,
    val syncProvider: ExternalDataSyncProvider,
    val settings: TraktSettings
)
