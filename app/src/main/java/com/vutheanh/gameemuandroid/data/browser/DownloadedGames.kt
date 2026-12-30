package com.vutheanh.gameemuandroid.data.browser

import com.vutheanh.gameemuandroid.domain.model.isSkinFile
import com.vutheanh.gameemuandroid.data.RomFiles
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import com.vutheanh.gameemuandroid.core.model.Console
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.CheckedInputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

private const val MIB = 1024L * 1024
private const val MAX_ARCHIVE = 512 * MIB

internal fun downloadLimit(name: String): Long {
    val ext = name.substringAfterLast('.', "")
    if (isSkinFile(name)) return com.vutheanh.gameemuandroid.data.skins.MAX_SKIN_BYTES
    if (ext.equals("zip", true)) return MAX_ARCHIVE
    return (Console.forExtension(ext)?.maxMiB ?: throw IOException()) * MIB
}

internal fun RomFiles.importDownloaded(file: File, filename: String): ImportReport {
    var report = ImportReport()
    fun addOne(name: String, open: () -> InputStream) {
        report = try {
            if (open().use { add(name, it) }) report.copy(added = report.added + 1)
            else report.copy(duplicates = report.duplicates + 1)
        } catch (_: IOException) {
            report.copy(rejected = report.rejected + 1)
        }
    }
    if (!filename.endsWith(".zip", true)) {
        addOne(filename) { file.inputStream() }
        return report
    }
    ZipFile(file).use { zip ->
        if (zip.size() > 512) throw IOException()
        val games = zip.entries().asSequence().filter {
            !it.isDirectory && Console.forExtension(it.name.substringAfterLast('.', "")) != null
        }.toList()
        if (games.isEmpty() || games.size > 32) throw IOException()
        var remaining = MAX_ARCHIVE
        for (entry in games) {
            val path = entry.name.replace('\\', '/')
            val name = path.substringAfterLast('/')
            if (path.startsWith('/') || ".." in path.split('/') || ':' in path ||
                name.startsWith('.') || name.any { Character.getType(it) == Character.FORMAT.toInt() } ||
                entry.size !in 1..minOf(remaining, downloadLimit(name))) {
                report = report.copy(rejected = report.rejected + 1)
                continue
            }
            remaining -= entry.size
            addOne(name) { CheckedEntry(zip.getInputStream(entry), entry) }
        }
    }
    return report
}

// RomFiles verifies the header and atomically publishes only after reading EOF.
private class CheckedEntry(input: InputStream, private val entry: ZipEntry) :
    CheckedInputStream(input, CRC32()) {
    private var actual = 0L

    override fun read(buffer: ByteArray, off: Int, len: Int): Int {
        val count = super.read(buffer, off, len)
        if (count > 0) actual += count
        if (actual > entry.size ||
            (count < 0 && (actual != entry.size || checksum.value != entry.crc))) throw IOException()
        return count
    }
}
