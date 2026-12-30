package com.vutheanh.gameemuandroid.data

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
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

    @Test fun invalidSaveDirectoryIsNotAnEmptyHistory() {
        val files = RomFiles(root)
        files.add("First.gba", rom(1).inputStream())
        val game = files.list().single()
        assertTrue(game.saves.isEmpty())
        directory.newFile("saves")
        assertThrows(IOException::class.java) { files.list() }
        assertThrows(IOException::class.java) { files.game(game.id) }
    }

    @Test fun slowImportDoesNotBlockPlaybackOrPublishDuplicates() {
        val files = RomFiles(root)
        files.add("First.gba", rom(1).inputStream())
        val cart = files.read(files.list().single().id)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val input = object : ByteArrayInputStream(rom(2)) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                started.countDown()
                check(release.await(10, TimeUnit.SECONDS))
                return super.read(buffer, offset, length)
            }
        }
        val workers = Executors.newFixedThreadPool(2)
        try {
            val slow = workers.submit<Boolean> { files.add("Slow.gba", input) }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val other = workers.submit<Boolean> {
                files.remember(cart)
                assertEquals(cart.digest, files.list().single().id)
                files.add("Fast.gba", rom(2).inputStream())
            }
            assertTrue(other.get(5, TimeUnit.SECONDS))
            release.countDown()
            assertFalse(slow.get(5, TimeUnit.SECONDS))
            assertEquals(setOf("First", "Fast"), files.list().map { it.title }.toSet())
            assertFalse(root.walk().any { it.extension == "part" })
        } finally {
            release.countDown()
            workers.shutdownNow()
            workers.awaitTermination(5, TimeUnit.SECONDS)
        }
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

    @Test fun indexedLookupPreservesAccessOrderAfterImportsPlaybackAndRemoval() {
        val files = RomFiles(root)
        files.add("First.gba", rom(1).inputStream())
        val first = files.list().single()
        files.add("Second.gba", rom(2).inputStream())
        val before = RomFiles(root).list()
        val second = before.single { it.id != first.id }
        assertEquals(before.single { it.id == first.id }, files.game(first.id))
        files.remember(files.read(first.id))
        assertEquals(first.id, files.list().first().id)
        assertEquals(before.associate { it.id to it.position }, files.list().associate { it.id to it.position })
        assertEquals(files.list(), RomFiles(root).list())
        files.remove(setOf(first.id))
        assertNull(files.game(first.id))
        assertEquals(1, files.game(second.id)?.position)
        assertTrue(files.add("Reimported.gba", rom(1).inputStream()))
        assertEquals("Reimported", files.game(first.id)?.title)
        assertEquals(RomFiles(root).list(), files.list())
    }

    @Test fun indexedGameSeesNativeCheckpointsAndEditsWithoutReloadingOtherGames() {
        val files = RomFiles(root)
        files.add("Test.gba", rom(1).inputStream())
        val game = files.list().single()
        val saves = File(root, "saves").apply { mkdirs() }
        val checkpoint = File(saves, "${game.id}.0.state").apply { writeText("first") }
        assertEquals(0L, files.game(game.id)?.resumeSlot)
        files.editSave(game.id, 0, "Round one")
        assertEquals("Round one", files.game(game.id)?.saves?.single()?.name)
        checkpoint.writeBytes(byteArrayOf())
        assertEquals(game, files.game(game.id))
        checkpoint.writeText("next")
        assertEquals(files.list().single(), files.game(game.id))
        files.editSave(game.id, 0, null)
        assertEquals(game, files.game(game.id))
        assertNull(files.game("../outside"))
    }

    @Test fun duplicateUpdatesMissingLegacyTitleWithoutAddingAnotherEntry() {
        File(root, "last.gba").writeBytes(rom(4))
        val files = RomFiles(root)
        val old = files.list().single()
        assertFalse(files.add("Recovered.gba", rom(4).inputStream()))
        assertEquals(old.copy(title = "Recovered"), files.game(old.id))
        assertEquals(files.game(old.id), files.list().single())
    }
}
