import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val versionProps = Properties().apply {
    val versionFile = file("version.properties")
    check(versionFile.isFile) { "Missing app/version.properties" }
    versionFile.inputStream().use { load(it) }
}
val appVersionName = versionProps.getProperty("VERSION_NAME")
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: error("VERSION_NAME is missing in app/version.properties")
val appVersionCode = versionProps.getProperty("VERSION_CODE")
    ?.trim()
    ?.toIntOrNull()
    ?: error("VERSION_CODE is missing or invalid in app/version.properties")
require(appVersionCode > 0) { "VERSION_CODE must be positive" }
require(Regex("""^\d+\.\d+\.\d+(?:-(?:beta|rc)\.\d+)?$""").matches(appVersionName)) {
    "VERSION_NAME must be X.Y.Z, X.Y.Z-beta.N, or X.Y.Z-rc.N: $appVersionName"
}

val signingProps = Properties().apply {
    val signingFile = rootProject.file("keystore.properties")
    if (signingFile.isFile) {
        signingFile.inputStream().use { load(it) }
    }
}

fun signingValue(property: String, env: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: signingProps.getProperty(property)?.takeIf { it.isNotBlank() }

val releaseStorePath = signingValue("storeFile", "ANDROID_KEYSTORE_PATH")
val releaseStorePassword = signingValue("storePassword", "ANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "ANDROID_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "ANDROID_KEY_PASSWORD")
    ?: releaseStorePassword
val releaseStoreFile = releaseStorePath?.let { rootProject.file(it) }

android {
    namespace = "dev.skroot.warden"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        applicationId = "dev.skroot.warden"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "WARDEN_VERSION_NAME", "\"$appVersionName\"")
    }

    buildFeatures {
        compose = true
        // 伪装副本的 PackageManager versionName 是目标应用版本；自更新必须读取
        // Warden 自己的构建版本，因此显式生成 BuildConfig。
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            if (releaseStoreFile?.isFile == true &&
                releaseStorePassword != null &&
                releaseKeyAlias != null &&
                releaseKeyPassword != null
            ) {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            ndk {
                // Do not package the upstream library's debug sections.
                debugSymbolLevel = "none"
            }
            signingConfigs.findByName("release")
                ?.takeIf { it.storeFile?.isFile == true }
                ?.let { signingConfig = it }
        }
    }

    packaging {
        // Compress native libraries in the APK; the installer extracts them.
        jniLibs.useLegacyPackaging = true
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // 只保留 arm64；Compose 的 graphics-path 自带 x86/x86_64，会让安装器把 primaryCpuAbi 选成 x86_64，
        // 从而找不到 SKRoot 的 arm64 native 库。
        jniLibs.excludes += listOf("lib/x86/**", "lib/x86_64/**")
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":contract"))
    implementation(project(":core"))
    implementation(project(":designsystem"))
    implementation(project(":navigation"))
    implementation(project(":feature:onboarding"))
    implementation(project(":feature:home"))
    implementation(project(":feature:su"))
    implementation(project(":feature:module"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
