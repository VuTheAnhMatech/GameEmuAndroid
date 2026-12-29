package com.vutheanh.gameemuandroid.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CartridgeRepositoryTest {
    private fun rom(size: Int) = ByteArray(size).apply { this[0xB2] = 0x96.toByte() }

    @Test
    fun shortReadsPreserveBytesAcrossHeaderBoundary() {
        val bytes = rom(192)
        val input = object : ByteArrayInputStream(bytes) {
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(len, 0xB2))
        }
        val output = ByteArrayOutputStream()
        copyCartridge(input, output)
        assertArrayEquals(bytes, output.toByteArray())
    }

    @Test
    fun rejectsTruncatedAndInvalidHeaders() {
        for (bytes in listOf(rom(191), ByteArray(192))) {
            assertThrows(IOException::class.java) {
                copyCartridge(bytes.inputStream(), ByteArrayOutputStream())
            }
        }
    }

    @Test
    fun accepts32MiBAndRejectsOneByteMore() {
        val limit = 32 * 1024 * 1024
        val bytes = rom(limit + 1)
        val sink = OutputStream.nullOutputStream()
        copyCartridge(bytes.inputStream(0, limit), sink)
        assertThrows(IOException::class.java) { copyCartridge(bytes.inputStream(), sink) }
    }
}
