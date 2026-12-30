package com.vutheanh.gameemuandroid.data

import java.io.File
import java.io.IOException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RomFilesTest {
    @get:Rule val directory = TemporaryFolder()
    private val root get() = directory.root
    private fun rom(value: Int) = ByteArray(256).apply {
        this[0] = value.toByte()
        this[0xB2] = 0x96.toByte()
    }

    @Test fun gamesSurviveSwitchingAndRecreationAndDuplicatesHaveOneCard() {
        val files = RomFiles(root)
        assertTrue(files.add("First.GBA", rom(1).inputStream()))
        val first = files.list().single()
        assertFalse(files.add("Duplicate.gba", rom(1).inputStream()))
        assertTrue(files.add("Second.gba", rom(2).inputStream()))
        val second = files.list().single { it.id != first.id }
        files.remember(files.read(first.id))
        assertEquals(first.id, files.list().first().id)
        files.remember(files.read(second.id))
        val catalog = RomFiles(root)
        assertEquals(2, catalog.list().size)
        assertEquals("First", catalog.list().first { it.id == first.id }.title)
        assertArrayEquals(rom(1), catalog.read(first.id).file.readBytes())
        assertArrayEquals(rom(2), catalog.read(second.id).file.readBytes())
        assertNotEquals(first.position, second.position)
    }

    @Test fun discoversLegacyCartridgeAndSaveWithoutMovingEither() {
        val old = File(root, "last.gba").apply { writeBytes(rom(1)) }
        val files = RomFiles(root)
        val game = files.list().single()
        val save = File(root, "saves/${game.id}.state")
        save.parentFile!!.mkdirs()
        save.writeText("old")
        assertFalse(files.add("Recovered.gba", rom(1).inputStream()))
        assertTrue(files.add("New.gba", rom(2).inputStream()))
        files.remember(files.read(files.list().first { it.id != game.id }.id))
        val entry = RomFiles(root).list().first { it.id == game.id }
        assertEquals(-1L, entry.resumeSlot)
        assertEquals("Recovered", entry.title)
        assertTrue(old.exists())
        assertEquals("old", save.readText())
    }

    @Test fun savesStayIsolatedEvenAfterRemovalAndReimport() {
        val files = RomFiles(root)
        files.add("One.gba", rom(1).inputStream())
        files.add("Two.gba", rom(2).inputStream())
        val (one, two) = files.list()
        val saves = File(root, "saves").apply { mkdirs() }
        File(saves, "${one.id}.0.state").writeText("auto")
        File(saves, "${one.id}.25.state").writeText("manual")
        File(saves, "${one.id}.25.jpg").writeText("image")
        File(saves, "${one.id}.42.state.tmp").writeText("interrupted")
        File(saves, "${two.id}.25.state").writeText("other")
        files.editSave(one.id, 25, "Checkpoint")
        val states = files.list().first { it.id == one.id }.saves
        assertEquals(2, states.size)
        assertTrue(states.single { it.name == "Checkpoint" }.thumbnail!!.exists())
        files.editSave(one.id, 25, null)
        assertFalse(File(saves, "${one.id}.25.jpg").exists())
        assertTrue(File(saves, "${two.id}.25.state").exists())
        files.remove(setOf(one.id, two.id))
        assertTrue(files.list().isEmpty())
        assertTrue(files.add("Back.gba", rom(if (one.title == "One") 1 else 2).inputStream()))
        assertEquals(0L, files.list().single().resumeSlot)
    }

    @Test fun resumeUsesAutomaticThenLegacyEvenIfManualOrQuickSaveIsNewer() {
        val files = RomFiles(root)
        files.add("test.gba", rom(7).inputStream())
        val id = files.list().single().id
        val dir = File(root, "saves").apply { mkdirs() }
        val old = File(dir, "$id.state").apply { writeText("legacy") }
        val auto = File(dir, "$id.0.state").apply { writeText("automatic") }
        File(dir, "$id.42.state").writeText("manual")
        File(dir, "$id.${Long.MAX_VALUE}.state").writeText("quick")
        assertEquals(0L, files.list().single().resumeSlot)
        assertTrue(auto.delete())
        assertEquals(-1L, files.list().single().resumeSlot)
        assertTrue(old.delete())
        assertNull(files.list().single().resumeSlot)
        assertEquals(2, files.list().single().saves.size)
    }

    @Test fun rejectsBadInputsAndCannotUseLabelsAsPaths() {
        val files = RomFiles(root)
        assertThrows(IOException::class.java) { files.add("bad.gba", byteArrayOf(1).inputStream()) }
        assertThrows(IOException::class.java) { files.add("bad.zip", rom(1).inputStream()) }
        assertTrue(files.list().isEmpty())
        files.add("../outside.gba", rom(1).inputStream())
        assertFalse(File(root, "outside.gba").exists())
        assertThrows(IOException::class.java) { files.read("../outside") }
        assertThrows(IOException::class.java) { files.editSave("../outside", 0, null) }
        val game = files.list().single()
        files.read(game.id).file.writeBytes(rom(3))
        assertThrows(IOException::class.java) { files.read(game.id) }
        assertTrue(File(root, "roms").listFiles()!!.none { it.extension == "part" })
    }
}
