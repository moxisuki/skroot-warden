package dev.skroot.warden.ds

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/** miuix 色板之外的语义色；只用于「环境运行中」这类成功状态。 */
@Immutable
data class WardenStatusColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
)

val LocalWardenStatusColors = staticCompositionLocalOf {
    WardenStatusColors(
        success = Color(0xFF36D167),
        successContainer = Color(0xFFDFFAE4),
        onSuccessContainer = Color(0xFF164A29),
    )
}

private fun statusColors(dark: Boolean) = if (dark) {
    WardenStatusColors(
        success = Color(0xFF36D167),
        successContainer = Color(0xFF1A3825),
        onSuccessContainer = Color(0xFFB8E8C5),
    )
} else {
    WardenStatusColors(
        success = Color(0xFF1E9E4B),
        successContainer = Color(0xFFDFFAE4),
        onSuccessContainer = Color(0xFF164A29),
    )
}

/** 应用主题模式；SYSTEM 跟随系统深浅色。 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** 全局主题入口：按 [themeMode] 选择深浅色，miuix 默认色板 + 语义状态色。 */
@Composable
fun WardenTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalWardenStatusColors provides statusColors(dark)) {
        MiuixTheme(
            colors = if (dark) darkColorScheme() else lightColorScheme(),
            content = content,
        )
    }
}
