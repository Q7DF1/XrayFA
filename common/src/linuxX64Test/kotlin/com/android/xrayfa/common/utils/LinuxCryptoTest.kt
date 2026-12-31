package com.android.xrayfa.common.utils

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class LinuxCryptoTest {
    private fun ByteArray.hex(): String =
        joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    @Test fun randomBoundsAndEmptyBuffer() {
        defaultCryptoRandom.nextBytes(ByteArray(0))
        val data=ByteArray(32);defaultCryptoRandom.nextBytes(data)
        assertTrue(data.any {it!=0.toByte()})
        for(bound in listOf(1,2,3,257,Int.MAX_VALUE)) repeat(1000) {
            assertTrue(defaultCryptoRandom.nextInt(bound) in 0 until bound)
        }
        assertFails {defaultCryptoRandom.nextInt(0)}
    }
    @Test fun digestRejectsInvalidRangesAndReuse() {
        val digest=LinuxDigest.create("SHA-256")
        assertFails {digest.update(byteArrayOf(1),0,2)}
        assertFails {digest.update(byteArrayOf(1),-1,1)}
        digest.update(byteArrayOf(1,2,3),1,1)
        assertContentEquals(LinuxDigest.create("SHA-256").also{it.update(byteArrayOf(2),0,1)}.finalize(),digest.finalize())
        assertFails {digest.finalize()}
        assertFails {digest.update(byteArrayOf(1),0,1)}
    }

    @Test fun sha256AndMd5MatchStandardRfcVectorsAndChunkedStreaming() {
        val shaVectors = listOf(
            "" to "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            "abc" to "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq" to
                "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
        )
        for ((input, expected) in shaVectors) {
            val bytes = input.encodeToByteArray()
            assertEquals(expected, calculateBytesHash(bytes))
            // Stream 3 bytes at a time to exercise cross-block buffering.
            val d = LinuxDigest.create("SHA-256")
            var offset = 0
            while (offset < bytes.size) {
                val len = minOf(3, bytes.size - offset)
                d.update(bytes, offset, len)
                offset += len
            }
            assertEquals(expected, d.finalize().hex())
        }

        val md5Vectors = listOf(
            "" to "d41d8cd98f00b204e9800998ecf8427e",
            "abc" to "900150983cd24fb0d6963f7d28e17f72",
            "message digest" to "f96b697d7cb7938d525a2f31aaf161d0",
            "abcdefghijklmnopqrstuvwxyz" to "c3fcd3d76192e4007dfb496cca67e13b",
        )
        for ((input, expected) in md5Vectors) {
            val bytes = input.encodeToByteArray()
            val d = LinuxDigest.create("MD5")
            var offset = 0
            while (offset < bytes.size) {
                val len = minOf(5, bytes.size - offset)
                d.update(bytes, offset, len)
                offset += len
            }
            assertEquals(expected, d.finalize().hex())
        }
    }
}
