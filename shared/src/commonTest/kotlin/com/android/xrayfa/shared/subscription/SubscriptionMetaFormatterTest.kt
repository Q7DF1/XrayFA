package com.android.xrayfa.shared.subscription

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubscriptionMetaFormatterTest {

    @Test
    fun formatTrafficBytes_formatsAcrossUnits() {
        assertEquals("0 B", formatTrafficBytes(0L))
        assertEquals("512 B", formatTrafficBytes(512L))
        assertEquals("1.5 KB", formatTrafficBytes(1536L))
        assertEquals("10 MB", formatTrafficBytes(10L * 1024L * 1024L))
        assertEquals("42.5 GB", formatTrafficBytes((42.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("1.2 TB", formatTrafficBytes((1.2 * 1024 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatEpochDate_formatsKnownUtcDates() {
        assertEquals("1970-01-01", formatEpochDate(0L))
        assertEquals("2024-02-29", formatEpochDate(1_709_164_800L))
        assertEquals("2026-12-31", formatEpochDate(1_798_675_200L))
    }

    @Test
    fun isSafeHttpUrl_allowsOnlyHttpAndHttps() {
        assertTrue(isSafeHttpUrl("https://example.com/user"))
        assertTrue(isSafeHttpUrl("http://127.0.0.1:18080/panel"))
        assertFalse(isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(isSafeHttpUrl("   "))
        assertFalse(isSafeHttpUrl(null))
    }
}
