package org.ensodai.avalonmediacard

import kotlinx.rpc.krpc.ktor.server.KrpcRoute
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
import org.ensodai.avalonmediacard.feature.aiRecommendations.api.AiRecommendationsRpcServiceImpl
import org.ensodai.avalonmediacard.feature.stats.api.StatsRpcServiceImpl
import org.ensodai.avalonmediacard.feature.watchparty.api.WatchPartyRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.ActionRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.AdminRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.AuthRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.PlaybackRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.SduiRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.TelemetryRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.UserSettingsRpcServiceImpl
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.koin.core.parameter.parametersOf
import org.koin.ktor.ext.getKoin

internal fun KrpcRoute.registerRpcServices(sessionContext: RpcSessionContext) {
    registerService<AuthRpcService> {
        call.application.getKoin().get<AuthRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<SduiRpcService> {
        call.application.getKoin().get<SduiRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<ActionRpcService> {
        call.application.getKoin().get<ActionRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<AdminRpcService> {
        call.application.getKoin().get<AdminRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<TelemetryRpcService> {
        call.application.getKoin().get<TelemetryRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<PlaybackRpcService> {
        call.application.getKoin().get<PlaybackRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<UserSettingsRpcService> {
        call.application.getKoin().get<UserSettingsRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<StatsRpcService> {
        call.application.getKoin().get<StatsRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<WatchPartyRpcService> {
        call.application.getKoin().get<WatchPartyRpcServiceImpl> { parametersOf(sessionContext) }
    }
    registerService<AiRecommendationsRpcService> {
        call.application.getKoin().get<AiRecommendationsRpcServiceImpl> { parametersOf(sessionContext) }
    }
}
