package dev.skroot.warden.nav

import kotlinx.serialization.Serializable

/** 类型安全路由定义；feature 模块之间不直接依赖，只共享路由。 */
sealed interface AppRoute

@Serializable
data object Onboarding : AppRoute

@Serializable
data object Home : AppRoute

@Serializable
data object SuAuth : AppRoute

@Serializable
data object Modules : AppRoute

@Serializable
data object Log : AppRoute

@Serializable
data object Settings : AppRoute
