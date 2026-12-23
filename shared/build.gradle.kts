plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

val enableIosTargets = rootProject.extra["enableIosTargets"] as Boolean

kotlin {
    android {
        namespace = "com.android.xrayfa.shared"
        compileSdk = 37
        minSdk = 28

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }

        androidResources {
            enable = true
        }

        withHostTest {}
    }
    // Compose Multiplatform 1.11+ dropped iosX64 UI artifacts; keep Apple Silicon simulator + device.
    if (enableIosTargets) listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "XrayFAShared"
            isStatic = true
            export(libs.decompose)
            export(libs.essenty.lifecycle)
            export(libs.essenty.state.keeper)
        }
        target.binaries.all {
            linkerOpts("-framework", "AVFoundation", "-framework", "CoreImage")
            val shimObject =
                rootProject
                    .project(":core:native-bridge")
                    .layout
                    .buildDirectory
                    .file("nativeDelayShim/${target.name}/XrayFAMeasureOutboundDelay.o")
                    .get()
                    .asFile
            linkerOpts(shimObject.absolutePath)
            linkTaskProvider.configure {
                dependsOn(":core:native-bridge:compileDelayShim${target.name.replaceFirstChar { it.uppercase() }}")
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":domain"))
            api(project(":platform:vpn"))
            api(project(":core:native-bridge"))
            api(project(":core:datastore"))
            api(project(":core:network"))
            api(project(":core:database"))
            api(project(":core:data"))
            api(project(":common"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.animation)
            implementation(compose.material3)
            implementation(libs.compose.material.icons.core)
            implementation(libs.compose.material.icons.extended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            api(libs.decompose)
            api(libs.essenty.lifecycle)
            implementation(libs.essenty.lifecycle.coroutines)
            api(libs.essenty.state.keeper)
            implementation(libs.decompose.extensions.compose)
            implementation(libs.decompose.extensions.compose.experimental)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation("io.github.kyant0:backdrop:2.0.1")
            implementation("io.github.kyant0:shapes:1.2.1")
            implementation(libs.nayuki.qrcodegen)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.android)
        }
        if (enableIosTargets) {
            iosMain.dependencies {
                implementation(libs.koin.core)
                implementation(libs.koin.compose)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.androidx.datastore.preferences.core)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(kotlin("test"))
            implementation(libs.zxing.core)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.android.xrayfa.shared.resources"
    generateResClass = auto
}
