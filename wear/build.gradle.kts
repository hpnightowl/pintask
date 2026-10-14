plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.hpnightowl.pintask.wear"
    compileSdk = 37

    defaultConfig {
        // Must match :app exactly. The Wear Data Layer only delivers between a phone app and a
        // watch app sharing an application id, so this and the debug suffix below have to stay
        // in lockstep with app/build.gradle.kts.
        applicationId = "com.hpnightowl.pintask"
        minSdk = 26
        targetSdk = 37
        // Must stay above :app's code — Play requires the Wear artifact to be higher.
        versionCode = 12
        versionName = "1.0.1"
    }

    // signingConfigs for release come from the root build.gradle.kts, which applies one config
    // to every application module. :app and :wear signed with different certificates is the
    // other half of what silently breaks the Data Layer.

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            // Matches :app, so a debug phone build pairs with a debug watch build.
            applicationIdSuffix = ".debug"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(libs.wear.compose.material)
    implementation(libs.wear.compose.foundation)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // Were previously transitive via wear-compose-navigation; declared explicitly now that the
    // watch is a single screen and needs no navigation graph.
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
