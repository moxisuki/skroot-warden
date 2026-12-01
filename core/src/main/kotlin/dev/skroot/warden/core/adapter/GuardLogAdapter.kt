package dev.skroot.warden.core.adapter

import com.linux.permissionmanager.bridge.NativeBridge
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.map
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.port.GuardPort
import dev.skroot.warden.contract.port.LogPort
import dev.skroot.warden.contract.port.RootKeyProvider
import dev.skroot.warden.core.support.commandReport
import dev.skroot.warden.core.support.nativeCall
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GuardAdapter @Inject constructor(
    private val keys: RootKeyProvider,
) : GuardPort {

    override suspend fun bootFailProtectEnabled(): WardenResult<Boolean> =
        nativeCall(keys) { NativeBridge.isBootFailProtectEnabled(it) }

    override suspend fun setBootFailProtect(enabled: Boolean): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.setBootFailProtectEnabled(it, enabled) }.map(::commandReport)

    override suspend fun adbForcedDisabled(): WardenResult<Boolean> =
        nativeCall(keys) { NativeBridge.isAdbForcedDisabled(it) }

    override suspend fun setAdbForcedDisabled(enabled: Boolean): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.setAdbForcedDisabled(it, enabled) }.map(::commandReport)
}

@Singleton
class LogAdapter @Inject constructor(
    private val keys: RootKeyProvider,
) : LogPort {

    override suspend fun enabled(): WardenResult<Boolean> =
        nativeCall(keys) { NativeBridge.isSkrootLogEnabled(it) }

    override suspend fun setEnabled(enabled: Boolean): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.setSkrootLogEnabled(it, enabled) }.map(::commandReport)

    override suspend fun read(): WardenResult<String> =
        nativeCall(keys) { NativeBridge.readSkrootLog(it) }

    override suspend fun clear(): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.clearSkrootLog(it) }.map(::commandReport)
}
