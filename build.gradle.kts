// Top-level build file where you can add configuration options common to all sub-projects/modules.

// F-Droid / Linux CI and Intel Macs default to Android-only (Compose Multiplatform
// dropped iosX64 and Kotlin/Native macos_x64 host is deprecated).
// Override: -PenableIosTargets=true|false
extra["enableIosTargets"] = run {
    when (findProperty("enableIosTargets")?.toString()?.lowercase()) {
        "true" -> true
        "false" -> false
        else -> {
            val isMac = System.getProperty("os.name").orEmpty().startsWith("Mac")
            val isArm64 = System.getProperty("os.arch").orEmpty().lowercase() in setOf("aarch64", "arm64")
            isMac && isArm64
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
//    kotlin("kapt") version "2.2.10" apply false
    alias(libs.plugins.kotlin.kapt) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.ksp) apply false
}

// AGP 9's com.android.kotlin.multiplatform.library registers testAndroidHostTest
// without a `test` lifecycle task. Wire `test` so `./gradlew test` runs all KMP host tests.
subprojects {
    pluginManager.withPlugin("com.android.kotlin.multiplatform.library") {
        tasks.register("test") {
            group = "verification"
            description = "Runs Android host unit tests."
            dependsOn(tasks.matching { it.name == "testAndroidHostTest" })
        }
    }

    // Keep material-icons-core / material-icons-extended off the build graph; inline needed icons
    // in shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/icons/ instead.
    configurations.configureEach {
        dependencies.configureEach {
            if (name.startsWith("material-icons-")) {
                error(
                    "Do not add $group:$name. Inline needed vector icons in " +
                        "shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/icons/ instead.",
                )
            }
        }
    }
}