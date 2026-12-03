package dev.skroot.warden.contract.model

/** SKRoot 环境状态，由 native 返回的状态串映射而来。 */
enum class EnvState {
    NOT_INSTALLED,
    FAULT,
    RUNNING,
    UNKNOWN,
}

/** 环境安装模式：Boot = 刷 boot 后自启；HotLoad = 本进程内热加载。 */
enum class InstallMode(val sdkValue: String) {
    BOOT("Boot"),
    HOTLOAD("HotLoad"),
}

/** 热加载利用方式，configValue 为 SDK 约定值。 */
enum class HotloadMethod(val configValue: String) {
    NONE(""),
    MAGICA("MAGICA"),
    SHELL("SHELL"),
    CVE_2026_43499("CVE-2026-43499"),
    CVE_2026_43284("CVE-2026-43284"),
    CVE_2026_98260("CVE-2026-98260"),
}

/**
 * 变更类命令的原始回执。SDK 以自然语言返回结果，成功与否按其约定
 * 判断（包含 "OK"）；保留原文供 UI 展示与排障。
 */
data class CommandReport(
    val message: String,
    val succeeded: Boolean,
)

/** 签名主体字段；用于生成伪装 APK 的自签名证书。 */
data class DisguiseCert(
    val cn: String = "Android",
    val o: String = "Google Inc.",
    val ou: String = "Android",
    val l: String = "Mountain View",
    val st: String = "California",
    val c: String = "US",
)

/** 可作为伪装模板的已安装应用。iconPng 只用于 UI 预览。 */
data class DisguiseTarget(
    val packageName: String,
    val label: String,
    val launchActivity: String,
    val versionName: String,
    val versionCode: Long,
    val apkSize: Long,
    val isSystem: Boolean,
    val cert: DisguiseCert,
    val iconPng: ByteArray? = null,
)

/** 生成本身 APK 伪装副本的参数。 */
data class DisguiseConfig(
    val targetPackage: String,
    val packageName: String,
    val appName: String,
    val launchActivity: String,
    val versionName: String?,
    val versionCode: Long?,
    val removeIcon: Boolean,
    val fakeSize: Long?,
    val cert: DisguiseCert,
)

/** GitHub release 中的可更新版本；APK 版本号在下载后由 PackageManager 校验。 */
data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val publishedAt: String,
    val prerelease: Boolean,
    val sha256: String? = null,
)

/** 可处理 http 的已安装浏览器；label 由系统 PackageManager 解析。 */
data class BrowserApp(
    val packageName: String,
    val label: String,
)

/** su 授权列表项。应用名与图标由 UI 层用 PackageManager 补齐。 */
data class SuEntry(
    val packageName: String,
)

/** 模块描述，字段对应 SDK JSON 的 desc 对象（已做 URL 解码）。 */
data class ModuleDescriptor(
    val name: String,
    val version: String,
    val description: String,
    val author: String,
    val id: String,
    val updateJson: String,
    val supportsWebUi: Boolean,
    val minSdkVersion: String,
)

enum class ModuleState {
    NOT_RUNNING,
    RUNNING,
    ABNORMAL,
    REMOVED_PENDING_REBOOT,
    UNKNOWN,
}

data class InstalledModule(
    val descriptor: ModuleDescriptor,
    val state: ModuleState,
)

/** SELinux/Seccomp 取值沿用 SDK 语义：selinux 0 = permissive；seccomp 0/1/2 = off/strict/filter。 */
data class SystemStatus(
    val selinuxMode: Int?,
    val seccompMode: Int?,
    val adbEnabled: Boolean,
)

/** 环境自检项，字符串为 SDK 约定值。 */
enum class BasicTestItem(val sdkValue: String) {
    CHANNEL("Channel"),
    KERNEL_BASE("KernelBase"),
    WRITE_TEST("WriteTest"),
    READ_TRAMPOLINE("ReadTrampoline"),
    WRITE_TRAMPOLINE("WriteTrampoline"),
    PHYS_ADDR_CALC("PhysAddrCalc"),
}
