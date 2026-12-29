package com.vutheanh.gameemuandroid.data.browser

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.vutheanh.gameemuandroid.data.RomFiles
import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DownloadedGamesTest {
    @get:Rule val tmp = TemporaryFolder()
    private val rom = ByteArray(256).apply { this[0xb2] = 0x96.toByte() }

    @Test fun historyPersistsOnlyLast60DistinctPages() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(tmp.root, "app.preferences_pb")
        }
        val history = BrowserHistory(store)
        repeat(61) { history.record(BrowserVisit("https://test/$it", "Page $it", it.toLong())) }
        history.record(BrowserVisit("https://test/4", "Latest", 66))
        val visits = BrowserHistory(store).visits.first()
        assertEquals(60, visits.size)
        assertEquals("Latest", visits.first().title)
        assertEquals("Page 1", visits.last().title)
        history.remove(visits.first().url)
        assertEquals(59, history.visits.first().size)
        history.remove(null)
        assertTrue(history.visits.first().isEmpty())
    }

    @Test fun singleFileUsesTheExistingHashAndHeaderChecks() {
        val library = RomFiles(tmp.root)
        val temp = tmp.newFile().apply { writeBytes(rom) }
        assertEquals(ImportReport(1), library.importDownloaded(temp, "demo.gba"))
        assertEquals(ImportReport(duplicates = 1), library.importDownloaded(temp, "copy.gba"))
        temp.writeBytes(ByteArray(256))
        assertEquals(ImportReport(rejected = 1), library.importDownloaded(temp, "bad.gba"))
        assertEquals("demo", library.list().single().title)
    }

    @Test fun zipImportsValidGamesAndSkipsDuplicatesAndUnsafePaths() {
        val library = RomFiles(tmp.root)
        val zip = archive("one/demo.gba" to rom, "two.gba" to rom.copyOf(300), "copy.gba" to rom,
            "bad.gba" to ByteArray(256), "../evil.gba" to rom, "/absolute.gba" to rom,
            "note.txt" to rom, "other.zip" to rom)
        assertEquals(ImportReport(2, 1, 3), library.importDownloaded(zip, "pack.ZIP"))
        assertEquals(setOf("demo", "two"), library.list().map { it.title }.toSet())
    }

    @Test fun tooManyRomsRejectedBeforePublication() {
        val library = RomFiles(tmp.root)
        val zip = archive(*Array(33) { "$it.gba" to rom })
        assertThrows(IOException::class.java) { library.importDownloaded(zip, "pack.zip") }
        assertTrue(library.list().isEmpty())
    }

    @Test fun corruptCentralDirectoryChecksumCannotPublish() {
        val library = RomFiles(tmp.root)
        val zip = archive("demo.gba" to rom)
        val bytes = zip.readBytes()
        val offset = bytes.indices.first { bytes[it] == 80.toByte() && bytes[it + 2] == 1.toByte() }
        bytes[offset + 16] = bytes[offset + 16].inc()
        zip.writeBytes(bytes)
        assertEquals(ImportReport(rejected = 1), library.importDownloaded(zip, "test.zip"))
        assertTrue(library.list().isEmpty())
    }

    private fun archive(vararg entries: Pair<String, ByteArray>): File = tmp.newFile().apply {
        ZipOutputStream(outputStream()).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }
}
