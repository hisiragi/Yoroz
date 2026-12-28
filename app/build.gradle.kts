import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

android {
    namespace = "com.yoroz.agent"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.yoroz.agent"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: ""
                keyPassword = System.getenv("KEY_PASSWORD") ?: ""
            } else {
                val debugSigning = signingConfigs.getByName("debug")
                storeFile = debugSigning.storeFile
                storePassword = debugSigning.storePassword
                keyAlias = debugSigning.keyAlias
                keyPassword = debugSigning.keyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

val apkExportDir = rootProject.layout.projectDirectory.dir("APK")

val exportReleaseApk by tasks.registering {
    group = "distribution"
    description = "Exports the latest release APK into the root APK/ folder with versioned and latest filenames."
    doLast {
        val versionName = android.defaultConfig.versionName ?: "1.0.0"
        val outDir = apkExportDir.asFile.apply { mkdirs() }
        val releaseDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile
        val sourceApk = releaseDir.listFiles()
            ?.firstOrNull { it.extension == "apk" }
            ?: error("Release APK not found in ${releaseDir.absolutePath}")

        // Remove older versioned APKs so APK/ always reflects the latest build
        outDir.listFiles()
            ?.filter { it.extension == "apk" }
            ?.forEach { it.delete() }

        val versionedApk = outDir.resolve("Yoroz-v$versionName.apk")
        val latestApk = outDir.resolve("Yoroz-latest.apk")
        sourceApk.copyTo(versionedApk, overwrite = true)
        sourceApk.copyTo(latestApk, overwrite = true)

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(versionedApk.readBytes())
            .joinToString("") { "%02x".format(it) }
        outDir.resolve("SHA256SUMS.txt").writeText(
            "$digest  ${versionedApk.name}\n$digest  ${latestApk.name}\n"
        )
        logger.lifecycle("Exported release APK to ${versionedApk.absolutePath} and ${latestApk.absolutePath}")
    }
}

val exportDebugApk by tasks.registering {
    group = "distribution"
    description = "Exports the latest debug APK into the root APK/ folder."
    doLast {
        val versionName = android.defaultConfig.versionName ?: "1.0.0"
        val outDir = apkExportDir.asFile.apply { mkdirs() }
        val debugApk = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk").get().asFile
        require(debugApk.exists()) { "Debug APK not found at ${debugApk.absolutePath}" }
        val target = outDir.resolve("Yoroz-v$versionName-debug.apk")
        debugApk.copyTo(target, overwrite = true)
        logger.lifecycle("Exported debug APK to ${target.absolutePath}")
    }
}

tasks.configureEach {
    if (name == "assembleRelease") {
        finalizedBy(exportReleaseApk)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.layout)
    implementation(libs.androidx.compose.material3.adaptive.navigation)

    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.biometric)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.client.websockets)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
