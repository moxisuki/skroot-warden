package dev.skroot.warden.core.di

import dev.skroot.warden.contract.port.BrowserPort
import dev.skroot.warden.contract.port.DiagnosticsPort
import dev.skroot.warden.contract.port.DisguisePort
import dev.skroot.warden.contract.port.EnvPort
import dev.skroot.warden.contract.port.GuardPort
import dev.skroot.warden.contract.port.LogPort
import dev.skroot.warden.contract.port.ModulePort
import dev.skroot.warden.contract.port.RootKeyProvider
import dev.skroot.warden.contract.port.RootKeyStore
import dev.skroot.warden.contract.port.SuPort
import dev.skroot.warden.contract.port.UpdatePort
import dev.skroot.warden.core.adapter.BrowserAdapter
import dev.skroot.warden.core.adapter.DiagnosticsAdapter
import dev.skroot.warden.core.adapter.DisguiseAdapter
import dev.skroot.warden.core.adapter.EnvAdapter
import dev.skroot.warden.core.adapter.GuardAdapter
import dev.skroot.warden.core.adapter.LogAdapter
import dev.skroot.warden.core.adapter.ModuleAdapter
import dev.skroot.warden.core.adapter.SuAdapter
import dev.skroot.warden.core.update.UpdateAdapter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CoreModule {

    @Binds
    @Singleton
    abstract fun bindEnvPort(impl: EnvAdapter): EnvPort

    @Binds
    @Singleton
    abstract fun bindSuPort(impl: SuAdapter): SuPort

    @Binds
    @Singleton
    abstract fun bindModulePort(impl: ModuleAdapter): ModulePort

    @Binds
    @Singleton
    abstract fun bindGuardPort(impl: GuardAdapter): GuardPort

    @Binds
    @Singleton
    abstract fun bindLogPort(impl: LogAdapter): LogPort

    @Binds
    @Singleton
    abstract fun bindBrowserPort(impl: BrowserAdapter): BrowserPort

    @Binds
    @Singleton
    abstract fun bindDisguisePort(impl: DisguiseAdapter): DisguisePort

    @Binds
    @Singleton
    abstract fun bindDiagnosticsPort(impl: DiagnosticsAdapter): DiagnosticsPort

    @Binds
    @Singleton
    abstract fun bindUpdatePort(impl: UpdateAdapter): UpdatePort

    @Binds
    @Singleton
    abstract fun bindRootKeyProvider(impl: RootKeyHolder): RootKeyProvider

    @Binds
    @Singleton
    abstract fun bindRootKeyStore(impl: RootKeyHolder): RootKeyStore

    @Binds
    @Singleton
    abstract fun bindKeyStorage(impl: KeystoreKeyStorage): KeyStorage
}
