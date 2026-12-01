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

include(":platform:upstream")
include(":platform:apksig")
