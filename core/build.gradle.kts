plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "dev.skroot.warden.core"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        minSdk = 26
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":contract"))
    implementation(project(":platform:upstream"))
    implementation(libs.kotlinx.coroutines.android)
}
