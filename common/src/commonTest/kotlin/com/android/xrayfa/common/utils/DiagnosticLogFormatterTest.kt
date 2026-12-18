package com.android.xrayfa.common.utils

import com.android.xrayfa.common.config.XrayLogLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiagnosticLogFormatterTest {
    private val sampleMetadata = DiagnosticLogMetadata(
        appVersion = "1.7.1",
        xrayCoreVersion = "Lib v40, Xray-core v26.10.21",
        osName = "Android",
        osVersion = "15",
        deviceModel = "Pixel 8",
        xrayLogLevel = XrayLogLevel.DEBUG,
        xrayDnsLog = true,
        capturedAtEpochSeconds = 1_766_071_800L, // 2025-12-18T15:30:00Z
        captureSource = "Android logcat",
    )

    @Test
    fun xrayLogLevel_parsesWireValuesWithDefaultFallback() {
        assertEquals(XrayLogLevel.NONE, XrayLogLevel.fromWireValue("none"))
        assertEquals(XrayLogLevel.ERROR, XrayLogLevel.fromWireValue("ERROR"))
        assertEquals(XrayLogLevel.WARNING, XrayLogLevel.fromWireValue(" warning "))
        assertEquals(XrayLogLevel.INFO, XrayLogLevel.fromWireValue("info"))
        assertEquals(XrayLogLevel.DEBUG, XrayLogLevel.fromWireValue("debug"))
        assertEquals(XrayLogLevel.WARNING, XrayLogLevel.fromWireValue("invalid"))
        assertEquals(XrayLogLevel.WARNING, XrayLogLevel.fromWireValue(null))
    }

    @Test
    fun timestampFormatter_formatsUtcIsoAndCompactFilename() {
        assertEquals("1970-01-01T00:00:00Z", DiagnosticTimestampFormatter.formatIsoUtc(0L))
        assertEquals("2025-12-18T15:30:00Z", DiagnosticTimestampFormatter.formatIsoUtc(1_766_071_800L))
        assertEquals("xrayfa-log-20251218-153000.txt", DiagnosticLogFormatter.buildFileName(1_766_071_800L))
    }

    @Test
    fun logSanitizer_redactsUrlsSecretsEndpointsUuidsAndIpsWhilePreservingLoopback() {
        val dummySecret = "demo-secret-val"
        val line =
            "import vless://user@203.0.113.5:443?pbk=$dummySecret&sid=abcd1234 " +
                "token=$dummySecret " +
                "\"id\": \"550e8400-e29b-41d4-a716-446655440000\" " +
                "dial tcp:secret.example.com:443 " +
                "v6=2001:db8::1 full=2001:0db8:85a3:0000:0000:8a2e:0370:7334 " +
                "local=127.0.0.1 v6local=::1 pkg=com.android.xrayfa"

        val clean = LogSanitizer.sanitize(line)
        assertFalse(clean.contains("203.0.113.5"), clean)
        assertFalse(clean.contains(dummySecret), clean)
        assertFalse(clean.contains("550e8400-e29b-41d4-a716-446655440000"), clean)
        assertFalse(clean.contains("secret.example.com"), clean)
        assertFalse(clean.contains("2001:db8::1"), clean)
        assertFalse(clean.contains("2001:0db8:85a3"), clean)
        assertTrue(clean.contains("vless://[REDACTED]"), clean)
        assertTrue(clean.contains("tcp:[REDACTED]:443"), clean)
        assertTrue(clean.contains("127.0.0.1"), clean)
        assertTrue(clean.contains("::1"), clean)
        assertTrue(clean.contains("com.android.xrayfa"), clean)
    }

    @Test
    fun logSanitizer_doesNotCorruptKeyWhenValueIsSubstringOfKey() {
        val clean = LogSanitizer.sanitize("\"host\": \"h\" \"id\": \"id\"")
        assertTrue(clean.contains("\"host\": \"[REDACTED]\""), clean)
        assertTrue(clean.contains("\"id\": \"[REDACTED]\""), clean)
    }

    @Test
    fun logSanitizer_isIdempotentAndPreservesAndroidIdentifiersAndCppScopes() {
        val sampleCred = "val-demo-123"
        val line =
            "view=oi3{android:id/content} seqId=12 displayId=0 layerId: 99 Pid : 27584 Tid : 27584 " +
                "isValid=true aid=42 bypass=true " +
                "BpCustomFrequencyManager::BpCustomFrequencyManager() " +
                "See https://www.example.org/codes.html#noProviders " +
                "username: 'demoUser99' " +
                "pwd: '$sampleCred'"

        val once = LogSanitizer.sanitize(line)
        val twice = LogSanitizer.sanitize(once)

        assertEquals(once, twice, "Sanitizing twice must be idempotent")
        assertFalse(once.contains("[["), once)
        assertFalse(once.contains("]]"), once)
        assertFalse(twice.contains("]]"), twice)
        assertTrue(twice.contains("https://[REDACTED] "), twice)
        assertFalse(once.contains("REDACTED-IPv6"), once)
        assertTrue(once.contains("android:id/content"), once)
        assertTrue(once.contains("seqId=12"), once)
        assertTrue(once.contains("displayId=0"), once)
        assertTrue(once.contains("Pid : 27584"), once)
        assertTrue(once.contains("Tid : 27584"), once)
        assertTrue(once.contains("isValid=true"), once)
        assertTrue(once.contains("bypass=true"), once)
        assertTrue(once.contains("BpCustomFrequencyManager::BpCustomFrequencyManager()"), once)
        assertTrue(once.contains("username: '[REDACTED]'"), once)
        assertTrue(once.contains("pwd: '[REDACTED]'"), once)
        assertFalse(once.contains("demoUser99"), once)
        assertFalse(once.contains(sampleCred), once)
    }

    @Test
    fun formatExport_includesDiagnosticHeaderAndSanitizesLines() {
        val output = DiagnosticLogFormatter.formatExport(
            metadata = sampleMetadata,
            lines = listOf("12-18 15:30:00.000 I/Xray: connected to 198.51.100.7"),
        )
        assertTrue(output.contains("=== XrayFA Diagnostic Log ==="))
        assertTrue(output.contains("App Version: 1.7.1"))
        assertTrue(output.contains("Xray Log Level: debug"))
        assertTrue(output.contains("Xray DNS Log: true"))
        assertTrue(output.contains("[REDACTED-IP]"))
        assertFalse(output.contains("198.51.100.7"))
    }

    @Test
    fun formatClipboardSafe_trimsOldestLinesWhenOverBudget() {
        val manyLines = (1..100).map { "line-$it " + "x".repeat(40) }
        val export = DiagnosticLogFormatter.formatClipboardSafe(
            metadata = sampleMetadata,
            lines = manyLines,
            maxChars = 1_200,
        )
        assertTrue(export.truncated)
        assertTrue(export.text.length <= 1_200)
        assertTrue(export.includedLineCount in 1 until 100)
        assertEquals(100, export.totalLineCount)
        assertTrue(export.text.contains("line-100"))
        assertFalse(export.text.contains("line-1 "))
    }

    @Test
    fun classifyLogLineSeverity_detectsAndroidAndIosFormats() {
        assertEquals(LogLineSeverity.ERROR, classifyLogLineSeverity("12-18 15:00:00.000 E/Xray: fail"))
        assertEquals(LogLineSeverity.ERROR, classifyLogLineSeverity("[Core] E: failed"))
        assertEquals(LogLineSeverity.WARNING, classifyLogLineSeverity("12-18 15:00:00.000 W/Xray: warn"))
        assertEquals(LogLineSeverity.WARNING, classifyLogLineSeverity("[Core] WARN: slow"))
        assertEquals(LogLineSeverity.NORMAL, classifyLogLineSeverity("12-18 15:00:00.000 I/Xray: ok"))
    }
}
