package dev.skroot.warden.core.adapter

import com.linux.permissionmanager.bridge.NativeBridge
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.map
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.model.SystemStatus
import dev.skroot.warden.contract.port.DiagnosticsPort
import dev.skroot.warden.contract.port.RootKeyProvider
import dev.skroot.warden.core.support.SystemStatusDto
import dev.skroot.warden.core.support.WardenJson
import dev.skroot.warden.core.support.commandReport
import dev.skroot.warden.core.support.nativeCall
import dev.skroot.warden.core.support.nativeCallKeyless
import dev.skroot.warden.core.support.parse
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DiagnosticsAdapter @Inject constructor(
    private val keys: RootKeyProvider,
) : DiagnosticsPort {

    override suspend fun systemStatus(): WardenResult<SystemStatus> =
        nativeCallKeyless { NativeBridge.getSystemStatusJson() }
            .parse { json ->
                val dto = WardenJson.decodeFromString(SystemStatusDto.serializer(), json)
                SystemStatus(
                    selinuxMode = dto.selinux,
                    seccompMode = dto.seccomp,
                    adbEnabled = dto.adb,
                )
            }

    override suspend fun sdkVersion(): WardenResult<String> =
        nativeCallKeyless { NativeBridge.getSdkVersion() }

    override suspend fun oneplusBypassHealthy(): WardenResult<Boolean> =
        nativeCall(keys) { NativeBridge.oneplusBypassIsWorkNormal(it) }

    override suspend fun oneplusBypassWriteStage1(): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.oneplusBypassWriteStage1(it) }.map(::commandReport)
}
