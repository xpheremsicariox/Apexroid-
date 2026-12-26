package com.pheremsicario.apexrgs.lib.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class StorageFilesMergerTest {
    @Test
    fun readsEachManifestOnceAndKeepsPlaylistOrder() {
        val files = listOf("b.bin", "b.CUE", "a.bin", "a.cue", "game.M3U", "other.nes")
        val reads = mutableListOf<String>()
        val groups =
            StorageFilesMerger.groupFiles(files, { it }) { name ->
                reads.add(name)
                when (name) {
                    "game.M3U" -> "\uFEFF#EXTM3U\r\na.cue\r\n\r\n# Disc 2\nb.CUE\n"
                    "b.CUE" -> "  file \"b.bin\" BINARY"
                    "a.cue" -> "FILE \"a.bin\" BINARY\n  TRACK 01 MODE1/2352"
                    else -> error("Unexpected read")
                }.byteInputStream()
            }
        assertEquals(listOf("b.CUE", "a.cue", "game.M3U"), reads)
        assertEquals(setOf("game.M3U", "other.nes"), groups.groups.keys)
        assertEquals(listOf("a.cue", "a.bin", "b.CUE", "b.bin"), groups.groups["game.M3U"])
    }

    @Test
    fun unquotedCueReferencesAreGrouped() {
        val groups =
            StorageFilesMerger.groupFiles(listOf("game.cue", "game.bin"), { it }) {
                "FILE game.bin BINARY\n  TRACK 01 MODE1/2352".byteInputStream()
            }
        assertEquals(setOf("game.cue"), groups.groups.keys)
        assertEquals(listOf("game.bin"), groups.groups["game.cue"])
    }

    @Test
    fun incompletePlaylistDoesNotHideAPlayableDisc() {
        val groups =
            StorageFilesMerger.groupFiles(listOf("game.m3u", "first.chd"), { it }) {
                "first.chd\nmissing.chd".byteInputStream()
            }
        assertEquals(setOf("first.chd"), groups.groups.keys)
    }

    @Test
    fun unavailableManifestAbortsTheListing() {
        assertThrows(IOException::class.java) {
            StorageFilesMerger.groupFiles(listOf("game.cue", "data.bin"), { it }) { null }
        }
    }

    @Test
    fun cueReferenceCaseAndPathMismatchStillGroups() {
        // Windows-written cue: uppercase name + folder prefix, phone
        // file is lowercase beside the cue.
        val result =
            StorageFilesMerger.groupFiles(listOf("game.cue", "game.bin"), { it }) {
                "FILE \"discs\\GAME.BIN\" BINARY\n  TRACK 01 MODE1/2352".byteInputStream()
            }
        assertEquals(setOf("game.cue"), result.groups.keys)
        assertEquals(listOf("game.bin"), result.groups["game.cue"])
        assertEquals(emptyList<BrokenManifest>(), result.brokenManifests)
    }

    @Test
    fun m3uReferenceCaseMismatchStillGroups() {
        val result =
            StorageFilesMerger.groupFiles(listOf("game.m3u", "Disc 1.CHD"), { it }) {
                "disc 1.chd".byteInputStream()
            }
        assertEquals(setOf("game.m3u"), result.groups.keys)
        assertEquals(listOf("Disc 1.CHD"), result.groups["game.m3u"])
    }

    @Test
    fun brokenCueIsReportedWithMissingFileNotSilent() {
        val result =
            StorageFilesMerger.groupFiles(listOf("game.cue", "other.iso"), { it }) {
                "FILE \"GAME.BIN\" BINARY".byteInputStream()
            }
        assertEquals(setOf("other.iso"), result.groups.keys)
        assertEquals(1, result.brokenManifests.size)
        assertEquals("game.cue", result.brokenManifests[0].manifestName)
        assertEquals(listOf("GAME.BIN"), result.brokenManifests[0].missingReferences)
        assertEquals(
            "game.cue \u2192 missing GAME.BIN",
            result.brokenManifests[0].describe(),
        )
    }

    @Test
    fun brokenPlaylistKeepsPlayableDiscAndReports() {
        val result =
            StorageFilesMerger.groupFiles(listOf("game.m3u", "first.chd"), { it }) {
                "first.chd\nmissing.chd".byteInputStream()
            }
        assertEquals(setOf("first.chd"), result.groups.keys)
        assertEquals(listOf("missing.chd"), result.brokenManifests[0].missingReferences)
    }

    @Test
    fun gdiTracksGroupWithQuotedAndBareNames() {
        val files = listOf("game.gdi", "track01.bin", "track02.raw", "Track 03.bin")
        val groups =
            StorageFilesMerger.groupFiles(files, { it }) { name ->
                when (name) {
                    "game.gdi" ->
                        "3\n1 0 4 2352 track01.bin 0\n" +
                            "2 600 0 2352 track02.raw 0\n" +
                            "3 45000 4 2352 \"Track 03.bin\" 0\n"
                    else -> error("Unexpected read")
                }.byteInputStream()
            }
        assertEquals(setOf("game.gdi"), groups.groups.keys)
        assertEquals(
            listOf("track01.bin", "track02.raw", "Track 03.bin"),
            groups.groups["game.gdi"],
        )
        assertEquals(emptyList<BrokenManifest>(), groups.brokenManifests)
    }

    @Test
    fun ambiguousTrackRequiresExactCase() {
        val names = listOf("game.gdi", "Track.bin", "track.bin")

        fun scan(track: String) =
            StorageFilesMerger.groupFiles(names, { it }) {
                "1\n1 0 4 2352 $track 0\n".byteInputStream()
            }
        assertEquals(listOf("Track.bin"), scan("Track.bin").groups["game.gdi"])
        assertEquals(listOf("TRACK.BIN"), scan("TRACK.BIN").brokenManifests.single().missingReferences)
        assertThrows(IOException::class.java) {
            StorageFilesMerger.resolveManifest("gdi", "1\n1 0 4 2352 TRACK.BIN 0", names)
        }
    }

    @Test
    fun brokenGdiIsReportedWithMissingTrack() {
        val result =
            StorageFilesMerger.groupFiles(listOf("game.gdi", "track01.bin"), { it }) {
                "2\n1 0 4 2352 track01.bin 0\n2 600 4 2352 track02.bin 0\n"
                    .byteInputStream()
            }
        assertEquals(setOf("track01.bin"), result.groups.keys)
        assertEquals(1, result.brokenManifests.size)
        assertEquals(listOf("track02.bin"), result.brokenManifests[0].missingReferences)
    }

    @Test
    fun m3uGroupsGdiDiscsWithTheirTracks() {
        val files = listOf("game.m3u", "disc1.gdi", "track01.bin")
        val groups =
            StorageFilesMerger.groupFiles(files, { it }) { name ->
                when (name) {
                    "game.m3u" -> "disc1.gdi\n"
                    "disc1.gdi" -> "1\n1 0 4 2352 track01.bin 0\n"
                    else -> error("Unexpected read")
                }.byteInputStream()
            }
        assertEquals(setOf("game.m3u"), groups.groups.keys)
        assertEquals(listOf("disc1.gdi", "track01.bin"), groups.groups["game.m3u"])
    }

    @Test
    fun sharedTrackAppearsOncePerDisc() {
        val groups =
            StorageFilesMerger.groupFiles(listOf("a.cue", "b.cue", "shared.bin"), { it }) {
                "FILE \"shared.bin\" BINARY\nFILE \"shared.bin\" BINARY".byteInputStream()
            }
        assertEquals(listOf("shared.bin"), groups.groups["a.cue"])
        assertEquals(groups.groups["a.cue"], groups.groups["b.cue"])
    }
}
