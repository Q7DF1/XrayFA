import com.android.build.api.variant.FilterConfiguration
import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.ksp)
}

val localSigningProperties = Properties().apply {
    val content = providers.fileContents(
        rootProject.layout.projectDirectory.file(".release-signing.properties"),
    ).asText.orNull
    if (content != null) content.reader().use { load(it) }
}

fun releaseSigningValue(name: String): String =
    providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
        ?: localSigningProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: error("Missing release signing setting $name. Set the environment variable or .release-signing.properties.")

android {
    namespace = "com.android.xrayfa"
    compileSdk = 37
    ndkVersion = "28.2.13676358"

    defaultConfig {
        val VERSION_NAME:String by project
        val VERSION_CODE:String by project
        val APPLICATION_ID = findProperty("APPLICATION_ID") as String? ?: "com.android.xrayfa"
        applicationId = APPLICATION_ID
        minSdk = 28
        targetSdk = 36
        versionCode = VERSION_CODE.toInt()
        versionName = VERSION_NAME

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    base {
        archivesName.set("XrayFA")
    }
    val releaseKeystoreFile = project.file("xrayfa.jks")
    val hasReleaseKeystore = releaseKeystoreFile.isFile && releaseKeystoreFile.length() > 0L

    signingConfigs {
        create("release") {
            if (hasReleaseKeystore) {
                storeFile = releaseKeystoreFile
                storePassword = releaseSigningValue("KEYSTORE_PASSWORD")
                keyAlias = releaseSigningValue("KEY_ALIAS")
                keyPassword = releaseSigningValue("KEY_PASSWORD")
            } else {
                println("keystore file not found or empty, building unsigned release apk")
            }
        }
    }

    //Remove DependencyInfoBlock for F-Droid
    dependenciesInfo {
        // Disables dependency metadata when building APKs.
        includeInApk = false
        // Disables dependency metadata when building Android App Bundles.
        includeInBundle = false
    }

    buildTypes {
        release {
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
            isDebuggable = false
            isJniDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    lint {
        // Components are constructed by XrayAppCompatFactory (Koin), not the default ctor.
        disable += "Instantiatable"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }


    splits {
        abi {
            // Disable APK splits when building App Bundle (AAB), otherwise it causes
            // "Sequence contains more than one matching element" in buildReleasePreBundle
            isEnable = gradle.startParameter.taskNames.none { it.contains("Bundle", true) }
            reset()
            val fdroidAbi = (findProperty("fdroidAbi") as String?)?.trim().orEmpty()
            if (fdroidAbi.isNotEmpty()) {
                include(fdroidAbi)
                isUniversalApk = false
            } else {
                include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
                isUniversalApk = true
            }
        }
    }

}

androidComponents {
    val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86" to 3, "x86_64" to 4)
    val baseVersionCode = (project.findProperty("VERSION_CODE") as String).toInt()

    // Manifest versionCode is ABI-specific (35001..). AGP still copies that into
    // BuildConfig.VERSION_CODE, so GitHub's all-ABI build (universal → 35000) and
    // F-Droid's single-ABI recipe (armeabi-v7a → 35001) bake different constants
    // into classes.dex. Pin BuildConfig to gradle.properties VERSION_CODE.
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val abi = output.filters.find { it.filterType == FilterConfiguration.FilterType.ABI }?.identifier
            val abiCode = abiCodes[abi] ?: 0
            output.versionCode.set(baseVersionCode * 1000 + abiCode)
        }
        val variantName = variant.name
        val taskName = "generate${variantName.replaceFirstChar { it.uppercase() }}BuildConfig"
        val buildConfigFileProvider = layout.buildDirectory.file(
            "generated/source/buildConfig/$variantName/com/android/xrayfa/BuildConfig.java",
        )
        tasks.matching { it.name == taskName }.configureEach {
            doLast {
                val buildConfigFile = buildConfigFileProvider.get().asFile
                check(buildConfigFile.isFile) {
                    "BuildConfig.java not found at $buildConfigFile"
                }
                val original = buildConfigFile.readText()
                val pinned = "VERSION_CODE = $baseVersionCode;"
                val updated = original.replace(Regex("""VERSION_CODE = \d+;"""), pinned)
                check(updated.contains(pinned)) {
                    "Failed to pin BuildConfig.VERSION_CODE to $baseVersionCode in $buildConfigFile"
                }
                buildConfigFile.writeText(updated)
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

val xrayLibDir = rootProject.file("AndroidLibXrayLite")
val aarOutput = xrayLibDir.resolve("libv2ray.aar")

val libsDir = file("libs")

tasks.register<Exec>("buildGoMobile") {
    workingDir = xrayLibDir
    commandLine("go","install","golang.org/x/mobile/cmd/gomobile@latest")
}

tasks.register<Exec>("initGoMobile") {
    //dependsOn("buildGoMobile")
    workingDir = xrayLibDir
    commandLine("gomobile","init")
}
tasks.register<Exec>("goMod") {
    dependsOn("initGoMobile")
    workingDir = xrayLibDir
    commandLine("go","mod","tidy","-v")
}


tasks.register<Exec>("bindXrayLib") {
    dependsOn("goMod")
    workingDir = xrayLibDir
    environment("GOFLAGS", "-buildvcs=false")
    environment("CGO_LDFLAGS", "-Wl,--build-id=none")

    val currentPath = xrayLibDir.absolutePath
    environment("CGO_CFLAGS", "-ffile-prefix-map=$currentPath=.")
    environment("CGO_CXXFLAGS", "-ffile-prefix-map=$currentPath=.")
    commandLine(
        "gomobile",
        "bind",
        "-target=android",
        "-v",
        "-trimpath",
        "-androidapi", "21",
        "-ldflags=-s -w -buildid= -checklinkname=0",
        "./"
    )
    outputs.file(aarOutput)
}

tasks.register<Copy>("copyXrayLib") {
    dependsOn("bindXrayLib")
    from(aarOutput)
    into(libsDir)
}

val verifyXrayNativeLibraries = tasks.register("verifyXrayNativeLibraries") {
    val xrayAar = libsDir.resolve("libv2ray.aar")
    val selectedAbi = providers.gradleProperty("fdroidAbi").orNull?.trim().orEmpty()
    val requiredAbis = if (selectedAbi.isNotEmpty()) listOf(selectedAbi)
        else listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
    val markerFile = layout.buildDirectory.file("intermediates/verifyXrayNativeLibraries/verified.txt")
    inputs.file(xrayAar).optional()
    inputs.property("requiredAbis", requiredAbis)
    outputs.file(markerFile)
    mustRunAfter("copyXrayLib")
    doLast {
        check(xrayAar.isFile) {
            "Missing androidApp/libs/libv2ray.aar. Build the Xray native library before assembling the app."
        }
        val missing = ZipFile(xrayAar).use { archive ->
            requiredAbis.filter { abi -> archive.getEntry("jni/$abi/libgojni.so") == null }
        }
        check(missing.isEmpty()) {
            "Xray AAR is missing libgojni.so for ${missing.joinToString()}. " +
                "Rebuild it with gomobile bind -target=android, or select its ABI with -PfdroidAbi=<abi>."
        }
        val out = markerFile.get().asFile
        out.parentFile.mkdirs()
        out.writeText(requiredAbis.joinToString("\n"))
    }
}

tasks.named("preBuild") {
    dependsOn(verifyXrayNativeLibraries)
    // personal compile can use it,but at server use script
    //dependsOn("copyXrayLib")
}

ksp {
    arg("appfunctions:aggregateAppFunctions", "true")
}

// AGP 9 names the Kotlin module "xrayfa:xrayfaRelease". AppFunctions writes that
// string into a generated filename, and ':' is illegal on Windows.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    (compilerOptions as org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions)
        .moduleName
        .set(name.removePrefix("compile").removeSuffix("Kotlin"))
}

dependencies {

    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))
    implementation(project(":tun2socks"))
    implementation(project(":common"))
    implementation(project(":domain"))
    implementation(project(":core:database"))
    implementation(project(":core:data"))
    implementation(project(":core:network"))
    implementation(project(":core:datastore"))
    implementation(project(":core:native-bridge"))
    implementation(libs.ktor.client.core)
    implementation(project(":platform:vpn"))
    implementation(project(":shared"))
    implementation(libs.decompose)
    implementation(libs.decompose.extensions.compose)
    implementation(libs.essenty.backhandler)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.compose.adaptive)
    // Native QR decode (ZXing-C++); QR encode lives in :shared androidMain
    implementation(libs.zxing.cpp.android)
    // CameraX Essential
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)

    implementation(libs.gson)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.material3.adaptive.navigation3)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    implementation(libs.javax.annotation.api)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.androidx.appfunctions)
    implementation(libs.androidx.appfunctions.service)
    // appfunctions-service uses Guava at runtime; AGP consistent-resolution then
    // replaces listenablefuture:1.0 with the empty 9999 stub on compile classpath.
    implementation("com.google.guava:guava:32.0.1-android")
    ksp(libs.androidx.appfunctions.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.zxing.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.runtime)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    debugImplementation("com.squareup.leakcanary:leakcanary-android:2.14")
}
