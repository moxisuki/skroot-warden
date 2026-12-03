package dev.skroot.warden.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.model.UpdateInfo
import dev.skroot.warden.contract.port.DisguisePort
import dev.skroot.warden.contract.port.UpdatePort
import dev.skroot.warden.core.support.WARDEN_PACKAGE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateAdapter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val disguise: DisguisePort,
) : UpdatePort {

    override suspend fun latest(currentVersionName: String): WardenResult<UpdateInfo?> =
        withContext(Dispatchers.IO) {
            try {
                val info = GitHubReleaseClient.fetchLatest()
                WardenResult.Success(
                    info?.takeIf { isNewerVersion(it.versionName, currentVersionName) },
                )
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                WardenResult.Failure(WardenError.Native(t.message ?: "检查更新失败"))
            }
        }

    override suspend fun download(
        info: UpdateInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): WardenResult<String> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "warden-${safeName(info.versionName)}.apk")
        val part = File(dir, "${target.name}.part")
        try {
            val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SKRoot-Warden-Updater")
            }
            try {
                val status = connection.responseCode
                if (status !in 200..299) throw IOException("下载失败：HTTP $status")
                val total = connection.contentLengthLong.takeIf { it > 0 }
                    ?: info.apkSize.takeIf { it > 0 }
                    ?: 0L
                var downloaded = 0L
                connection.inputStream.use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var read: Int
                        while (input.read(buffer).also { read = it } >= 0) {
                            if (read == 0) continue
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
                if (!info.sha256.isNullOrBlank()) {
                    val actual = sha256(part)
                    if (!actual.equals(info.sha256, ignoreCase = true)) {
                        throw IOException("APK 校验失败：SHA-256 不匹配")
                    }
                }
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                onProgress(target.length(), total.takeIf { it > 0 } ?: target.length())
                WardenResult.Success(target.absolutePath)
            } finally {
                connection.disconnect()
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            part.delete()
            target.delete()
            WardenResult.Failure(WardenError.Native(t.message ?: "下载更新失败"))
        }
    }

    override suspend fun install(apkPath: String): WardenResult<CommandReport> =
        withContext(Dispatchers.IO) {
            try {
                val packageFile = File(apkPath)
                if (!packageFile.isFile) {
                    return@withContext WardenResult.Failure(WardenError.Native("更新 APK 不存在"))
                }

                val installPath = if (context.packageName != WARDEN_PACKAGE) {
                    when (val prepared = disguise.prepareUpdate(packageFile.absolutePath)) {
                        is WardenResult.Success -> prepared.value
                        is WardenResult.Failure -> return@withContext prepared
                    }
                } else {
                    packageFile.absolutePath
                }

                val file = File(installPath)
                val currentInfo = currentPackageInfo()
                    ?: return@withContext WardenResult.Failure(
                        WardenError.Native("无法读取当前应用信息"),
                    )
                val currentCode = versionCode(currentInfo)
                val archive = archiveInfo(file)
                    ?: return@withContext WardenResult.Failure(
                        WardenError.Native("无法读取更新 APK"),
                    )
                if (archive.packageName != context.packageName) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native(
                            "更新包名不匹配：${archive.packageName} != ${context.packageName}",
                        ),
                    )
                }
                if (versionCode(archive) <= currentCode) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("更新版本不高于当前版本"),
                    )
                }
                val currentCert = certificateSha256(currentInfo)
                val archiveCert = certificateSha256(archive)
                if (currentCert == null || archiveCert == null ||
                    !currentCert.equals(archiveCert, ignoreCase = true)
                ) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("更新 APK 签名与当前应用不一致"),
                    )
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    return@withContext WardenResult.Failure(
                        WardenError.Native("请先允许安装未知应用，再重试"),
                    )
                }

                installPackage(file)
                WardenResult.Success(
                    CommandReport(
                        message = "更新已提交系统安装",
                        succeeded = true,
                    ),
                )
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                WardenResult.Failure(WardenError.Native(t.message ?: "提交更新失败"))
            }
        }

    private fun installPackage(file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL,
        ).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
        }
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            session.openWrite("base.apk", 0L, file.length()).use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
                session.fsync(output)
            }
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pending = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            session.commit(pending.intentSender)
        } catch (t: Throwable) {
            runCatching { session.abandon() }
            throw t
        } finally {
            session.close()
        }
    }

    private fun currentPackageInfo(): PackageInfo? = runCatching {
        val flags = signatureFlags()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, flags)
        }
    }.getOrNull()

    private fun archiveInfo(file: File): PackageInfo? = runCatching {
        val flags = signatureFlags()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
        }
    }.getOrNull()

    private fun signatureFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun certificateSha256(info: PackageInfo): String? {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        val bytes = signatures?.firstOrNull()?.toByteArray() ?: return null
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var read: Int
            while (input.read(buffer).also { read = it } >= 0) {
                if (read > 0) digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun safeName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64).ifBlank { "update" }

    private companion object {
        const val DEFAULT_BUFFER_SIZE = 16 * 1024
    }
}
