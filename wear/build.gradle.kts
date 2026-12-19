plugins {
    id("build-logic.android.application")
    id("build-logic.android.compose")
}

// 实验性手表端独立签名：与手机端签名隔离，密钥只通过 GitHub Secrets / Gradle 属性注入
val wearKeystorePath = project.findProperty("WEAR_KEYSTORE_FILE") as String?
val wearKeystorePassword = project.findProperty("WEAR_KEYSTORE_PASSWORD") as String?
val wearKeyAlias = project.findProperty("WEAR_KEY_ALIAS") as String?
val wearKeyPassword = project.findProperty("WEAR_KEY_PASSWORD") as String?
val wearKeystoreFile = wearKeystorePath?.let { project.file(it) }
val wearSigningReady = wearKeystoreFile?.exists() == true &&
    !wearKeystorePassword.isNullOrBlank() &&
    !wearKeyAlias.isNullOrBlank() &&
    !wearKeyPassword.isNullOrBlank()
val allowUnsignedWearRelease =
    (project.findProperty("allowUnsignedRelease") as String?)?.toBoolean() == true

android {
    namespace = "moe.ouom.neriplayer.wear"

    defaultConfig {
        applicationId = "moe.ouom.neriplayer.wear"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            // 手表真机只需要 32/64 位 ARM，x86_64 用于云端模拟器冒烟
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            if (wearSigningReady) {
                storeFile = wearKeystoreFile
                storePassword = wearKeystorePassword.orEmpty()
                keyAlias = wearKeyAlias
                keyPassword = wearKeyPassword.orEmpty()
            }
        }
    }

    buildTypes {
        debug {
            // 与正式实验版共存：debug 使用独立包名，避免覆盖安装冲突
            applicationIdSuffix = ".debug"
        }
        release {
            // 第一阶段实验版不开启 R8，避免反射较多的播放/音源模块被错误裁剪
            isMinifyEnabled = false
            isShrinkResources = false
            if (wearSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

gradle.taskGraph.whenReady {
    val releasePackagingRequested = allTasks.any { task ->
        task.project == project &&
            task.name.contains("Release") &&
            listOf("assemble", "bundle", "package", "sign").any(task.name::startsWith)
    }
    if (releasePackagingRequested && !allowUnsignedWearRelease && !wearSigningReady) {
        val missing = buildList {
            if (wearKeystoreFile?.exists() != true) add("WEAR_KEYSTORE_FILE=$wearKeystorePath")
            if (wearKeystorePassword.isNullOrBlank()) add("WEAR_KEYSTORE_PASSWORD")
            if (wearKeyAlias.isNullOrBlank()) add("WEAR_KEY_ALIAS")
            if (wearKeyPassword.isNullOrBlank()) add("WEAR_KEY_PASSWORD")
        }.joinToString()
        throw GradleException(
            "Wear release signing material is required. Missing: $missing. " +
                "Pass -PWEAR_KEYSTORE_FILE, -PWEAR_KEYSTORE_PASSWORD, -PWEAR_KEY_ALIAS and " +
                "-PWEAR_KEY_PASSWORD or use -PallowUnsignedRelease=true for unsigned validation builds."
        )
    }
}

dependencies {
    // 复用上游业务模块，不依赖 :app 手机端入口
    implementation(project(":common"))
    implementation(project(":model"))
    implementation(project(":network"))
    implementation(project(":database"))
    implementation(project(":platform"))
    implementation(project(":local"))
    implementation(project(":lyrics"))
    implementation(project(":sync"))
    implementation(project(":listentogether"))
    implementation(project(":playback:logic"))
    implementation(project(":playback:runtime"))
    implementation(project(":ksp-annotations"))

    // 与 :app 一致：FFmpeg 解码器以预编译 AAR 形式由应用模块打包
    implementation(files(rootProject.file("app/libs/lib-decoder-ffmpeg-media3-1.8.0-ffmpeg-6.0-api28-common-release.aar")))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.annotation)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material.icons.core)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.foundation.layout)

    // Wear Compose Material 3 与配套基础/导航库（稳定版 1.7.2）
    implementation(libs.wear.compose.material3)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.compose.navigation)

    implementation(libs.coil.compose)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
