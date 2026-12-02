package dev.skroot.warden.feature.su

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import javax.inject.Inject

/**
 * 应用列表来源，做法与上游一致：PackageManager.getInstalledPackages(0)，
 * 再用 ApplicationInfo 的 loadLabel/loadIcon 补全名称与图标。
 * 这里多做了两件事：按 packageName 建索引避免上游的 O(n*m) 查找，
 * 以及把图标统一缩放到 96px，避免把原图整块留在内存里。
 */
class AppCatalog @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /** 选择器列表：排除自身，按系统/第三方标记，按当前语言排序。 */
    suspend fun installedApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val self = context.packageName
        val collator = Collator.getInstance(Locale.getDefault())

        pm.getInstalledPackages(0)
            .asSequence()
            .mapNotNull { it.applicationInfo }
            .filter { it.packageName != self }
            .map { info ->
                InstalledApp(
                    packageName = info.packageName,
                    label = info.readLabel(pm),
                    icon = info.readIcon(pm),
                    isSystem = info.isSystemApp,
                )
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
            .toList()
    }

    /** 授权列表补全：一次 getInstalledPackages 建索引，未安装的条目保留包名。 */
    suspend fun resolve(packageNames: List<String>): List<AuthorizedApp> = withContext(Dispatchers.IO) {
        if (packageNames.isEmpty()) return@withContext emptyList()
        val pm = context.packageManager
        val collator = Collator.getInstance(Locale.getDefault())
        val index = pm.getInstalledPackages(0)
            .asSequence()
            .mapNotNull { it.applicationInfo }
            .associateBy { it.packageName }

        packageNames
            .map { packageName ->
                val info = index[packageName]
                AuthorizedApp(
                    packageName = packageName,
                    label = info?.readLabel(pm) ?: packageName,
                    icon = info?.readIcon(pm),
                )
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }
}

internal val ApplicationInfo.isSystemApp: Boolean
    get() = (flags and ApplicationInfo.FLAG_SYSTEM) != 0

internal fun ApplicationInfo.readLabel(pm: PackageManager): String =
    runCatching { loadLabel(pm).toString() }.getOrDefault(packageName)

internal fun ApplicationInfo.readIcon(pm: PackageManager): ImageBitmap? =
    runCatching { loadIcon(pm).toSquareImageBitmap() }.getOrNull()

private const val ICON_SIZE = 96

/** 任意 Drawable（含 AdaptiveIconDrawable/BitmapDrawable）统一栅格化为方形图标。 */
private fun Drawable.toSquareImageBitmap(): ImageBitmap {
    val bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, ICON_SIZE, ICON_SIZE)
    draw(canvas)
    return bitmap.asImageBitmap()
}
