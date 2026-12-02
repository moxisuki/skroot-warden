package dev.skroot.warden

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.skroot.warden.ds.ThemeMode
import dev.skroot.warden.feature.home.HomeScreen
import dev.skroot.warden.feature.module.ModuleScreen
import dev.skroot.warden.feature.settings.AboutScreen
import dev.skroot.warden.feature.settings.DisguiseScreen
import dev.skroot.warden.feature.settings.LogScreen
import dev.skroot.warden.feature.settings.SettingsScreen
import dev.skroot.warden.feature.settings.ThemeScreen
import dev.skroot.warden.feature.su.SuScreen
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Lock
import top.yukonga.miuix.kmp.icon.extended.Settings

private object Routes {
    const val HOME = "home"
    const val SU = "su"
    const val MODULES = "modules"
    const val SETTINGS = "settings"
    const val LOG = "log"
    const val THEME = "settings/theme"
    const val ABOUT = "settings/about"
    const val DISGUISE = "settings/disguise"
}

private val SECONDARY_TITLES = mapOf(
    Routes.LOG to "日志",
    Routes.THEME to "主题",
    Routes.ABOUT to "关于",
    Routes.DISGUISE to "伪装自身",
)

private enum class WardenTab(
    val route: String,
    val title: String,
    val icon: ImageVector,
) {
    Home(Routes.HOME, "首页", MiuixIcons.Home),
    Su(Routes.SU, "授权", MiuixIcons.Lock),
    Modules(Routes.MODULES, "模块", MiuixIcons.GridView),
    Settings(Routes.SETTINGS, "设置", MiuixIcons.Settings),
}

/** 应用外壳：可收起的大标题 + miuix 悬浮底栏，设置页内有主题/关于/日志二级页。 */
@Composable
fun WardenApp(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route ?: Routes.HOME
    val secondaryTitle = SECONDARY_TITLES[route]
    val currentTab = if (secondaryTitle != null) {
        WardenTab.Settings
    } else {
        WardenTab.entries.firstOrNull { it.route == route } ?: WardenTab.Home
    }

    val homeBarState = rememberTopAppBarState()
    val suBarState = rememberTopAppBarState()
    val moduleBarState = rememberTopAppBarState()
    val settingsBarState = rememberTopAppBarState()
    val currentBarState = when (currentTab) {
        WardenTab.Home -> homeBarState
        WardenTab.Su -> suBarState
        WardenTab.Modules -> moduleBarState
        WardenTab.Settings -> settingsBarState
    }
    val scrollBehavior = MiuixScrollBehavior(state = currentBarState)

    Scaffold(
        topBar = {
            TopAppBar(
                title = secondaryTitle ?: currentTab.title,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (secondaryTitle != null) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = MiuixIcons.ChevronBackward,
                                contentDescription = "返回",
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            FloatingNavigationBar {
                WardenTab.entries.forEach { item ->
                    FloatingNavigationBarItem(
                        selected = currentTab == item,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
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
                .padding(padding)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(Routes.HOME) { HomeScreen() }
                composable(Routes.SU) { SuScreen() }
                composable(Routes.MODULES) { ModuleScreen() }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        themeMode = themeMode,
                        onOpenTheme = { navController.navigate(Routes.THEME) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        onOpenLog = { navController.navigate(Routes.LOG) },
                        onOpenDisguise = { navController.navigate(Routes.DISGUISE) },
                    )
                }
                composable(Routes.THEME) {
                    ThemeScreen(
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                    )
                }
                composable(Routes.ABOUT) { AboutScreen() }
                composable(Routes.DISGUISE) { DisguiseScreen() }
                composable(Routes.LOG) { LogScreen() }
            }
        }
    }
}
