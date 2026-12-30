package com.vutheanh.gameemuandroid.data

import com.vutheanh.gameemuandroid.core.model.Console
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CartridgeFormatTest {
    private fun check(system: Console, bytes: ByteArray) {
        assertEquals(64, copyCartridge(bytes.inputStream(), null, system).length)
    }

    private fun reject(system: Console, bytes: ByteArray) {
        assertThrows(IOException::class.java) { check(system, bytes) }
    }

    @Test fun routesEachFormatAndRejectsArchives() {
        val all = Console.entries.flatMap { c -> c.formats.map { it to c } }
        assertEquals(13, all.size)
        for ((ext, console) in all) assertEquals(console, Console.forExtension(ext.uppercase()))
        assertNull(Console.forExtension("zip"))
    }

    @Test fun nesAccountsForTrainerAndPrgSize() {
        val bytes = ByteArray(16 + 16384)
        byteArrayOf(78, 69, 83, 26, 1).copyInto(bytes)
        check(Console.NES, bytes)
        bytes[6] = 4
        reject(Console.NES, bytes)
        check(Console.NES, bytes.copyOf(bytes.size + 512))
    }

    @Test fun snesAcceptsCopierHeaderAndGenesisChecksSignature() {
        check(Console.SNES, ByteArray(32768 + 512))
        reject(Console.SNES, ByteArray(32769))
        val md = ByteArray(65536)
        reject(Console.GENESIS, md)
        "SEGA".toByteArray().copyInto(md, 256)
        check(Console.GENESIS, md)
    }

    @Test fun gameBoyChecksHeaderChecksum() {
        val bytes = ByteArray(32768)
        reject(Console.GB, bytes)
        bytes[0x14d] = (-25).toByte()
        check(Console.GB, bytes)
    }

    @Test fun n64AcceptsAllThreeByteOrders() {
        val bytes = ByteArray(4096)
        reject(Console.N64, bytes)
        for (magic in listOf("80371240", "37804012", "40123780")) {
            magic.chunked(2).forEachIndexed { index, s -> bytes[index] = s.toInt(16).toByte() }
            check(Console.N64, bytes)
        }
    }

    @Test fun dsRejectsTruncatedProgramsAndDsi() {
        val bytes = ByteArray(65536)
        bytes[0x21] = 0x40
        bytes[0x31] = 0x60
        bytes[0x2c] = 4
        bytes[0x3c] = 4
        check(Console.DS, bytes)
        bytes[0x12] = 3
        reject(Console.DS, bytes)
        bytes[0x12] = 0
        bytes[0x3f] = -1
        reject(Console.DS, bytes)
    }
}
