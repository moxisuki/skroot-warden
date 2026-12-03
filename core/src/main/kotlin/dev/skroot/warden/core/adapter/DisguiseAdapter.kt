package dev.skroot.warden.core.adapter

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Base64
import com.linux.permissionmanager.bridge.NativeBridge
import com.linux.permissionmanager.repack.ApkGenerator
import com.linux.permissionmanager.utils.AppCertUtils
import com.linux.permissionmanager.utils.AppLaunchUtils
import com.linux.permissionmanager.utils.IconResourceUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.model.DisguiseCert
import dev.skroot.warden.contract.model.DisguiseConfig
import dev.skroot.warden.contract.model.DisguiseTarget
import dev.skroot.warden.contract.port.DisguisePort
import dev.skroot.warden.contract.port.RootKeyProvider
import dev.skroot.warden.core.R
import dev.skroot.warden.core.support.WARDEN_LAUNCHER
import dev.skroot.warden.core.support.WARDEN_PACKAGE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 复刻上游“伪装自身”：以 Warden 自己的 APK 为源，改写包名、名称、版本、
 * 启动 Activity、图标与签名主体，生成一个目标应用身份的副本。
 *
 * 与上游保持一致：安装前会执行 `pm uninstall <新包名>`；如果新包名等于
 * 目标应用包名，会替换目标应用。调用方必须先做破坏性确认。
 */
@Singleton
class DisguiseAdapter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keys: RootKeyProvider,
    private val signing: DisguiseSigningStore,
) : DisguisePort {

    override suspend fun targets(): WardenResult<List<DisguiseTarget>> = withContext(Dispatchers.IO) {
        try {
            val pm = context.packageManager
            val collator = Collator.getInstance(Locale.getDefault())
            val targets = pm.getInstalledPackages(0)
                .asSequence()
                .mapNotNull { pkg -> pkg.applicationInfo?.let { it to pkg } }
                .filter { (info, _) -> info.packageName != context.packageName }
                .mapNotNull { (info, pkg) ->
                    val launchActivity = runCatching {
                        pm.getLaunchIntentForPackage(info.packageName)?.component?.className
                    }.getOrNull() ?: return@mapNotNull null
                    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        pkg.longVersionCode
                    } else {
                        @Suppress("DEPRECATION")
                        pkg.versionCode.toLong()
                    }
                    DisguiseTarget(
                        packageName = info.packageName,
                        label = runCatching { info.loadLabel(pm).toString() }
                            .getOrDefault(info.packageName),
                        launchActivity = launchActivity,
                        versionName = pkg.versionName.orEmpty(),
                        versionCode = versionCode,
                        apkSize = runCatching { File(info.sourceDir).length() }.getOrDefault(0L),
                        isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                        cert = runCatching { AppCertUtils.getCertInfo(context, info.packageName) }
                            .getOrNull()
                            ?.toContract()
                            ?: DisguiseCert(),
                        iconPng = runCatching { info.loadIcon(pm).toPng() }.getOrNull(),
                    )
                }
                .sortedWith { a, b -> collator.compare(a.label, b.label) }
                .toList()
            WardenResult.Success(targets)
        } catch (t: Throwable) {
            WardenResult.Failure(WardenError.Native(t.message ?: "无法读取应用列表"))
        }
    }

    override suspend fun generate(config: DisguiseConfig): WardenResult<String> =
        withContext(Dispatchers.IO) {
            try {
                val appInfo = context.applicationInfo
                if (!appInfo.splitSourceDirs.isNullOrEmpty()) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("当前 App 使用 Split APK 安装，base.apk 不完整，无法生成副本"),
                    )
                }
                val sourceFile = File(appInfo.sourceDir)
                if (!sourceFile.isFile) {
                    return@withContext WardenResult.Failure(WardenError.Native("无法读取当前 APK"))
                }
                val sourceLauncher = AppLaunchUtils.getLauncherActivityName(context)
                    ?: return@withContext WardenResult.Failure(
                        WardenError.Native("无法读取当前启动 Activity"),
                    )

                val outputDir = File(context.filesDir, "generated-apks")
                if (!outputDir.isDirectory && !outputDir.mkdirs()) {
                    return@withContext WardenResult.Failure(WardenError.Native("无法创建 APK 输出目录"))
                }
                outputDir.listFiles()?.forEach { it.delete() }
                val outputFile = File(outputDir, "self-clone-${System.currentTimeMillis()}.apk")

                val versionCode = config.versionCode?.takeIf { it > 0 }
                if (versionCode != null && versionCode > Int.MAX_VALUE) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("versionCode 超出 Android 支持范围"),
                    )
                }

                val options = ApkGenerator.GenerateOptions().apply {
                    this.sourceApk = sourceFile
                    this.outputApk = outputFile
                    newPackageName = config.packageName
                    newAppName = config.appName
                    newVersionName = config.versionName?.takeIf { it.isNotBlank() }
                    if (versionCode != null) newVersionCode = versionCode.toInt()
                    if (sourceLauncher != config.launchActivity) {
                        classRenames = listOf(
                            ApkGenerator.ClassRename(sourceLauncher, config.launchActivity),
                        )
                    }
                    removeAppIcon = config.removeIcon
                    certInfo = config.cert.toUpstream()
                    val fakeSize = config.fakeSize
                    if (fakeSize != null && fakeSize > sourceFile.length()) {
                        targetApkSize = fakeSize
                    }
                }

                if (!config.removeIcon) {
                    val iconPaths = ApkGenerator.IconPaths(
                        IconResourceUtils.getResourcePath(
                            context.resources,
                            R.drawable.disguise_icon_legacy,
                        ),
                        IconResourceUtils.getResourcePath(
                            context.resources,
                            R.drawable.disguise_icon_foreground,
                        ),
                        IconResourceUtils.getResourcePath(
                            context.resources,
                            R.drawable.disguise_icon_background,
                        ),
                    )
                    listOf(
                        iconPaths.legacyPng,
                        iconPaths.foregroundPng,
                        iconPaths.backgroundPng,
                    ).forEach { path ->
                        if (!IconResourceUtils.isInApk(sourceFile.absolutePath, path)) {
                            return@withContext WardenResult.Failure(
                                WardenError.Native("当前 APK 缺少图标资源: $path"),
                            )
                        }
                    }
                    options.iconPaths = iconPaths
                    options.customIcon = context.packageManager
                        .getApplicationIcon(config.targetPackage)
                }

                val identity = when (val loaded = signing.loadOrCreate(config.cert)) {
                    is WardenResult.Success -> loaded.value
                    is WardenResult.Failure -> return@withContext loaded
                }
                val generated = ApkGenerator.generate(context, options)
                val signed = File(outputDir, "signed-${System.currentTimeMillis()}.apk")
                try {
                    DisguiseApkSigner.sign(generated, signed, identity)
                    replaceFile(signed, generated)
                } finally {
                    signed.delete()
                }
                WardenResult.Success(generated.absolutePath)
            } catch (t: Throwable) {
                WardenResult.Failure(WardenError.Native(t.message ?: "生成伪装 APK 失败"))
            }
        }

    override suspend fun install(
        apkPath: String,
        packageName: String,
        launchActivity: String,
    ): WardenResult<CommandReport> {
        val key = keys.currentKey()?.takeIf { it.isNotEmpty() }
            ?: return WardenResult.Failure(WardenError.MissingKey)
        val identity = when (val loaded = signing.loadOrCreate(DisguiseCert())) {
            is WardenResult.Success -> loaded.value
            is WardenResult.Failure -> return loaded
        }
        val keyBase64 = Base64.encodeToString(identity.encode(), Base64.NO_WRAP)
        return withContext(Dispatchers.IO) {
            try {
                if (packageName == context.packageName) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("不能用伪装副本覆盖当前应用"),
                    )
                }
                val pm = context.packageManager
                val existing = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull()
                if (existing != null && (existing.flags and ApplicationInfo.FLAG_SYSTEM) != 0) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("目标包名是系统应用，无法覆盖安装"),
                    )
                }
                val installer = runCatching { pm.getInstallerPackageName(packageName) }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "com.android.vending"
                val component = "$packageName/$launchActivity"
                val dataDir = "/data/data/$packageName"
                val filesDir = "$dataDir/files"
                val cmd = buildString {
                    append("pm uninstall ").append(shellQuote(packageName)).append(" ; ")
                    append("pm install -i ").append(shellQuote(installer)).append(' ')
                    append(shellQuote(apkPath)).append(" && echo INSTALL_SUCCESS && { ")
                    append("uid=$(cmd package list packages -U ").append(shellQuote(packageName))
                    append(" 2>/dev/null | grep -o 'uid:[0-9]*' | cut -d: -f2 | head -n1); ")
                    append("[ -z \"\$uid\" ] && uid=$(pm list packages -U ").append(shellQuote(packageName))
                    append(" 2>/dev/null | grep -o 'uid:[0-9]*' | cut -d: -f2 | head -n1); ")
                    append("[ -z \"\$uid\" ] && uid=$(stat -c %u ").append(shellQuote(dataDir)).append("); ")
                    append("mkdir -p ").append(shellQuote(filesDir)).append("; ")
                    append("echo ").append(shellQuote(keyBase64)).append(" | base64 -d > ")
                    append(shellQuote("$filesDir/update-signing.bin")).append("; ")
                    append("[ -n \"\$uid\" ] && chown \"\$uid:\$uid\" ").append(shellQuote(filesDir))
                    append(' ').append(shellQuote("$filesDir/update-signing.bin")).append("; ")
                    append("chmod 700 ").append(shellQuote(filesDir)).append("; ")
                    append("chmod 600 ").append(shellQuote("$filesDir/update-signing.bin")).append("; ")
                    append("echo UPDATE_KEY_WRITTEN; } ; ")
                    append("am start -n ").append(shellQuote(component))
                }
                val output = NativeBridge.runRootCmd(key, cmd)
                    ?: return@withContext WardenResult.Failure(
                        WardenError.Native("安装命令没有返回结果"),
                    )
                val installed = output.contains("INSTALL_SUCCESS")
                val keyWritten = output.contains("UPDATE_KEY_WRITTEN")
                WardenResult.Success(
                    CommandReport(
                        message = if (installed && !keyWritten) {
                            "$output\n警告：更新签名写入失败，此副本后续无法原地更新"
                        } else {
                            output
                        },
                        succeeded = installed,
                    ),
                )
            } catch (t: Throwable) {
                WardenResult.Failure(WardenError.Native(t.message ?: "安装伪装 APK 失败"))
            }
        }
    }

    override suspend fun prepareUpdate(officialApkPath: String): WardenResult<String> =
        withContext(Dispatchers.IO) {
            if (context.packageName == WARDEN_PACKAGE) {
                return@withContext WardenResult.Failure(
                    WardenError.Native("正式版无需伪装更新"),
                )
            }
            try {
                val source = File(officialApkPath)
                if (!source.isFile) {
                    return@withContext WardenResult.Failure(WardenError.Native("官方 APK 不存在"))
                }
                val archive = archiveInfo(source)
                    ?: return@withContext WardenResult.Failure(
                        WardenError.Native("无法读取官方 APK"),
                    )
                if (archive.packageName != WARDEN_PACKAGE) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("更新包不是 SKRoot Warden"),
                    )
                }
                val currentInfo = runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0)
                }.getOrNull()
                val currentCode = currentInfo?.let(::archiveVersionCode) ?: 0L
                if (currentCode >= Int.MAX_VALUE) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("当前版本代码已到上限，无法伪装更新"),
                    )
                }
                val nextVersionCode = (currentCode + 1L).coerceAtLeast(1L)
                val currentVersionName = currentInfo?.versionName?.takeIf { it.isNotBlank() }
                val currentApkSize = runCatching {
                    File(context.applicationInfo.sourceDir).length()
                }.getOrDefault(0L)
                val identity = when (val loaded = signing.load()) {
                    is WardenResult.Success -> loaded.value
                    is WardenResult.Failure -> return@withContext loaded
                }
                val pm = context.packageManager
                val currentLabel = runCatching {
                    context.applicationInfo.loadLabel(pm).toString()
                }.getOrDefault(context.packageName)
                val currentLauncher = AppLaunchUtils.getLauncherActivityName(context)
                    ?: return@withContext WardenResult.Failure(
                        WardenError.Native("无法读取当前副本启动 Activity"),
                    )
                val currentCert = runCatching {
                    AppCertUtils.getCertInfo(context, context.packageName)
                }.getOrNull()?.toContract() ?: DisguiseCert()

                val outputDir = File(context.cacheDir, "disguise-updates").apply { mkdirs() }
                outputDir.listFiles()?.forEach { it.delete() }
                val output = File(outputDir, "update-${System.currentTimeMillis()}.apk")
                val options = ApkGenerator.GenerateOptions().apply {
                    sourceApk = source
                    outputApk = output
                    newPackageName = context.packageName
                    newAppName = currentLabel
                    // 保持伪装目标应用的版本身份；只在 versionCode 上递增以允许原地更新。
                    newVersionName = currentVersionName
                        ?: archive.versionName?.takeIf { it.isNotBlank() }
                    newVersionCode = nextVersionCode.toInt()
                    if (currentApkSize > source.length()) {
                        targetApkSize = currentApkSize
                    }
                    if (currentLauncher != WARDEN_LAUNCHER) {
                        classRenames = listOf(
                            ApkGenerator.ClassRename(WARDEN_LAUNCHER, currentLauncher),
                        )
                    }
                    removeAppIcon = context.applicationInfo.icon == 0
                    certInfo = currentCert.toUpstream()
                }

                if (!options.removeAppIcon) {
                    val iconPaths = ApkGenerator.IconPaths(
                        IconResourceUtils.getResourcePath(
                            context.resources,
                            R.drawable.disguise_icon_legacy,
                        ),
                        IconResourceUtils.getResourcePath(
                            context.resources,
                            R.drawable.disguise_icon_foreground,
                        ),
                        IconResourceUtils.getResourcePath(
                            context.resources,
                            R.drawable.disguise_icon_background,
                        ),
                    )
                    listOf(
                        iconPaths.legacyPng,
                        iconPaths.foregroundPng,
                        iconPaths.backgroundPng,
                    ).forEach { path ->
                        if (!IconResourceUtils.isInApk(source.absolutePath, path)) {
                            return@withContext WardenResult.Failure(
                                WardenError.Native("官方 APK 缺少图标资源: $path"),
                            )
                        }
                    }
                    options.iconPaths = iconPaths
                    options.customIcon = pm.getApplicationIcon(context.packageName)
                }

                val generated = ApkGenerator.generate(context, options)
                val signed = File(outputDir, "signed-${System.currentTimeMillis()}.apk")
                try {
                    DisguiseApkSigner.sign(generated, signed, identity)
                    replaceFile(signed, generated)
                } finally {
                    signed.delete()
                }
                WardenResult.Success(generated.absolutePath)
            } catch (t: Throwable) {
                WardenResult.Failure(WardenError.Native(t.message ?: "伪装更新准备失败"))
            }
        }

    private fun archiveInfo(file: File): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                android.content.pm.PackageManager.PackageInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }
    }.getOrNull()

    private fun archiveVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
}

private fun replaceFile(source: File, target: File) {
    if (target.exists() && !target.delete()) {
        throw IOException("无法替换旧 APK: $target")
    }
    if (!source.renameTo(target)) {
        source.copyTo(target, overwrite = true)
        source.delete()
    }
}

private fun shellQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

private fun AppCertUtils.CertInfo.toContract(): DisguiseCert = DisguiseCert(
    cn = certCN.orEmpty(),
    o = certO.orEmpty(),
    ou = certOU.orEmpty(),
    l = certL.orEmpty(),
    st = certST.orEmpty(),
    c = certC.orEmpty(),
)

private fun DisguiseCert.toUpstream(): AppCertUtils.CertInfo = AppCertUtils.CertInfo().apply {
    certCN = cn
    certO = o
    certOU = ou
    certL = l
    certST = st
    certC = c
}

private fun Drawable.toPng(size: Int = 96): ByteArray? {
    if (size <= 0) return null
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    return try {
        val canvas = Canvas(bitmap)
        setBounds(0, 0, size, size)
        draw(canvas)
        ByteArrayOutputStream().use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) null else out.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}
