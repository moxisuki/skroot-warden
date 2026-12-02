package dev.skroot.warden

import android.content.Context
import dev.skroot.warden.ds.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 应用外观偏好。只保存主题模式；读取发生在 Compose 首帧之前，
 * 写入用 apply，主题切换立即反映到 StateFlow。
 */
class ThemeStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(readMode())
    val mode = _mode.asStateFlow()

    fun setMode(mode: ThemeMode) {
        if (_mode.value == mode) return
        _mode.value = mode
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    private fun readMode(): ThemeMode {
        val stored = prefs.getString(KEY_MODE, null) ?: return ThemeMode.SYSTEM
        return ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }

    private companion object {
        const val PREFS = "appearance"
        const val KEY_MODE = "theme_mode"
    }
}
