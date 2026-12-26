package org.ensodai.avalonmediacard.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineDispatcher
import org.ensodai.avalonmediacard.contract.rpc.TelemetryRpcService
import org.ensodai.avalonmediacard.core.AppUpdateManager
import org.ensodai.avalonmediacard.core.ClientDispatchers
import org.ensodai.avalonmediacard.core.createPlatformUpdateManager
import org.ensodai.avalonmediacard.data.rpc.RpcCallExecutor
import org.ensodai.avalonmediacard.data.rpc.RpcConnectionManager
import org.ensodai.avalonmediacard.presentation.DialogManager
import org.ensodai.avalonmediacard.presentation.telemetry.TelemetryTracker
import org.ensodai.avalonmediacard.presentation.telemetry.TelemetryTrackerImpl
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single

@Module(includes = [AppRpcModule::class])
@ComponentScan("org.ensodai.avalonmediacard")
class AppClientModule {

    @Single
    fun defaultDispatcher(): CoroutineDispatcher = ClientDispatchers.default

    @Single
    fun dataStore() = createDataStore()

    @Single
    fun tokenStorage(
        datastore: DataStore<Preferences>,
        dispatcher: CoroutineDispatcher
    ) = TokenStorage(datastore, dispatcher)

    @Single
    fun appSettingsStorage(
        datastore: DataStore<Preferences>,
        dispatcher: CoroutineDispatcher
    ) = AppSettingsStorage(datastore, dispatcher)

    @Single
    fun rpcConnectionManager(tokenStorage: TokenStorage) = RpcConnectionManager(tokenStorage)

    @Single
    fun rpcCallExecutor(manager: RpcConnectionManager) = RpcCallExecutor(manager)

    @Single
    fun telemetryTracker(
        telemetryRpcService: TelemetryRpcService,
        dispatcher: CoroutineDispatcher
    ): TelemetryTracker = TelemetryTrackerImpl(telemetryRpcService, dispatcher)

    @Single
    fun dialogManager() = DialogManager()

    @Single
    fun provideAppUpdateManager(): AppUpdateManager = createPlatformUpdateManager()
}

@org.koin.core.annotation.KoinApplication(modules = [AppClientModule::class])
object AppKoinConfig
