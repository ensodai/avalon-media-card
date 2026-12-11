package org.ensodai.avalonmediacard.data

import org.ensodai.avalonmediacard.contract.rpc.ActionRpcService
import org.ensodai.avalonmediacard.contract.rpc.AdminRpcService
import org.ensodai.avalonmediacard.contract.rpc.AiRecommendationsRpcService
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.contract.rpc.PlaybackRpcService
import org.ensodai.avalonmediacard.contract.rpc.SduiRpcService
import org.ensodai.avalonmediacard.contract.rpc.StatsRpcService
import org.ensodai.avalonmediacard.contract.rpc.TelemetryRpcService
import org.ensodai.avalonmediacard.contract.rpc.UserSettingsRpcService
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingActionRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingAdminRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingAiRecommendationsRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingAuthRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingPlaybackRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingSduiRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingStatsRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingTelemetryRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingUserSettingsRpcService
import org.ensodai.avalonmediacard.data.rpc.ReconnectingWatchPartyRpcService
import org.ensodai.avalonmediacard.data.rpc.RpcCallExecutor
import org.ensodai.avalonmediacard.data.rpc.RpcConnectionManager
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single

@Module
class AppRpcModule {

    @Single
    fun provideSduiRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): SduiRpcService = ReconnectingSduiRpcService(rpcConnectionManager, executor)

    @Single
    fun provideActionRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): ActionRpcService = ReconnectingActionRpcService(rpcConnectionManager, executor)

    @Single
    fun provideAdminRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): AdminRpcService = ReconnectingAdminRpcService(rpcConnectionManager, executor)

    @Single
    fun provideAiRecommendationsRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): AiRecommendationsRpcService = ReconnectingAiRecommendationsRpcService(rpcConnectionManager, executor)

    @Single
    fun provideAuthRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): AuthRpcService = ReconnectingAuthRpcService(rpcConnectionManager, executor)

    @Single
    fun provideTelemetryRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): TelemetryRpcService = ReconnectingTelemetryRpcService(rpcConnectionManager, executor)

    @Single
    fun providePlaybackRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): PlaybackRpcService = ReconnectingPlaybackRpcService(rpcConnectionManager, executor)

    @Single
    fun provideUserSettingsRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): UserSettingsRpcService = ReconnectingUserSettingsRpcService(rpcConnectionManager, executor)

    @Single
    fun provideStatsRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): StatsRpcService = ReconnectingStatsRpcService(rpcConnectionManager, executor)

    @Single
    fun provideWatchPartyRpcService(
        rpcConnectionManager: RpcConnectionManager,
        executor: RpcCallExecutor
    ): WatchPartyRpcService = ReconnectingWatchPartyRpcService(rpcConnectionManager, executor)
}
