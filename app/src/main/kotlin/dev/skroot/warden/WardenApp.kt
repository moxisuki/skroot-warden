package dev.skroot.warden

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import dev.skroot.warden.feature.home.HomeScreen
import dev.skroot.warden.feature.log.LogScreen
import dev.skroot.warden.feature.module.ModuleScreen
import dev.skroot.warden.feature.settings.SettingsScreen
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.ListView
import top.yukonga.miuix.kmp.icon.extended.Settings

private enum class WardenTab(
    val title: String,
    val icon: ImageVector,
) {
    Home("首页", MiuixIcons.Home),
    Modules("模块", MiuixIcons.GridView),
    Log("日志", MiuixIcons.ListView),
    Settings("设置", MiuixIcons.Settings),
}

/** 应用外壳：顶部标题 + miuix 悬浮底栏，四个页面纯 UI，暂不接入数据。 */
@Composable
fun WardenApp() {
    var tab by rememberSaveable { mutableStateOf(WardenTab.Home) }

    Scaffold(
        topBar = { TopAppBar(title = tab.title) },
        bottomBar = {
            FloatingNavigationBar {
                WardenTab.entries.forEach { item ->
                    FloatingNavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = item.icon,
                        label = item.title,
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (tab) {
                WardenTab.Home -> HomeScreen()
                WardenTab.Modules -> ModuleScreen()
                WardenTab.Log -> LogScreen()
                WardenTab.Settings -> SettingsScreen()
            }
        }
    }
}
