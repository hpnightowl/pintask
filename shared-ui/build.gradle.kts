import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Compose Multiplatform UI shared by the Android, desktop and iOS apps: theme, components, the
// Home/Editor/Share/Settings screens, their ViewModels and navigation. Platform-only work
// (notifications, Storage Access Framework backups, the watch) is injected through AppServices
// or the Settings platformSections slot, so nothing here depends on an Android Context.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "com.hpnightowl.pintask.ui"
        compileSdk {
            version = release(37) {
                minorApiLevel = 1
            }
        }
        minSdk = 24
        // Compose resources (strings, fonts, icons) are packaged as Android assets.
        androidResources { enable = true }
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    jvm("desktop")

    // Built only on macOS hosts; a Windows or Linux build skips these targets.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "PintaskUi"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":shared"))
            api(libs.cmp.runtime)
            api(libs.cmp.foundation)
            api(libs.cmp.ui)
            api(libs.cmp.material3)
            api(libs.cmp.components.resources)
            api(libs.jb.lifecycle.viewmodel.compose)
            api(libs.jb.lifecycle.runtime.compose)
            implementation(libs.jb.navigation.compose)
        }
    }
}

compose.resources {
    // The Android app's own Settings sections reuse the shared icons and strings.
    publicResClass = true
    packageOfResClass = "com.hpnightowl.pintask.ui.resources"
    generateResClass = always
}
