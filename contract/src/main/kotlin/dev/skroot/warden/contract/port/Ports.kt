package dev.skroot.warden.contract.port

import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.BasicTestItem
import dev.skroot.warden.contract.model.BrowserApp
import dev.skroot.warden.contract.model.DisguiseConfig
import dev.skroot.warden.contract.model.DisguiseTarget
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.model.EnvState
import dev.skroot.warden.contract.model.HotloadMethod
import dev.skroot.warden.contract.model.InstallMode
import dev.skroot.warden.contract.model.InstalledModule
import dev.skroot.warden.contract.model.ModuleDescriptor
import dev.skroot.warden.contract.model.SuEntry
import dev.skroot.warden.contract.model.SystemStatus
import dev.skroot.warden.contract.model.UpdateInfo

/** root key 来自 onboarding，core 层在每次调用前获取。 */
fun interface RootKeyProvider {
    fun currentKey(): String?
}

/** 可写的 root key 存储；UI 层只依赖该接口，持久化实现留在 core/app。 */
interface RootKeyStore : RootKeyProvider {
    fun setKey(key: String?)

    fun clearKey()

    /** 观察密钥变化；返回的句柄用于在 ViewModel 清理时注销。 */
    fun observe(observer: (String?) -> Unit): AutoCloseable
}

interface EnvPort {
    suspend fun state(): WardenResult<EnvState>
    suspend fun installedVersion(): WardenResult<String>
    suspend fun testRoot(): WardenResult<String>
    suspend fun channelHealthy(): WardenResult<Boolean>
    suspend fun install(mode: InstallMode, exploit: HotloadMethod): WardenResult<CommandReport>
    suspend fun uninstall(): WardenResult<CommandReport>
    suspend fun restartZygote(): WardenResult<CommandReport>
    suspend fun runRootCommand(command: String): WardenResult<String>
    suspend fun basicTest(item: BasicTestItem): WardenResult<String>
    suspend fun defaultModuleTest(name: String): WardenResult<String>
}

interface SuPort {
    suspend fun list(): WardenResult<List<SuEntry>>
    suspend fun grant(packageName: String): WardenResult<CommandReport>
    suspend fun revoke(packageName: String): WardenResult<CommandReport>
    suspend fun clear(): WardenResult<CommandReport>
}

interface ModulePort {
    suspend fun list(): WardenResult<List<InstalledModule>>
    suspend fun install(zipFilePath: String, devRunOnce: Boolean): WardenResult<CommandReport>
    suspend fun uninstall(id: String): WardenResult<CommandReport>
    suspend fun describe(zipFilePath: String): WardenResult<ModuleDescriptor>
    suspend fun openWebUi(id: String): WardenResult<CommandReport>
}

/** 基于目标应用生成并安装自身的伪装副本。 */
interface DisguisePort {
    suspend fun targets(): WardenResult<List<DisguiseTarget>>
    suspend fun generate(config: DisguiseConfig): WardenResult<String>
    suspend fun install(apkPath: String, packageName: String, launchActivity: String): WardenResult<CommandReport>

    /** 把官方 APK 重新包装成当前伪装副本的包名/图标，并使用副本的稳定密钥签名。 */
    suspend fun prepareUpdate(officialApkPath: String): WardenResult<String>
}

/** 通过 GitHub Release 检查、下载并安装自身更新。 */
interface UpdatePort {
    /** 远端没有比 [currentVersionName] 更新的版本时返回 null。 */
    suspend fun latest(currentVersionName: String): WardenResult<UpdateInfo?>

    suspend fun download(
        info: UpdateInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): WardenResult<String>

    /** 校验包名、版本与签名后提交系统安装；伪装副本会先重新包装。 */
    suspend fun install(apkPath: String): WardenResult<CommandReport>
}

/** WebUI 浏览器选择与打开；固定浏览器缺失时回退系统选择器。 */
interface BrowserPort {
    fun browsers(): WardenResult<List<BrowserApp>>
    fun preferredBrowser(): String?
    fun setPreferredBrowser(packageName: String?)
    fun open(url: String): WardenResult<Unit>
}

interface GuardPort {
    suspend fun bootFailProtectEnabled(): WardenResult<Boolean>
    suspend fun setBootFailProtect(enabled: Boolean): WardenResult<CommandReport>
    suspend fun adbForcedDisabled(): WardenResult<Boolean>
    suspend fun setAdbForcedDisabled(enabled: Boolean): WardenResult<CommandReport>
}

interface LogPort {
    suspend fun enabled(): WardenResult<Boolean>
    suspend fun setEnabled(enabled: Boolean): WardenResult<CommandReport>
    suspend fun read(): WardenResult<String>
    suspend fun clear(): WardenResult<CommandReport>
}

interface DiagnosticsPort {
    suspend fun systemStatus(): WardenResult<SystemStatus>
    suspend fun sdkVersion(): WardenResult<String>
    suspend fun oneplusBypassHealthy(): WardenResult<Boolean>
    suspend fun oneplusBypassWriteStage1(): WardenResult<CommandReport>
}
