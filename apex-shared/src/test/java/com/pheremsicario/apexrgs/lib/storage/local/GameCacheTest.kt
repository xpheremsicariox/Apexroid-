package com.pheremsicario.apexrgs.lib.storage.local

import com.pheremsicario.apexrgs.lib.game.GameLoaderError
import com.pheremsicario.apexrgs.lib.game.GameLoaderException
import com.pheremsicario.apexrgs.lib.library.StorageFilesMerger
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.random.Random

class GameCacheTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val cache by lazy { GameCache(folder.root) }
    private val source = RomSource("content://a/game", "game.gba", 3, 10)
    private val bytes = byteArrayOf(1, 2, 3)

    @Test
    fun insufficientSpaceFailsBeforeReadingTheDisc() {
        val disc = source.copy(name = "game.iso", size = Long.MAX_VALUE)
        val exception =
            assertThrows(GameLoaderException::class.java) {
                cache.prepare(listOf(disc)) { error("Opened disc") }
            }
        assertEquals(GameLoaderError.InsufficientSpace, exception.error)
    }

    @Test
    fun warmLaunchReusesCompleteCopyAndRefreshesRecency() {
        val file = cache.prepare(listOf(source)) { bytes.inputStream() }.single()
        assertTrue(file.setLastModified(1000))
        val hit = cache.prepare(listOf(source)) { error("Reopened source") }.single()
        assertEquals(file, hit)
        assertTrue(hit.lastModified() > 1000)
        hit.writeBytes(byteArrayOf(1))
        val repaired = cache.prepare(listOf(source)) { bytes.inputStream() }.single()
        assertArrayEquals(bytes, repaired.readBytes())
    }

    @Test
    fun sameNamesAndReplacedSourcesAreIndependent() {
        val first = cache.prepare(listOf(source)) { bytes.inputStream() }.single()
        for (changed in listOf(
            source.copy(uri = "content://b/game"),
            source.copy(modified = 11),
            source.copy(size = 0),
        )) {
            val second = cache.prepare(listOf(changed)) { bytes.reversedArray().inputStream() }.single()
            assertNotEquals(first, second)
            assertArrayEquals(bytes.reversedArray(), second.readBytes())
        }
        assertArrayEquals(bytes, first.readBytes())
    }

    @Test
    fun multiDiscFilesStayTogetherAndMissingTrackCanBeRetried() {
        val cue = source.copy(name = "disc.cue")
        val track = source.copy(name = "track.bin", uri = "content://a/track")
        val group = listOf(cue, track)
        assertThrows(IOException::class.java) {
            cache.prepare(group) { if (it == cue.uri) bytes.inputStream() else null }
        }
        val files =
            cache.prepare(group) {
                assertEquals(track.uri, it)
                bytes.inputStream()
            }
        assertEquals(listOf("disc.cue", "track.bin"), files.map { it.name })
        assertEquals(files.first().parentFile, files.last().parentFile)
    }

    @Test
    fun dreamcastPlaylistAndDiscPathsResolveToCachedSiblings() {
        val original =
            linkedMapOf(
                "game.m3u" to "\uFEFF#EXTM3U\r\nsub/DISC.GDI\r\nsecond.cue\r\n",
                "Disc.gdi" to "2\n1 0 4 2352 \"tracks\\TRACK 01.BIN\" 12\n2 600 0 2352 TRACK02.RAW 0\n",
                "Track 01.bin" to "data",
                "track02.raw" to "audio",
                "Second.cue" to "REM OTHER.BIN\nFILE \"../OTHER.BIN\" BINARY\n  TRACK 01 MODE1/2352\n",
                "other.bin" to "more data",
            )
        val groups =
            StorageFilesMerger.groupFiles(original.keys.toList(), { it }) {
                original.getValue(it).byteInputStream()
            }
        val names = listOf("game.m3u") + groups.groups.getValue("game.m3u")
        val sources = names.map { RomSource(it, it, original.getValue(it).toByteArray().size.toLong(), 1) }
        val files = cache.prepareDreamcast(sources) { original.getValue(it).byteInputStream() }
        val dir = files.first().parentFile!!
        assertEquals("#EXTM3U\r\nDisc.gdi\r\nSecond.cue\r\n", files.first().readText())
        assertEquals(
            "2\n1 0 4 2352 \"Track 01.bin\" 12\n2 600 0 2352 track02.raw 0\n",
            dir.resolve("Disc.gdi").readText(),
        )
        assertEquals(
            "REM OTHER.BIN\nFILE \"other.bin\" BINARY\n  TRACK 01 MODE1/2352\n",
            dir.resolve("Second.cue").readText(),
        )
        assertEquals("audio", dir.resolve("track02.raw").readText())
        val warm =
            cache.prepareDreamcast(sources) {
                assertTrue(it.endsWith(".m3u") || it.endsWith(".gdi") || it.endsWith(".cue"))
                original.getValue(it).byteInputStream()
            }
        assertEquals(files, warm)
    }

    @Test
    fun dreamcastLocalFilesStayUntouchedAndOldSameLengthCacheIsRepaired() {
        val disc = folder.newFile("disc.gdi")
        val track = folder.newFile("track.bin").apply { writeText("data") }
        val good = "1\n1 0 4 2352 track.bin 0\n"
        val bad = good.replace("track.bin", "TRACK.BIN")
        disc.writeText(bad)
        val local = listOf(disc, track)
        val sources = local.map { RomSource(it.path, it.name, it.length(), 1) }
        val open = { path: String -> local.single { it.path == path }.inputStream() }
        val stale = cache.prepare(sources, open).first()
        val staged = cache.prepareDreamcast(sources, local, open).first()
        assertEquals(stale, staged)
        assertEquals(good, staged.readText())
        assertEquals(bad, disc.readText())
        disc.writeText(good)
        assertEquals(local, cache.prepareDreamcast(sources, local, open))
    }

    @Test
    fun shortEmptyAndInterruptedCopiesAreNeverPublished() {
        for (data in listOf(byteArrayOf(), byteArrayOf(1))) {
            assertThrows(IOException::class.java) { cache.prepare(listOf(source)) { data.inputStream() } }
        }
        val broken =
            object : ByteArrayInputStream(bytes) {
                override fun read(
                    buffer: ByteArray,
                    offset: Int,
                    length: Int,
                ): Int {
                    if (pos > 0) throw IOException("Disconnected")
                    return super.read(buffer, offset, 1)
                }
            }
        assertThrows(IOException::class.java) { cache.prepare(listOf(source)) { broken } }
        assertTrue(folder.root.walk().none { it.isFile })
        assertArrayEquals(bytes, cache.prepare(listOf(source)) { bytes.inputStream() }.single().readBytes())
    }

    @Test
    fun missingOrDamagedArchiveEntryCannotPoisonNextLaunch() {
        val zipped = source.copy(zipped = true)
        val archive = archive(source.name, bytes)
        assertThrows(IOException::class.java) {
            cache.prepare(listOf(zipped.copy(name = "missing.gba"))) { archive.inputStream() }
        }
        assertThrows(IOException::class.java) {
            cache.prepare(listOf(zipped)) { archive.copyOf(40).inputStream() }
        }
        // ZipOutputStream puts the checksum in the data descriptor after the compressed payload.
        val corrupted = archive.clone()
        val descriptor =
            (0..archive.size - 4).first { index ->
                archive[index] == 0x50.toByte() && archive[index + 1] == 0x4b.toByte() &&
                    archive[index + 2] == 7.toByte() && archive[index + 3] == 8.toByte()
            }
        corrupted[descriptor + 4] = (corrupted[descriptor + 4].toInt() xor 1).toByte()
        assertThrows(IOException::class.java) { cache.prepare(listOf(zipped)) { corrupted.inputStream() } }
        assertTrue(folder.root.walk().none { it.isFile })
        assertArrayEquals(bytes, cache.prepare(listOf(zipped)) { archive.inputStream() }.single().readBytes())
    }

    @Test
    fun bufferedZipExtractionReducesSourceReadsAndCacheHitNeedsNone() {
        val zipped = source.copy(name = "folder/game.gba", zipped = true)
        val data = Random(31).nextBytes(1024 * 1024)
        val archive = archive(zipped.name, data)
        val baseline = CountingStream(archive)
        ZipInputStream(baseline).use {
            assertEquals(zipped.name, it.nextEntry.name)
            assertArrayEquals(data, it.readBytes())
        }
        val buffered = CountingStream(archive)
        val file = cache.prepare(listOf(zipped)) { buffered }.single()
        assertEquals("game.gba", file.name)
        assertArrayEquals(data, file.readBytes())
        println("ZIP source reads for 1 MiB: ${baseline.reads} unbuffered, ${buffered.reads} buffered")
        assertTrue(buffered.reads * 10 < baseline.reads)
        assertEquals(file, cache.prepare(listOf(zipped)) { error("Reopened ZIP") }.single())
    }

    @Test
    fun rawNamesCannotEscapeTheirGameDirectory() {
        for (name in listOf("../other", "/absolute", ".", "..", "")) {
            assertThrows(IOException::class.java) {
                cache.prepare(listOf(source.copy(name = name))) { error("Unsafe name") }
            }
        }
    }

    private fun archive(
        name: String,
        data: ByteArray,
    ): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use {
            it.putNextEntry(ZipEntry(name))
            it.write(data)
        }
        return output.toByteArray()
    }

    private class CountingStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var reads = 0

        override fun read(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ): Int {
            reads++
            return super.read(buffer, offset, length)
        }
    }
}
