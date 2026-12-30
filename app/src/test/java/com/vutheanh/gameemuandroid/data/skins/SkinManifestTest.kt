package com.vutheanh.gameemuandroid.data.skins

import com.vutheanh.gameemuandroid.domain.model.*
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.core.model.Key
import com.vutheanh.gameemuandroid.utils.images
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException

class SkinManifestTest {
    private val root = File("src/main/assets/skins")
    private val skins by lazy {
        root.listFiles()!!.filter { it.isDirectory }.map { folder ->
            try {
                parseSkin(File(folder, "info.json").readBytes(), folder.name, true)
            } catch (e: Exception) {
                throw AssertionError(folder.name, e)
            }
        }
    }

    @Test fun allShippedLayoutsHaveArtworkAndControls() {
        assertEquals(42, skins.map { it.id }.distinct().size)
        assertEquals(28, skins.count { !it.standard && !it.recovery })
        for (skin in skins) {
            val dir = File(root, skin.folder)
            skin.images().forEach { assertTrue(skin.folder + "/" + it, File(dir, it).length() > 0) }
            for (layout in listOfNotNull(skin.portrait, skin.landscape)) {
                assertTrue(skin.folder, layout.buttons.any { it.action == SkinAction.Menu })
                assertTrue(File(dir, layout.background.removeSuffix(".webp") + "-card.webp").isFile)
                assertEquals(if (skin.system == Console.DS) 2 else 1, layout.screens.size)
                assertTrue(layout.screens.all { it.x >= 0f && it.y >= 0f && it.width > 0 && it.height > 0 })
            }
        }
    }

    @Test fun favoritesAndMissingOrientationDoNotReplacePreferredSkin() {
        val skin = skins.single { it.folder == "gba_04" }
        val library = SkinLibrary(skins, setOf(skin.id), mapOf(Console.GBA to skin.id))
        assertEquals(skin, library.playable(Console.GBA, false))
        assertEquals(skin, library.previewFor(skin, false))
        assertTrue(library.previewFor(skin, true)!!.recovery)
        assertTrue(library.previewFor(skins.single { it.folder == "gbc_05" }, true)!!.recovery)
        assertTrue(library.playable(Console.GBA, true)!!.recovery)
        assertEquals(skin, library.selected(Console.GBA))
        assertEquals(listOf(skin), library.list(Console.GBA, true))
        assertTrue(library.list(Console.GBA, false).none { it.recovery })
        assertTrue(library.selected(Console.GENESIS)!!.standard)
    }

    @Test fun remoteIndicesMatchIosBeforePinningFilteringOrChangingOrientation() {
        val preferred = skins.single { it.folder == "gba_04" }
        val library = SkinLibrary(skins.reversed(), setOf(preferred.id), mapOf(Console.GBA to preferred.id))
        assertEquals(SkinLibrary(skins).positions, library.positions)
        assertEquals(35, library.positions.size)
        assertEquals(5, library.positions.getValue(preferred.id))
        assertEquals(preferred, library.list(Console.GBA, true).single())
        assertEquals(listOf("gba_04", "gba_01", "gba_02", "gba_standard", "gba_03"),
            library.list(Console.GBA, false).map { it.folder })
        for (system in skinSystems) {
            val standard = skins.single { it.system == system && it.standard }
            val index = when (system) {
                Console.GENESIS -> 1
                Console.DS -> 5
                else -> 3
            }
            assertEquals(index, library.positions.getValue(standard.id))
            assertTrue(skins.none { it.recovery && it.id in library.positions })
        }
    }

    @Test fun mappedButtonsUseTheSameIdsAsThePlayer() {
        assertEquals(Key.Y, skinKey(Console.GENESIS, "a"))
        assertEquals(Key.SELECT, skinKey(Console.N64, "z"))
        assertEquals(Key.C_RIGHT, skinKey(Console.N64, "cRight"))
        assertEquals(Key.L, skinKey(Console.SNES, "l1"))
        val gba = skins.single { it.folder == "gba_01" }.portrait!!
        val a = gba.buttons.first { it.keys == setOf(Key.A) }
        assertEquals(a, gba.buttonAt(a.frame.x + a.frame.width / 2, a.frame.y + a.frame.height / 2))
        assertTrue(gba.layers.any { Key.A in it.pressed })
    }

    @Test fun invalidManifestAndOversizeDataAreRejected() {
        assertThrows(IOException::class.java) { parseSkin("{}".toByteArray(), "bad", false) }
        assertThrows(IOException::class.java) { ByteArray(5).inputStream().copySkin(java.io.ByteArrayOutputStream(), 4) }
    }

    @Test fun shippedIndexCoversAllConsolesAndOnlyVisibleSkinsAreOffered() {
        val folders = File(root, "index.txt").readLines()
        assertEquals(skins.map { it.folder }.sorted(), folders.sorted())
        val library = SkinLibrary(skins)
        assertEquals(35, skinSystems.sumOf { library.list(it, false).size })
        for (system in skinSystems) {
            val selected = library.selected(system)!!
            assertEquals(selected, library.list(system, false).first())
            assertTrue(selected.standard || selected.folder.endsWith("_01"))
            assertTrue(skins.single { it.system == system && it.recovery }.landscape != null)
            val different = library.list(system, false).last()
            val updated = library.copy(preferred = mapOf(system to different.id))
            assertEquals(different, updated.list(system, false).first())
            assertTrue(updated.list(system, true).isEmpty())
        }
    }

    @Test fun browserRecognizesSkinNamesAndAppliesTheSkinLimit() {
        val url = "https://example.org/test.GEMSKIN?version=2"
        val file = com.vutheanh.gameemuandroid.utils.downloadRequest(url, null, -1)!!
        assertEquals("test.GEMSKIN", file.filename)
        assertEquals(MAX_SKIN_BYTES, com.vutheanh.gameemuandroid.data.browser.downloadLimit(file.filename))
        val header = "attachment; filename=sample.deltaskin"
        val fromHeader = com.vutheanh.gameemuandroid.utils.downloadRequest("https://example.org/download", header, 10)!!
        assertEquals("sample.deltaskin", fromHeader.filename)
        assertFalse(isSkinFile("sample.gemskin.zip"))
    }

    @Test fun archivePathsCannotEscapeTheImportFolder() {
        val dir = java.nio.file.Files.createTempDirectory("skin-test").toFile()
        try {
            val archive = File(dir, "test.gemskin")
            java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
                for (name in listOf("info.json", "../escape")) {
                    zip.putNextEntry(java.util.zip.ZipEntry(name))
                    zip.write("{}".toByteArray())
                    zip.closeEntry()
                }
            }
            val folder = File(dir, "import").apply { mkdir() }
            assertThrows(IllegalArgumentException::class.java) { unpackSkin(archive, folder, emptyList()) }
            assertFalse(File(dir, "escape").exists())
            assertTrue(folder.listFiles()!!.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
