package com.vutheanh.gameemuandroid.data.skins

import com.squareup.moshi.Moshi
import com.vutheanh.gameemuandroid.core.network.GameDownloader
import com.vutheanh.gameemuandroid.data.remote.*
import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.ByteString.Companion.encodeUtf8
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class SkinCatalogSyncTest {
    @get:Rule val tmp = TemporaryFolder()
    private val adapter = Moshi.Builder().build().adapter(SkinCatalog::class.java)
    private val payload = "test"
    private val sha = payload.encodeUtf8().sha256().hex()
    private val bundled by lazy {
        parseSkin(File("src/main/assets/skins/gba_01/info.json").readBytes(), "gba_01", true)
    }
    private fun entry(name: String = bundled.name, id: String = bundled.id) = CatalogSkin(
        id, name, "GBA", "com.retrogame.gameclassic.emuconsole.game.gba", bundled.version + 1,
        mapOf("standard" to SkinVariant(id, "skins/GBA/$name/$name.gemskin", 4, sha))
    )
    private fun json(vararg rows: CatalogSkin) = adapter.toJson(SkinCatalog(1, rows.toList()))

    private fun client(reply: (Request) -> String) = GameDownloader(
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            Response.Builder().code(200).request(request).protocol(Protocol.HTTP_1_1)
                .message("ok").body(reply(request).toResponseBody()).build()
        }.build(), allowRedirects = false
    )

    @Test fun catalogRejectsTraversalDuplicateAndInconsistentTypes() {
        val valid = entry()
        assertEquals(valid, decodeCatalog(json(valid)).single())
        for (bad in listOf(json(valid, valid), json(valid.copy(version = 0)),
            json(valid.copy(gameTypeIdentifier = "other")), json(valid).replace("skins/GBA/", "skins/../"),
            json(valid).replace(sha, "xyz"), json(valid).replace("skins/GBA/", "https://example.org/"))) {
            assertTrue(runCatching { decodeCatalog(bad) }.isFailure)
        }
    }

    @Test fun offlineCatalogCannotDowngradeOrReplaceAnImport() {
        assertFalse(entry().needsUpdate(bundled.copy(builtIn = false), false))
        assertFalse(entry().needsUpdate(bundled.copy(version = bundled.version + 2), true))
        val changed = entry().copy(version = bundled.version)
        assertTrue(changed.needsUpdate(bundled, false))
        assertFalse(changed.needsUpdate(bundled, true))
        val same = bundled.copy(version = entry().version, sourceHash = sha)
        assertFalse(entry().needsUpdate(same, false))
        assertTrue(entry().needsUpdate(null, false))
    }

    @Test fun verifiedDeltaOnlyAndFallbackToLastGoodCatalog() = runTest {
        val sync = SkinCatalogSync(tmp.root)
        val current = entry().copy(version = bundled.version,
            variants = mapOf("standard" to entry().standard.copy(sha256 = bundled.sourceHash)))
        val added = entry("gba_99", "app.test.gba.new")
        val requests = mutableListOf<String>()
        val client = client {
            assertNull(it.header("Authorization"))
            assertNull(it.header("Cookie"))
            requests += it.url.toString()
            if (it.url.encodedPath.endsWith("catalog.json")) json(current, added) else payload
        }
        val installed = mutableListOf<ControllerSkin>()
        val result = sync.synchronize(client, { listOf(bundled) }) { row, archive ->
            assertEquals(added, row)
            assertEquals(payload, archive.readText())
            installed += bundled.copy(id = row.id, name = row.name, version = row.version, sourceHash = row.checksum)
        }
        assertEquals(SyncResult(1, 0, false), result)
        assertEquals(listOf(SKIN_CDN + "catalog.json", added.url), requests)
        assertTrue(added.url.endsWith("?revision=" + added.version + "-" + sha))
        val offline = client { throw IOException() }
        val cached = sync.synchronize(offline, { listOf(bundled) + installed }) { _, _ -> fail() }
        assertEquals(SyncResult(0, 0, true), cached)
        assertFalse(File(tmp.root, "skin-update.part").exists())
    }

    @Test fun corruptAndTruncatedDownloadsNeverReplaceAWorkingSkinOrBlockOtherEntries() = runTest {
        val sync = SkinCatalogSync(tmp.root)
        for (bad in listOf("bad!", "abc", "longer")) {
            val valid = entry("gba_99", "app.test.gba.new")
            val client = client {
                when {
                    it.url.encodedPath.endsWith("catalog.json") -> json(entry(), valid)
                    it.url.encodedPath.endsWith("gba_01.gemskin") -> bad
                    else -> payload
                }
            }
            val result = sync.synchronize(client, { listOf(bundled) }) { row, _ -> assertEquals(valid.id, row.id) }
            assertEquals(SyncResult(1, 1, false), result)
        }
    }

    @Test fun archiveMustMatchTheCatalogIdentifierNameAndSystem() {
        val info = File("src/main/assets/skins/gba_01/info.json").readBytes()
        for (bad in listOf(entry().copy(id = "other"), entry().copy(name = "gba_99"),
            entry().copy(gameTypeIdentifier = "other"))) {
            assertThrows(IllegalArgumentException::class.java) { parseSkin(info, "test", false, expected = bad) }
        }
    }
}
