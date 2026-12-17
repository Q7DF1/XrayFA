package com.android.xrayfa.common.utils

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Base64CompatTest {

    @Test
    fun decodeFlexible_decodesUrlSafeBase64WithoutPadding() {
        // Bytes 0xFB, 0xEF, 0xBE, 0xFF produce '+' and '/' in standard Base64, '-' and '_' in URL-safe Base64.
        val raw = byteArrayOf(0xFB.toByte(), 0xEF.toByte(), 0xBE.toByte(), 0xFF.toByte(), 0x01)
        val urlSafe = Base64Compat.encodeUrlSafeNoPadding(raw)
        assertEquals(true, '-' in urlSafe || '_' in urlSafe)

        assertContentEquals(raw, Base64Compat.decodeFlexible(urlSafe))
    }

    @Test
    fun decodeFlexible_ignoresWhitespaceAndLineBreaks() {
        val text = "vless://a@example.com:443\ntrojan://b@example.com:443\n"
        val urlSafe = Base64Compat.encodeUrlSafeNoPadding(text.encodeToByteArray())
        val wrapped = "  ${urlSafe.substring(0, 12)}\r\n${urlSafe.substring(12)} \n "

        assertEquals(text, Base64Compat.decodeFlexible(wrapped).decodeToString())
    }

    @Test
    fun decodeFlexible_rejectsIllegalCharacters() {
        assertFailsWith<IllegalArgumentException> {
            Base64Compat.decodeFlexible("not!valid@base64")
        }
    }

    @Test
    fun decode_remainsStrictForUrlSafeAlphabet() {
        val raw = byteArrayOf(0xFB.toByte(), 0xEF.toByte(), 0xBE.toByte(), 0xFF.toByte())
        val urlSafe = Base64Compat.encodeUrlSafeNoPadding(raw)

        assertFailsWith<IllegalArgumentException> {
            Base64Compat.decode(urlSafe)
        }
    }
}
