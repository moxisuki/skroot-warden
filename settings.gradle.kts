@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "skroot-warden"

include(":app")
include(":contract")
include(":core")
include(":designsystem")
include(":navigation")

include(":feature:onboarding")
include(":feature:home")
include(":feature:su")
include(":feature:module")
include(":feature:log")
include(":feature:settings")

// 上游 vendoring 完成后启用（需要 upstream/ 子树与 platform 模块构建文件）
// include(":platform:upstream")
// include(":platform:apksig")
