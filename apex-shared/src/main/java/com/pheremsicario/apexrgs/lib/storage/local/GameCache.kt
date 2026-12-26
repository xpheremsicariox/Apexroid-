package com.pheremsicario.apexrgs.lib.storage.local

import com.pheremsicario.apexrgs.common.kotlin.toHexString
import com.pheremsicario.apexrgs.lib.game.GameLoaderError
import com.pheremsicario.apexrgs.lib.game.GameLoaderException
import com.pheremsicario.apexrgs.lib.library.StorageFilesMerger
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

internal data class RomSource(
    val uri: String,
    val name: String,
    val size: Long,
    val modified: Long,
    val zipped: Boolean = false,
    val sevenZip: Boolean = false,
)

/** Keep each game's files together so playlists and cue sheets still resolve their relative tracks. */
internal class GameCache(private val root: File) {
    /** Flycast opens relative paths itself. Repair only staged manifests, never the player's originals. */
    fun prepareDreamcast(
        sources: List<RomSource>,
        localFiles: List<File>? = null,
        open: (String) -> InputStream?,
    ): List<File> {
        val files = sources.distinct()
        val names = files.map { it.name }
        val manifests = mutableMapOf<String, ByteArray>()
        var changed = false
        for (source in files) {
            val extension = source.name.substringAfterLast('.', "").lowercase()
            if (extension !in setOf("gdi", "cue", "m3u") || source.zipped || source.sevenZip) continue
            if (source.size > MAX_MANIFEST_SIZE) throw IOException("Disc manifest too large")
            val original =
                open(source.uri)?.use { input ->
                    val bytes = ByteArray(MAX_MANIFEST_SIZE + 1)
                    val count = input.readBytesBounded(bytes)
                    if (count > MAX_MANIFEST_SIZE || !source.validLength(count.toLong())) {
                        throw IOException("Invalid disc manifest size")
                    }
                    String(bytes, 0, count, Charsets.UTF_8)
                } ?: throw IOException("Cannot open disc manifest")
            val resolved = StorageFilesMerger.resolveManifest(extension, original, names)
            if (resolved != original) changed = true
            manifests[source.uri] = resolved.toByteArray()
        }
        if (!changed && localFiles != null) return localFiles
        return prepare(files, manifests, open)
    }

    private fun InputStream.readBytesBounded(buffer: ByteArray): Int {
        var count = 0
        while (count < buffer.size) {
            val read = read(buffer, count, buffer.size - count)
            if (read < 0) break
            count += read
        }
        return count
    }

    fun prepare(
        sources: List<RomSource>,
        open: (String) -> InputStream?,
    ): List<File> = prepare(sources, emptyMap(), open)

    private fun prepare(
        sources: List<RomSource>,
        manifests: Map<String, ByteArray>,
        open: (String) -> InputStream?,
    ): List<File> {
        val directory = File(root, cacheKey(sources))
        if (!directory.mkdirs() && !directory.isDirectory) throw IOException("Cannot create game cache")
        return sources.map { source ->
            // A single-ROM archive can contain a folder. Never use an archive path as a destination.
            val name = if (source.zipped || source.sevenZip) source.name.substringAfterLast('/') else source.name
            if (name.isBlank() || name == "." || name == ".." || '/' in name || '\\' in name) {
                throw IOException("Invalid game file name")
            }
            val target = File(directory, name)
            val manifest = manifests[source.uri]
            // A pre-fix cache may contain a wrong-case reference of exactly the same length.
            if (manifest != null) {
                val normalized = source.copy(size = manifest.size.toLong())
                if (target.isFile && target.length() == normalized.size && target.readBytes().contentEquals(manifest)) {
                    target.setLastModified(System.currentTimeMillis())
                } else {
                    copyToCache(normalized, target) { manifest.inputStream() }
                }
            } else if (target.isFile && source.validLength(target.length())) {
                // Explicit recency also works on Android filesystems with access times disabled.
                target.setLastModified(System.currentTimeMillis())
            } else {
                copyToCache(source, target, open)
            }
            target
        }
    }

    private fun cacheKey(sources: List<RomSource>): String {
        // Include every source, as two discs can each contain a track named Track 01.bin.
        val digest = MessageDigest.getInstance("SHA-256")
        for (source in sources) {
            val key = with(source) { "$uri\u0000$name\u0000$size\u0000$modified\u0000$zipped\u0000$sevenZip\u0000" }
            digest.update(key.toByteArray())
        }
        return digest.digest().toHexString()
    }

    private fun RomSource.validLength(length: Long) = length > 0 && (zipped || sevenZip || size <= 0 || size == length)

    private fun copyToCache(
        source: RomSource,
        target: File,
        open: (String) -> InputStream?,
    ) {
        if (!source.zipped && !source.sevenZip && source.size > 0 && source.size > root.usableSpace) {
            throw GameLoaderException(GameLoaderError.InsufficientSpace)
        }
        // Rename within one directory only after EOF, ZIP checksum verification and successful close.
        val temporary = File.createTempFile(".rom-", ".part", target.parentFile)
        try {
            val input = open(source.uri) ?: throw IOException("Cannot open game file")
            val copied =
                input.use {
                    temporary.outputStream().use { output ->
                        if (source.sevenZip) {
                            SevenZipArchive.withArchive(root, input) { archive ->
                                val entry =
                                    archive.entries.singleOrNull { !it.isDirectory && it.name == source.name }
                                        ?: throw IOException("Game not found in archive")
                                archive.getInputStream(entry).use { stream ->
                                    SevenZipArchive.copyBounded(stream, output, root.usableSpace)
                                }
                            }
                        } else if (source.zipped) {
                            extractEntry(input, source.name, output)
                        } else {
                            input.copyTo(output, BUFFER_SIZE)
                        }
                    }
                }
            if (!source.validLength(copied)) throw IOException("Incomplete game file")
            if (!temporary.renameTo(target)) throw IOException("Cannot commit cached game")
        } finally {
            temporary.delete()
        }
    }

    private fun extractEntry(
        input: InputStream,
        name: String,
        output: OutputStream,
    ): Long {
        // ZipInputStream otherwise issues small reads directly against the SD card or document provider.
        ZipInputStream(input.buffered(BUFFER_SIZE)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: throw IOException("Game not found in archive")
                if (entry.isDirectory || entry.name != name) continue
                return output.buffered(BUFFER_SIZE).use { zip.copyTo(it) }
            }
        }
    }

    private companion object {
        const val MAX_MANIFEST_SIZE = 1024 * 1024
        const val BUFFER_SIZE = 64 * 1024
    }
}
