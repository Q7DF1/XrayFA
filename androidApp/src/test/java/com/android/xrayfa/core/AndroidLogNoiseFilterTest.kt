package com.android.xrayfa.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidLogNoiseFilterTest {

    @Test
    fun dropsHighFrequencyUiFrameworkInfoAndDebugSpam() {
        val noisyLines = listOf(
            "12-18 17:40:04.817 I/VRI[MainActivity]@33119b5(27584): ViewPostIme pointer 0",
            "12-18 17:40:04.918 I/View    (27584): setRequestedFrameRate frameRate=-4.0",
            "12-18 17:40:25.870 D/NativeCustomFrequencyManager(27584): [NativeCFMS] init",
            "12-18 17:40:25.877 D/InputTransport(27584): Input channel constructed",
            "12-18 17:40:25.877 I/InsetsController(27584): onStateChanged",
            "12-18 17:40:25.887 I/BLASTBufferQueue_Java(27584): update, w=551 h=912",
            "12-18 17:43:30.559 I/NotificationManager(27584): com.android.xrayfa: notify(1, null)",
        )
        noisyLines.forEach { line ->
            assertFalse("Expected noisy line to be dropped: $line", AndroidLogNoiseFilter.shouldKeep(line))
        }
    }

    @Test
    fun keepsAppAndXrayLogsAndAllWarningsOrErrors() {
        val keptLines = listOf(
            "12-18 17:43:30.545 D/XrayBaseServiceManager(27584): getConfigInformation: node selected",
            "12-18 17:43:30.554 I/XrayBaseService(27584): onStartCommand: start...",
            "12-18 17:43:30.627 I/GoLog   (27584): initializing core...",
            "12-18 17:43:30.833 I/GoLog   (27584): [Error] proxy/tun: EOF",
            "12-18 17:43:30.834 I/Tun2SocksConfigUtil(27584): tunnel:",
            "12-18 17:43:31.811 W/.android.xrayfa(27584): Cleared Reference",
            // Warnings and errors from normally noisy tags MUST still be kept!
            "12-18 17:43:32.000 E/WindowManager(27584): BadTokenException: Unable to add window",
            "12-18 17:43:32.001 W/VRI[MainActivity]@33119b5(27584): Frame dropped severely",
            // Continuation stack trace lines without a logcat header MUST still be kept!
            "\tat com.android.xrayfa.MainActivity.onCreate(MainActivity.kt:42)",
        )
        keptLines.forEach { line ->
            assertTrue("Expected diagnostic line to be kept: $line", AndroidLogNoiseFilter.shouldKeep(line))
        }
    }
}
