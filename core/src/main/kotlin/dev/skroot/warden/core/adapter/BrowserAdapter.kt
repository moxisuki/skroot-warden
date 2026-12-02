package dev.skroot.warden.core.adapter

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.BrowserApp
import dev.skroot.warden.contract.port.BrowserPort
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 枚举可处理 http 的浏览器，并保存 WebUI 的固定浏览器偏好。
 * 固定浏览器不可用时自动清空偏好并退回系统选择器。
 */
@Singleton
class BrowserAdapter @Inject constructor(
    @ApplicationContext private val context: Context,
) : BrowserPort {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun browsers(): WardenResult<List<BrowserApp>> = try {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("http://127.0.0.1"))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        val list = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .asSequence()
            .mapNotNull { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { BrowserApp(it.packageName, it.loadLabel(pm).toString()) }
            .sortedBy { it.label.lowercase() }
            .toList()
        WardenResult.Success(list)
    } catch (e: RuntimeException) {
        WardenResult.Failure(WardenError.Native(e.message ?: "无法读取浏览器列表"))
    }

    override fun preferredBrowser(): String? =
        prefs.getString(KEY_PACKAGE, null)?.takeIf { it.isNotBlank() }

    override fun setPreferredBrowser(packageName: String?) {
        prefs.edit().apply {
            if (packageName.isNullOrBlank()) remove(KEY_PACKAGE) else putString(KEY_PACKAGE, packageName)
        }.apply()
    }

    override fun open(url: String): WardenResult<Unit> {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val preferred = preferredBrowser()
        if (preferred != null && canOpen(preferred, view)) {
            val direct = Intent(view).setPackage(preferred)
            try {
                context.startActivity(direct)
                return WardenResult.Success(Unit)
            } catch (_: ActivityNotFoundException) {
                setPreferredBrowser(null)
            } catch (_: SecurityException) {
                setPreferredBrowser(null)
            } catch (_: RuntimeException) {
                setPreferredBrowser(null)
            }
        } else if (preferred != null) {
            setPreferredBrowser(null)
        }

        val chooser = Intent.createChooser(view, "选择浏览器")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(chooser)
            WardenResult.Success(Unit)
        } catch (_: ActivityNotFoundException) {
            WardenResult.Failure(WardenError.Native("未找到可用浏览器"))
        } catch (_: SecurityException) {
            WardenResult.Failure(WardenError.Native("无法启动浏览器"))
        }
    }

    private fun canOpen(packageName: String, view: Intent): Boolean {
        val direct = Intent(view).setPackage(packageName)
        return try {
            context.packageManager.resolveActivity(direct, PackageManager.MATCH_DEFAULT_ONLY) != null
        } catch (_: RuntimeException) {
            false
        }
    }

    private companion object {
        const val PREFS = "webui_browser"
        const val KEY_PACKAGE = "package"
    }
}
