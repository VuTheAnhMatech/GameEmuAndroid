package com.vutheanh.gameemuandroid.data

import java.io.File
import kotlin.system.measureNanoTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RomLookupBenchmarkTest {
    @get:Rule val directory = TemporaryFolder()

    @Test fun compareFullListingAndSingleGameLookup() {
        val root = directory.root
        val roms = directory.newFolder("roms")
        val saves = directory.newFolder("saves")
        var count = 0
        for (size in listOf(100, 500, 1000)) {
            while (count < size) {
                val id = (++count).toString(16).padStart(64, '0')
                File(roms, "$id.gba").writeBytes(ByteArray(192).apply { this[0xb2] = 0x96.toByte() })
                File(roms, "$id.title").writeText("Game $count")
                File(saves, "$id.0.state").writeText("checkpoint")
            }
            val files = RomFiles(root)
            val expected = files.list()[size / 2]
            val full = medianMicros { assertEquals(expected, RomFiles(root).list().find { it.id == expected.id }) }
            val cold = medianMicros { assertEquals(expected, RomFiles(root).game(expected.id)) }
            val warm = medianMicros { assertEquals(expected, files.game(expected.id)) }
            println("ROM lookup ($size games), median us: full=$full cold=$cold warm=$warm")
        }
    }

    private fun medianMicros(action: () -> Unit): Long {
        action()
        return List(7) { measureNanoTime(action) }.sorted()[3] / 1000
    }
}
