plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.linux.permissionmanager"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        minSdk = 26
        buildConfigField("String", "VERSION_NAME", "\"4.7.1\"")
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++20"
                abiFilters += "arm64-v8a"
            }
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    externalNativeBuild {
        cmake {
            path = file("../../upstream/Pro(众测开放中)/src/PermissionManager/app/src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    sourceSets {
        getByName("main") {
            java.srcDirs(layout.buildDirectory.dir("generated/upstreamJava").get().asFile)
            res.srcDirs("src/main/res", "../../upstream/Pro(众测开放中)/src/PermissionManager/app/src/main/res")
            manifest.srcFile("src/main/AndroidManifest.xml")
        }
    }

    ndkVersion = "27.3.13750724"
}

// 上游 UI 入口类在 library 中无法编译（switch on R.id 需要 final 常量），
// 且本项目从不引用它们：构建时生成一份排除后的源码副本，不改动 upstream/。
val upstreamJavaSrc = rootProject.layout.projectDirectory
    .dir("upstream/Pro(众测开放中)/src/PermissionManager/app/src/main/java")
val filteredUpstreamJava = layout.buildDirectory.dir("generated/upstreamJava")

val syncUpstreamJava = tasks.register<Sync>("syncUpstreamJava") {
    from(upstreamJavaSrc) {
        exclude(
            "**/MainActivity.java",
            "**/EntryActivity.java",
            "**/fragment/HomeFragment.java",
        )
        // Warden minSdk 26 does not need JAR (v1) signing. The upstream v1 signer
        // fails on some devices; keep v2/v3, which is sufficient for Android 8+.
        filter { line -> line.replace("setV1SigningEnabled(true)", "setV1SigningEnabled(false)") }
    }
    into(filteredUpstreamJava)
}

tasks.withType<JavaCompile>().configureEach {
    dependsOn(syncUpstreamJava)
}

tasks.matching { it.name.contains("Kotlin") }.configureEach {
    dependsOn(syncUpstreamJava)
}

// 这些任务同样读取 generated/upstreamJava，Gradle 9 会校验隐式依赖。
tasks.matching {
    it.name.contains("Annotations") || it.name.contains("LintModel")
}.configureEach {
    dependsOn(syncUpstreamJava)
}

dependencies {
    implementation(project(":platform:apksig"))
    implementation("com.android.tools.smali:smali-dexlib2:3.0.10")
    implementation("androidx.appcompat:appcompat:1.4.1")
    implementation("com.google.android.material:material:1.5.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.3")
}
