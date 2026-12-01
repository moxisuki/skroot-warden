package dev.skroot.warden.core.adapter

import com.linux.permissionmanager.bridge.NativeBridge
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.map
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.model.SuEntry
import dev.skroot.warden.contract.port.RootKeyProvider
import dev.skroot.warden.contract.port.SuPort
import dev.skroot.warden.core.support.SuRowDto
import dev.skroot.warden.core.support.WardenJson
import dev.skroot.warden.core.support.commandReport
import dev.skroot.warden.core.support.decodeComponent
import dev.skroot.warden.core.support.nativeCall
import dev.skroot.warden.core.support.parse
import kotlinx.serialization.builtins.ListSerializer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SuAdapter @Inject constructor(
    private val keys: RootKeyProvider,
) : SuPort {

    override suspend fun list(): WardenResult<List<SuEntry>> =
        nativeCall(keys) { NativeBridge.getSuAuthList(it) }
            .parse { json ->
                WardenJson.decodeFromString(ListSerializer(SuRowDto.serializer()), json)
                    .map { SuEntry(packageName = decodeComponent(it.packageName)) }
            }

    override suspend fun grant(packageName: String): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.addSuAuth(it, packageName) }.map(::commandReport)

    override suspend fun revoke(packageName: String): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.removeSuAuth(it, packageName) }.map(::commandReport)

    override suspend fun clear(): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.clearSuAuthList(it) }.map(::commandReport)
}
