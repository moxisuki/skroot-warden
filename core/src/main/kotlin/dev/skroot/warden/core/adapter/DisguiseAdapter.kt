package dev.skroot.warden.core.adapter

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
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
                    classRenames = listOf(
                        ApkGenerator.ClassRename(sourceLauncher, config.launchActivity),
                    )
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

                val generated = ApkGenerator.generate(context, options)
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
                val cmd = buildString {
                    append("pm uninstall ").append(shellQuote(packageName)).append(" ; ")
                    append("pm install -i ").append(shellQuote(installer)).append(' ')
                    append(shellQuote(apkPath)).append(" && echo INSTALL_SUCCESS && ")
                    append("am start -n ").append(shellQuote(component))
                }
                val output = NativeBridge.runRootCmd(key, cmd)
                    ?: return@withContext WardenResult.Failure(
                        WardenError.Native("安装命令没有返回结果"),
                    )
                WardenResult.Success(
                    CommandReport(
                        message = output,
                        succeeded = output.contains("INSTALL_SUCCESS"),
                    ),
                )
            } catch (t: Throwable) {
                WardenResult.Failure(WardenError.Native(t.message ?: "安装伪装 APK 失败"))
            }
        }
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
