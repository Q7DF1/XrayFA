plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

val enableIosTargets = rootProject.extra["enableIosTargets"] as Boolean

kotlin {
    android {
        namespace = "com.android.xrayfa.datastore"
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
            implementation(libs.androidx.datastore.preferences.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.androidx.datastore.preferences)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.gson)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
