// Top-level build file where you can add configuration options common to all sub-projects/modules.
import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

plugins {
    // No kotlin-android plugin: AGP 9 applies Kotlin support itself.
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.spotless)
}

val keystoreProperties = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

subprojects {
    plugins.withId("com.android.application") {
        if (!keystoreProperties.containsKey("storeFile")) return@withId
        extensions.configure<ApplicationExtension> {
            signingConfigs.create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
            buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
        }
    }
}

// Formatting is enforced, not agreed by convention: `./gradlew spotlessCheck` gates CI and
// `./gradlew spotlessApply` fixes everything it can. ktlint reads .editorconfig, so the IDE and
// the build agree on one style.
// Kept in sync with .editorconfig, which is what the IDE reads. Spotless does not pick the
// file up reliably for the ktlint step, so the rules that matter are passed explicitly.
val ktlintRules = mapOf(
    "max_line_length" to "120",
    "ktlint_standard_function-naming" to "disabled",
    "ktlint_standard_property-naming" to "disabled",
    "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
    "ktlint_standard_annotation" to "disabled",
    "ktlint_standard_multiline-expression-wrapping" to "disabled",
    "ktlint_standard_string-template-indent" to "disabled",
    "ktlint_standard_trailing-comma-on-call-site" to "disabled",
    "ktlint_standard_trailing-comma-on-declaration-site" to "disabled"
)

spotless {
    kotlin {
        target("**/src/**/*.kt")
        targetExclude("**/build/**")
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(ktlintRules)
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(ktlintRules)
    }
    format("xml") {
        target("**/src/**/*.xml")
        targetExclude("**/build/**")
        trimTrailingWhitespace()
        endWithNewline()
    }
    format("misc") {
        target("**/*.md", "**/*.yml", "**/.gitignore", "**/*.pro")
        targetExclude("**/build/**", ".scratch/**")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
