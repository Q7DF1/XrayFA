plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
}

val enableIosTargets = rootProject.extra["enableIosTargets"] as Boolean

kotlin {
    if (providers.gradleProperty("enableLinuxCli").orNull == "true") linuxX64()
    android {
        namespace = "com.android.xrayfa.domain"
        compileSdk = 37
        minSdk = 28

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }

        withHostTest {}
    }
    if (enableIosTargets) {
        iosArm64()
        iosSimulatorArm64()
        iosX64()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":common"))
            implementation(libs.koin.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.gson)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.serialization.json)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.gson)
        }
    }
}

tasks.matching { it.name == "testAndroidHostTest" }.configureEach {
    // CoreConfigFixturesTest writes generated JSON fixtures consumed by scripts/check_xray_configs.sh.
    // Declaring the directory ensures Gradle Build Cache restores it on FROM-CACHE hits.
    outputs.dir(layout.buildDirectory.dir("generated/xray-config-fixtures"))
}
