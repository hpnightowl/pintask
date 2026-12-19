import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// The desktop app: a window around the shared UI. Data lives in a DataStore file in the
// user's app-data folder; there are no notifications or watch on desktop, so those hooks are
// no-ops.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvm()

    sourceSets {
        jvmMain.dependencies {
            implementation(project(":shared-ui"))
            implementation(compose.desktop.currentOs)
            // Supplies Dispatchers.Main, which viewModelScope runs on.
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.hpnightowl.pintask.desktop.MainKt"
        // `./gradlew :desktopApp:run -Ppintask.dataDir=<dir>` keeps a test profile apart from real data.
        providers.gradleProperty("pintask.dataDir").orNull?.let { jvmArgs("-Dpintask.dataDir=$it") }

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "pintask"
            packageVersion = "1.3.0"
            description = "Pinned task lists"
            vendor = "hpnightowl"
        }
    }
}
