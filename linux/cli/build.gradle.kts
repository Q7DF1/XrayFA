plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    // JVM runs only the CLI pure model tests, without POSIX or mobile dependencies.
    jvm()
    linuxX64 {
        compilations.getByName("main").cinterops.create("host") {
            defFile(project.file("src/nativeInterop/cinterop/host.def"))
            includeDirs(project.file("src/nativeInterop/cinterop"))
        }
        binaries.all {
            // Drop unused Kotlin/Native default POSIX libs (notably libcrypt.so.1, absent on Arch/Fedora/RHEL 9+).
            linkerOpts("--as-needed")
        }
        binaries.executable {
            baseName = "xrayfa"
            entryPoint = "com.android.xrayfa.cli.main"
        }
    }
    sourceSets {
        linuxMain.dependencies {
            implementation(project(":common"))
            implementation(project(":domain"))
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonMain.dependencies { implementation(libs.kotlinx.serialization.json) }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
