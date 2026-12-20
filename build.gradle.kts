import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.spotless)
}

// ktlint with the Compose rules, configured in .editorconfig. `spotlessApply` fixes what it can; `spotlessCheck` runs with `check`.
spotless {
    kotlin {
        target("app/src/**/*.kt")
        ktlint(libs.versions.ktlint.get())
            .customRuleSets(listOf("io.nlopez.compose.rules:ktlint:${libs.versions.composeRules.get()}"))
            .editorConfigOverride(
                mapOf(
                    // A screen fills the window and takes no modifier; the parts screens are made of do.
                    "ktlint_compose_modifier-missing-check" to "disabled",
                    // The one value handed down unseen: the table's colours.
                    "compose_allowed_composition_locals" to "LocalTableColors",
                ),
            )
    }
    kotlinGradle {
        target("*.gradle.kts", "app/*.gradle.kts")
        ktlint(libs.versions.ktlint.get())
    }
}

subprojects {
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            allWarningsAsErrors.set(true)
        }
    }
}
