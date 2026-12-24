plugins {
    id("com.android.library")
}

android {
    namespace = "hev.htproxy"
    compileSdk = 37
    ndkVersion = "28.2.13676358"

    defaultConfig {
        //applicationId = "hev.htproxy"
        minSdk = 28

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
//        ndk {
//            abiFilters += listOf("armeabi-v7a","arm64-v8a","x86","x86_64")
//        }
        externalNativeBuild {
            ndkBuild {
                arguments  += listOf("APP_CFLAGS+=-DPKGNAME=xrayfa/tun2socks -ffile-prefix-map=${rootDir}=."
                ,"APP_LDFLAGS+=-Wl,--build-id=none")
            }
        }
    }



    externalNativeBuild {
        ndkBuild {
            path = file("src/main/jni/Android.mk")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

// ... (Your existing android and dependencies blocks) ...

val isWindows = org.gradle.internal.os.OperatingSystem.current().isWindows

// 1. Register a custom task to execute the batch script (Windows only)
val fixNativeHeaders = tasks.register<Exec>("fixNativeHeaders") {
    description = "Run batch script to fix naked C/C++ header paths before NDK build"
    group = "build setup"
    onlyIf { isWindows }

    if (isWindows) {
        val scriptFile = file("../fix_headers.bat")
        commandLine("cmd", "/c", scriptFile.absolutePath)
        workingDir = file("src/main/jni")
    }
}

// 2. Hook the custom task into the standard Android build lifecycle on Windows only
if (isWindows) {
    tasks.named("preBuild") {
        dependsOn(fixNativeHeaders)
    }
    tasks.matching { it.name.startsWith("generateJsonModel") }.configureEach {
        dependsOn(fixNativeHeaders)
    }
}

dependencies {

    implementation(project(":common"))
    implementation(project(":core:datastore"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
