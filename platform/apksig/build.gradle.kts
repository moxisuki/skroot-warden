plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.muntashirakon.apksig"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    sourceSets {
        getByName("main") {
            java.srcDir("../../upstream/Pro(众测开放中)/src/PermissionManager/apksig-local/src/main/java")
            manifest.srcFile("src/main/AndroidManifest.xml")
        }
    }
}
