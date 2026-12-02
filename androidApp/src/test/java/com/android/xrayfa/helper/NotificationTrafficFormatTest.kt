package com.android.xrayfa.helper

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationTrafficFormatTest {
    private fun withEnglish(block: () -> Unit) {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            block()
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun formatsBytesAndScalesBinaryUnits() = withEnglish {
        assertEquals("0.0 B", formatNotificationBytes(0.0))
        assertEquals("1023.0 B", formatNotificationBytes(1023.0))
        assertEquals("1.0 KB", formatNotificationBytes(1024.0))
        assertEquals("1.5 MB", formatNotificationBytes(1.5 * 1024 * 1024))
        assertEquals("2.0 GB", formatNotificationBytes(2.0 * 1024 * 1024 * 1024))
    }

    @Test fun invalidSamplesNeverDisplayNegativeOrNonFiniteRates() = withEnglish {
        for (sample in listOf(-10.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertEquals("0.0 B", formatNotificationBytes(sample))
            assertEquals("0B/s", formatNotificationChip(sample))
        }
    }

    @Test fun chipFitsAtUnitAndRoundingBoundaries() = withEnglish {
        assertEquals("999B/s", formatNotificationChip(999.0))
        assertEquals("1K/s", formatNotificationChip(1023.0))
        assertEquals("2M/s", formatNotificationChip(2.0 * 1024 * 1024))
        for (sample in listOf(0.0, 999.5, 1023.0, 1024.0, 1024.0 * 999.5, 1e20)) {
            assertTrue(formatNotificationChip(sample).length < 7)
        }
    }
}
