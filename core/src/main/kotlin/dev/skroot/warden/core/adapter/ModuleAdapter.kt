package dev.skroot.warden.core.adapter

import android.content.Context
import com.linux.permissionmanager.bridge.NativeBridge
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.map
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.model.InstalledModule
import dev.skroot.warden.contract.model.ModuleDescriptor
import dev.skroot.warden.contract.model.ModuleState
import dev.skroot.warden.contract.port.ModulePort
import dev.skroot.warden.contract.port.RootKeyProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.skroot.warden.core.support.ModuleDescDto
import dev.skroot.warden.core.support.ModuleRowDto
import dev.skroot.warden.core.support.WardenJson
import dev.skroot.warden.core.support.WebUiAutoOpenGuard
import dev.skroot.warden.core.support.commandReport
import dev.skroot.warden.core.support.decodeComponent
import dev.skroot.warden.core.support.nativeCall
import dev.skroot.warden.core.support.parse
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ModuleAdapter @Inject constructor(
    private val keys: RootKeyProvider,
    @ApplicationContext private val context: Context,
) : ModulePort {

    override suspend fun list(): WardenResult<List<InstalledModule>> =
        nativeCall(keys) { NativeBridge.getSkrootModuleList(it) }
            .parse { json ->
                WardenJson.decodeFromString(ListSerializer(ModuleRowDto.serializer()), json).map { row ->
                    InstalledModule(
                        descriptor = row.desc.toModel(),
                        state = toModuleState(row.state),
                    )
                }
            }

    override suspend fun install(zipFilePath: String, devRunOnce: Boolean): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.installSkrootModule(it, zipFilePath, devRunOnce) }
            .map(::commandReport)

    override suspend fun uninstall(id: String): WardenResult<CommandReport> =
        nativeCall(keys) { NativeBridge.uninstallSkrootModule(it, id) }.map(::commandReport)

    /** 描述串既可能是 desc 对象本身，也可能包一层 {"desc":{...}}，两种都接受。 */
    override suspend fun describe(zipFilePath: String): WardenResult<ModuleDescriptor> =
        nativeCall(keys) { NativeBridge.parseSkrootModuleDesc(it, zipFilePath) }
            .parse { json ->
                val element = WardenJson.parseToJsonElement(json)
                val obj: JsonObject =
                    if (element is JsonObject && element.containsKey("desc")) {
                        element.getValue("desc").jsonObject
                    } else {
                        element.jsonObject
                    }
                WardenJson.decodeFromJsonElement(ModuleDescDto.serializer(), obj).toModel()
            }

    override suspend fun openWebUi(id: String): WardenResult<CommandReport> =
        nativeCall(keys) { key ->
            WebUiAutoOpenGuard.suppressSdkAutoOpen(context) {
                NativeBridge.openSkrootModuleWebUI(key, id)
            }
        }.map(::commandReport)
}

internal fun ModuleDescDto.toModel(): ModuleDescriptor = ModuleDescriptor(
    name = decodeComponent(name),
    version = decodeComponent(ver),
    description = decodeComponent(desc),
    author = decodeComponent(author),
    id = decodeComponent(id32),
    updateJson = decodeComponent(updateJson),
    supportsWebUi = supportsWebUi,
    minSdkVersion = decodeComponent(minSdkVersion),
)

internal fun toModuleState(raw: String): ModuleState = when (raw) {
    "NotRunning" -> ModuleState.NOT_RUNNING
    "Running" -> ModuleState.RUNNING
    "Abnormal" -> ModuleState.ABNORMAL
    "RemovedPendingReboot" -> ModuleState.REMOVED_PENDING_REBOOT
    else -> ModuleState.UNKNOWN
}
