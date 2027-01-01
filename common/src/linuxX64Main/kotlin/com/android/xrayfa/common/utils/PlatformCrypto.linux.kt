@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.common.utils

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread

internal actual val defaultCryptoRandom: CryptoRandom = object : CryptoRandom {
    override fun nextBytes(buffer: ByteArray) {
        if (buffer.isEmpty()) return
        val file = fopen("/dev/urandom", "rb") ?: error("Random source unavailable")
        try {
            buffer.usePinned {
                check(fread(it.addressOf(0), 1u, buffer.size.convert(), file).toInt() == buffer.size)
            }
        } finally {
            fclose(file)
        }
    }

    override fun nextInt(n: Int): Int {
        require(n > 0)
        val bytes = ByteArray(4)
        val bound = (1L shl 32) - (1L shl 32) % n
        while (true) {
            nextBytes(bytes)
            val value = bytes.fold(0L) { a, b -> (a shl 8) or (b.toLong() and 255) }
            if (value < bound) return (value % n).toInt()
        }
    }
}

internal actual val defaultDigestCalculator: DigestCalculator = object : DigestCalculator {
    override fun createDigest(algorithm: String): StreamingDigest =
        when (algorithm) {
            "SHA-256" -> PureSha256Digest()
            "MD5" -> PureMd5Digest()
            else -> error("Unsupported digest: $algorithm")
        }
}

/** Linux-only streaming entry point used to hash external executables without buffering. */
object LinuxDigest {
    fun create(algorithm: String): StreamingDigest = defaultDigestCalculator.createDigest(algorithm)
}

/** Pure-Kotlin FIPS 180-4 SHA-256 (zero OpenSSL runtime dependency across Linux distros). */
private class PureSha256Digest : StreamingDigest {
    private val state = intArrayOf(
        0x6a09e667,
        0xbb67ae85.toInt(),
        0x3c6ef372,
        0xa54ff53a.toInt(),
        0x510e527f,
        0x9b05688c.toInt(),
        0x1f83d9ab,
        0x5be0cd19,
    )
    private val block = ByteArray(64)
    private val w = IntArray(64)
    private var blockPos = 0
    private var totalBytes = 0L
    private var finished = false

    override fun update(buffer: ByteArray, offset: Int, length: Int) {
        check(!finished)
        require(offset >= 0 && length >= 0 && offset <= buffer.size - length)
        var pos = offset
        var remaining = length
        totalBytes += length.toLong()
        if (blockPos > 0) {
            val take = minOf(64 - blockPos, remaining)
            buffer.copyInto(block, blockPos, pos, pos + take)
            blockPos += take
            pos += take
            remaining -= take
            if (blockPos == 64) {
                compress(block, 0)
                blockPos = 0
            }
        }
        while (remaining >= 64) {
            compress(buffer, pos)
            pos += 64
            remaining -= 64
        }
        if (remaining > 0) {
            buffer.copyInto(block, 0, pos, pos + remaining)
            blockPos = remaining
        }
    }

    override fun finalize(): ByteArray {
        check(!finished)
        finished = true
        val bitLen = totalBytes * 8L
        block[blockPos++] = 0x80.toByte()
        if (blockPos > 56) {
            block.fill(0, blockPos, 64)
            compress(block, 0)
            blockPos = 0
        }
        block.fill(0, blockPos, 56)
        for (i in 0 until 8) {
            block[56 + i] = (bitLen ushr (56 - i * 8)).toByte()
        }
        compress(block, 0)
        val out = ByteArray(32)
        for (i in 0 until 8) {
            val v = state[i]
            out[i * 4] = (v ushr 24).toByte()
            out[i * 4 + 1] = (v ushr 16).toByte()
            out[i * 4 + 2] = (v ushr 8).toByte()
            out[i * 4 + 3] = v.toByte()
        }
        return out
    }

    private fun compress(data: ByteArray, offset: Int) {
        for (i in 0 until 16) {
            val base = offset + i * 4
            w[i] = ((data[base].toInt() and 0xFF) shl 24) or
                ((data[base + 1].toInt() and 0xFF) shl 16) or
                ((data[base + 2].toInt() and 0xFF) shl 8) or
                (data[base + 3].toInt() and 0xFF)
        }
        for (i in 16 until 64) {
            val s0 = w[i - 15].rotateRight(7) xor w[i - 15].rotateRight(18) xor (w[i - 15] ushr 3)
            val s1 = w[i - 2].rotateRight(17) xor w[i - 2].rotateRight(19) xor (w[i - 2] ushr 10)
            w[i] = w[i - 16] + s0 + w[i - 7] + s1
        }
        var a = state[0]
        var b = state[1]
        var c = state[2]
        var d = state[3]
        var e = state[4]
        var f = state[5]
        var g = state[6]
        var h = state[7]
        for (i in 0 until 64) {
            val s1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
            val ch = (e and f) xor (e.inv() and g)
            val temp1 = h + s1 + ch + K[i] + w[i]
            val s0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
            val maj = (a and b) xor (a and c) xor (b and c)
            val temp2 = s0 + maj
            h = g
            g = f
            f = e
            e = d + temp1
            d = c
            c = b
            b = a
            a = temp1 + temp2
        }
        state[0] += a
        state[1] += b
        state[2] += c
        state[3] += d
        state[4] += e
        state[5] += f
        state[6] += g
        state[7] += h
    }

    private companion object {
        val K = intArrayOf(
            0x428a2f98, 0x71374491, 0xb5c0fbcf.toInt(), 0xe9b5dba5.toInt(),
            0x3956c25b, 0x59f111f1, 0x923f82a4.toInt(), 0xab1c5ed5.toInt(),
            0xd807aa98.toInt(), 0x12835b01, 0x243185be, 0x550c7dc3,
            0x72be5d74, 0x80deb1fe.toInt(), 0x9bdc06a7.toInt(), 0xc19bf174.toInt(),
            0xe49b69c1.toInt(), 0xefbe4786.toInt(), 0x0fc19dc6, 0x240ca1cc,
            0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
            0x983e5152.toInt(), 0xa831c66d.toInt(), 0xb00327c8.toInt(), 0xbf597fc7.toInt(),
            0xc6e00bf3.toInt(), 0xd5a79147.toInt(), 0x06ca6351, 0x14292967,
            0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13,
            0x650a7354, 0x766a0abb, 0x81c2c92e.toInt(), 0x92722c85.toInt(),
            0xa2bfe8a1.toInt(), 0xa81a664b.toInt(), 0xc24b8b70.toInt(), 0xc76c51a3.toInt(),
            0xd192e819.toInt(), 0xd6990624.toInt(), 0xf40e3585.toInt(), 0x106aa070,
            0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5,
            0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
            0x748f82ee, 0x78a5636f, 0x84c87814.toInt(), 0x8cc70208.toInt(),
            0x90befffa.toInt(), 0xa4506ceb.toInt(), 0xbef9a3f7.toInt(), 0xc67178f2.toInt(),
        )
    }
}

/** Pure-Kotlin RFC 1321 MD5 (zero OpenSSL runtime dependency across Linux distros). */
private class PureMd5Digest : StreamingDigest {
    private val state = intArrayOf(
        0x67452301,
        0xefcdab89.toInt(),
        0x98badcfe.toInt(),
        0x10325476,
    )
    private val block = ByteArray(64)
    private val m = IntArray(16)
    private var blockPos = 0
    private var totalBytes = 0L
    private var finished = false

    override fun update(buffer: ByteArray, offset: Int, length: Int) {
        check(!finished)
        require(offset >= 0 && length >= 0 && offset <= buffer.size - length)
        var pos = offset
        var remaining = length
        totalBytes += length.toLong()
        if (blockPos > 0) {
            val take = minOf(64 - blockPos, remaining)
            buffer.copyInto(block, blockPos, pos, pos + take)
            blockPos += take
            pos += take
            remaining -= take
            if (blockPos == 64) {
                compress(block, 0)
                blockPos = 0
            }
        }
        while (remaining >= 64) {
            compress(buffer, pos)
            pos += 64
            remaining -= 64
        }
        if (remaining > 0) {
            buffer.copyInto(block, 0, pos, pos + remaining)
            blockPos = remaining
        }
    }

    override fun finalize(): ByteArray {
        check(!finished)
        finished = true
        val bitLen = totalBytes * 8L
        block[blockPos++] = 0x80.toByte()
        if (blockPos > 56) {
            block.fill(0, blockPos, 64)
            compress(block, 0)
            blockPos = 0
        }
        block.fill(0, blockPos, 56)
        for (i in 0 until 8) {
            block[56 + i] = (bitLen ushr (i * 8)).toByte()
        }
        compress(block, 0)
        val out = ByteArray(16)
        for (i in 0 until 4) {
            val v = state[i]
            out[i * 4] = v.toByte()
            out[i * 4 + 1] = (v ushr 8).toByte()
            out[i * 4 + 2] = (v ushr 16).toByte()
            out[i * 4 + 3] = (v ushr 24).toByte()
        }
        return out
    }

    private fun compress(data: ByteArray, offset: Int) {
        for (i in 0 until 16) {
            val base = offset + i * 4
            m[i] = (data[base].toInt() and 0xFF) or
                ((data[base + 1].toInt() and 0xFF) shl 8) or
                ((data[base + 2].toInt() and 0xFF) shl 16) or
                ((data[base + 3].toInt() and 0xFF) shl 24)
        }
        var a = state[0]
        var b = state[1]
        var c = state[2]
        var d = state[3]
        for (i in 0 until 64) {
            val f: Int
            val g: Int
            when {
                i < 16 -> {
                    f = (b and c) or (b.inv() and d)
                    g = i
                }
                i < 32 -> {
                    f = (d and b) or (d.inv() and c)
                    g = (5 * i + 1) and 15
                }
                i < 48 -> {
                    f = b xor c xor d
                    g = (3 * i + 5) and 15
                }
                else -> {
                    f = c xor (b or d.inv())
                    g = (7 * i) and 15
                }
            }
            val nextD = d
            d = c
            c = b
            b += (a + f + T[i] + m[g]).rotateLeft(S[i])
            a = nextD
        }
        state[0] += a
        state[1] += b
        state[2] += c
        state[3] += d
    }

    private companion object {
        val S = intArrayOf(
            7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
            5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
            4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
            6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
        )
        val T = intArrayOf(
            0xd76aa478.toInt(), 0xe8c7b756.toInt(), 0x242070db, 0xc1bdceee.toInt(),
            0xf57c0faf.toInt(), 0x4787c62a, 0xa8304613.toInt(), 0xfd469501.toInt(),
            0x698098d8, 0x8b44f7af.toInt(), 0xffff5bb1.toInt(), 0x895cd7be.toInt(),
            0x6b901122, 0xfd987193.toInt(), 0xa679438e.toInt(), 0x49b40821,
            0xf61e2562.toInt(), 0xc040b340.toInt(), 0x265e5a51, 0xe9b6c7aa.toInt(),
            0xd62f105d.toInt(), 0x02441453, 0xd8a1e681.toInt(), 0xe7d3fbc8.toInt(),
            0x21e1cde6, 0xc33707d6.toInt(), 0xf4d50d87.toInt(), 0x455a14ed,
            0xa9e3e905.toInt(), 0xfcefa3f8.toInt(), 0x676f02d9, 0x8d2a4c8a.toInt(),
            0xfffa3942.toInt(), 0x8771f681.toInt(), 0x6d9d6122, 0xfde5380c.toInt(),
            0xa4beea44.toInt(), 0x4bdecfa9, 0xf6bb4b60.toInt(), 0xbebfbc70.toInt(),
            0x289b7ec6, 0xeaa127fa.toInt(), 0xd4ef3085.toInt(), 0x04881d05,
            0xd9d4d039.toInt(), 0xe6db99e5.toInt(), 0x1fa27cf8, 0xc4ac5665.toInt(),
            0xf4292244.toInt(), 0x432aff97, 0xab9423a7.toInt(), 0xfc93a039.toInt(),
            0x655b59c3, 0x8f0ccc92.toInt(), 0xffeff47d.toInt(), 0x85845dd1.toInt(),
            0x6fa87e4f, 0xfe2ce6e0.toInt(), 0xa3014314.toInt(), 0x4e0811a1,
            0xf7537e82.toInt(), 0xbd3af235.toInt(), 0x2ad7d2bb, 0xeb86d391.toInt(),
        )
    }
}
