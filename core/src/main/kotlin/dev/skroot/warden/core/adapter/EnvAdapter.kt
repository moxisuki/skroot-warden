package dev.skroot.warden.core.adapter

import com.linux.permissionmanager.bridge.NativeBridge
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.map
import dev.skroot.warden.contract.model.BasicTestItem
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.model.EnvState
import dev.skroot.warden.contract.model.HotloadMethod
import dev.skroot.warden.contract.model.InstallMode
import dev.skroot.warden.contract.port.EnvPort
import dev.skroot.warden.contract.port.RootKeyProvider
import dev.skroot.warden.core.support.commandReport
import dev.skroot.warden.core.support.nativeCall
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EnvAdapter @Inject constructor(
    private val keys: RootKeyProvider,
) : EnvPort {

    override suspend fun state(): WardenResult<EnvState> =
        nativeCall(keys) { NativeBridge.getSkrootEnvState(it) }.map(::toEnvState)

    override suspend fun installedVersion(): WardenResult<String> =
        nativeCall(keys) { NativeBridge.getInstalledSkrootEnvVersion(it) }

    override suspend fun testRoot(): WardenResult<String> =
        nativeCall(keys) { NativeBridge.testRoot(it) }

    override suspend fun channelHealthy(): WardenResult<Boolean> =
        nativeCall(keys) { NativeBridge.testSkrootBasics(it, BasicTestItem.CHANNEL.sdkValue).contains("OK") }

    override suspend fun install(
        mode: InstallMode,
        exploit: HotloadMethod,
    ): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.installSkrootEnv(it, mode.sdkValue, exploit.configValue) }
            .map(::commandReport)

    override suspend fun uninstall(): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.uninstallSkrootEnv(it) }.map(::commandReport)

    override suspend fun restartZygote(): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.restartZygote64(it) }.map(::commandReport)

    override suspend fun runRootCommand(command: String): WardenResult<String> =
        nativeCall(keys) { NativeBridge.runRootCmd(it, command) }

    override suspend fun basicTest(item: BasicTestItem): WardenResult<String> =
        nativeCall(keys) { NativeBridge.testSkrootBasics(it, item.sdkValue) }

    override suspend fun defaultModuleTest(name: String): WardenResult<String> =
        nativeCall(keys) { NativeBridge.testSkrootDefaultModule(it, name) }
}

/** 状态串包含判定，顺序与上游一致（NotInstalled 优先于 Running）。 */
internal fun toEnvState(raw: String): EnvState = when {
    raw.contains("NotInstalled") -> EnvState.NOT_INSTALLED
    raw.contains("Fault") -> EnvState.FAULT
    raw.contains("Running") -> EnvState.RUNNING
    else -> EnvState.UNKNOWN
}
