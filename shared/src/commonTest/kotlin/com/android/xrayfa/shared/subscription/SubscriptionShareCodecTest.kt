package com.android.xrayfa.shared.subscription

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubscriptionShareCodecTest {

    @Test
    fun format_encodesSpacesAsPercent20AndPreservesPlusAndUtf8() {
        val formatted = SubscriptionShareCodec.format(
            url = "https://sub.example.com/api?token=abc+1&sig=x",
            mark = "My Airport + 🇭🇰 专线",
        )
        assertEquals(
            "https://sub.example.com/api?token=abc+1&sig=x#My%20Airport%20%2B%20%F0%9F%87%AD%F0%9F%87%B0%20%E4%B8%93%E7%BA%BF",
            formatted,
        )
        assertTrue(formatted.all { it.code <= 0x7F })

        val parsed = SubscriptionShareCodec.parse(formatted)
        assertEquals(
            SubscriptionShareParseResult.Parsed(
                url = "https://sub.example.com/api?token=abc+1&sig=x",
                mark = "My Airport + 🇭🇰 专线",
            ),
            parsed,
        )
    }

    @Test
    fun format_stripsStaleFragmentAndOmitsHashWhenMarkBlank() {
        assertEquals(
            "https://sub.example.com/api?token=1#New%20Name",
            SubscriptionShareCodec.format("https://sub.example.com/api?token=1#OldName", "New Name"),
        )
        assertEquals(
            "https://sub.example.com/api?token=1",
            SubscriptionShareCodec.format("https://sub.example.com/api?token=1#OldName", "   "),
        )
    }

    @Test
    fun parse_handlesBomWhitespaceControlCharsAndMalformedPercentLeniently() {
        val parsed = SubscriptionShareCodec.parse("\uFEFF  https://sub.example.com/sub?a=1#VIP+ 50% Off #2  ")
        assertEquals(
            SubscriptionShareParseResult.Parsed(
                url = "https://sub.example.com/sub?a=1",
                mark = "VIP+ 50% Off #2",
            ),
            parsed,
        )

        val leadingSpaceBom = SubscriptionShareCodec.parse("  \uFEFFhttps://sub.example.com/sub#My%0AAirport%00")
        assertEquals(
            SubscriptionShareParseResult.Parsed(
                url = "https://sub.example.com/sub",
                mark = "My Airport",
            ),
            leadingSpaceBom,
        )
    }

    @Test
    fun parse_classifiesNodeLinksAsMismatchedAndRejectsInvalidUrls() {
        assertEquals(
            SubscriptionShareParseResult.MismatchedNodeLink,
            SubscriptionShareCodec.parse("vless://00000000-0000-0000-0000-000000000001@example.com:443#Node"),
        )
        assertEquals(
            SubscriptionShareParseResult.MismatchedNodeLink,
            SubscriptionShareCodec.parse("trojan://pw@example.com:443#Node"),
        )
        assertEquals(
            SubscriptionShareParseResult.MismatchedNodeLink,
            SubscriptionShareCodec.parse("hy2://pw@example.com:443#Node"),
        )
        assertEquals(
            SubscriptionShareParseResult.Invalid,
            SubscriptionShareCodec.parse("   "),
        )
        assertEquals(
            SubscriptionShareParseResult.Invalid,
            SubscriptionShareCodec.parse("https://bad host/sub#Name"),
        )
        assertEquals(
            SubscriptionShareParseResult.Invalid,
            SubscriptionShareCodec.parse("https://example.com/sub\nline2"),
        )
        assertEquals(
            SubscriptionShareParseResult.Invalid,
            SubscriptionShareCodec.parse("not-a-url-at-all"),
        )
    }

    @Test
    fun validateSubscriptionUrl_rejectsInternalWhitespaceAndControlChars() {
        assertTrue(validateSubscriptionUrl("https://sub.example.com/api?token=abc"))
        assertTrue(validateSubscriptionUrl("http://127.0.0.1:8080/sub"))
        assertFalse(validateSubscriptionUrl("https://sub.example.com/api with space"))
        assertFalse(validateSubscriptionUrl("https://sub.example.com/api\r\nX-Injected: 1"))
    }
}
