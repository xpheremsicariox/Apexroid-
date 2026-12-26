package com.pheremsicario.apexrgs.lib.library

import com.pheremsicario.apexrgs.common.files.readLines
import com.pheremsicario.apexrgs.lib.storage.BaseStorageFile
import com.pheremsicario.apexrgs.lib.storage.GroupedStorageFiles
import com.pheremsicario.apexrgs.lib.storage.StorageProvider
import java.io.IOException
import java.io.InputStream

/** A cue/m3u/gdi whose referenced file(s) were not found beside it. */
data class BrokenManifest(
    val manifestName: String,
    val missingReferences: List<String>,
) {
    fun describe(): String = "$manifestName → missing ${missingReferences.joinToString(", ")}"
}

object StorageFilesMerger {
    private val cueFile =
        Regex("""^\s*FILE\s+(?:"([^"]+)"|(\S+))\s+\S+\s*$""", RegexOption.IGNORE_CASE)

    // GDI track line: <track> <lba> <type> <sector size> <file> <offset>
    // File may be quoted (spaces) or bare. Header line is a bare
    // track count and never matches.
    private val gdiFile =
        Regex(
            """^\s*\d+\s+\d+\s+\d+\s+\d+\s+(?:"([^"]+)"|(\S+))\s+\d+\s*$""",
        )

    /** Disc-image extensions that cannot stand alone as a PS1 game. */
    private val loneDiscExtensions = setOf("bin", "img", "ccd", "ecm")

    data class MergeResult(
        val groups: List<GroupedStorageFiles>,
        val brokenManifests: List<BrokenManifest> = emptyList(),
        /** Lone BIN/IMG/CCD/ECM in a PS1 folder, with the reason. */
        val unsupportedDiscFiles: List<String> = emptyList(),
    )

    data class GroupResult<T>(
        val groups: Map<T, List<T>>,
        val brokenManifests: List<BrokenManifest> = emptyList(),
    )

    /** Resolve tracks before playlists so a playlist also contains the files of its referenced discs. */
    fun mergeDataFiles(
        storageProvider: StorageProvider,
        files: List<BaseStorageFile>,
    ): MergeResult {
        val grouped =
            groupFiles(files, BaseStorageFile::name) { storageProvider.getInputStream(it.uri) }
        val groups = grouped.groups.map { GroupedStorageFiles(it.key, it.value) }
        val groupedFiles =
            grouped.groups.entries.flatMapTo(mutableSetOf()) { (primary, members) ->
                listOf(primary) + members
            }
        // Lone disc files only reported inside a PS1 folder: a .bin
        // elsewhere is usually another system's ROM, and blanket
        // accepting BIN as PSX would misidentify those. Inside
        // ps1/psx/playstation the folder is the proof of intent, so
        // say plainly why it did not become a game instead of
        // silently vanishing.
        val unsupported =
            files
                .filter { it !in groupedFiles }
                .filter { it.extension.lowercase() in loneDiscExtensions }
                .filter { PlayStationFolders.systemForFile(it.path)?.id == SystemID.PSX }
                .map { file ->
                    when (file.extension.lowercase()) {
                        "bin", "img" ->
                            "${file.name}: needs its matching .cue file beside it " +
                                "(same name), or convert to .chd/.iso"
                        "ccd" ->
                            "${file.name}: CloneCD needs the matching .img/.sub set; " +
                                "convert to .chd/.iso or add the .cue+.bin"
                        else ->
                            "${file.name}: ECM is compressed; decompress it to .bin " +
                                "with its .cue, or convert to .chd"
                    }
                }
        return MergeResult(groups, grouped.brokenManifests, unsupported)
    }

    internal fun <T> groupFiles(
        files: List<T>,
        nameOf: (T) -> String,
        open: (T) -> InputStream?,
    ): GroupResult<T> {
        val groups = files.associateWithTo(linkedMapOf()) { emptyList<T>() }
        val broken = mutableListOf<BrokenManifest>()
        for (extension in listOf("cue", "gdi", "m3u")) {
            val manifests = groups.keys.filter { nameOf(it).endsWith(".$extension", ignoreCase = true) }
            if (manifests.isEmpty()) continue
            // Referenced-file matching is case-insensitive and
            // basename-based: cue sheets written on Windows routinely
            // say "GAME.BIN" or "discs\game.bin" while the phone file
            // is "game.bin". Exact-name matching silently dropped
            // those games.
            val byNormalizedName = groups.keys.groupBy { normalizeReference(nameOf(it)) }
            val consumed = mutableSetOf<T>()
            for (manifest in manifests) {
                val references = readReferences(extension, open(manifest))
                val resolved =
                    references.associateWith { reference ->
                        resolveSibling(reference, byNormalizedName, nameOf)
                    }
                val missing = resolved.filterValues { it == null }.keys.toList()
                if (missing.isNotEmpty()) {
                    // Broken manifest: report it, keep any playable
                    // referenced disc visible on its own.
                    broken.add(BrokenManifest(nameOf(manifest), missing))
                    consumed.add(manifest)
                    continue
                }
                val members = resolved.values.filterNotNull().distinct()
                consumed.addAll(members)
                groups[manifest] = members.flatMap { listOf(it) + groups[it].orEmpty() }
            }
            consumed.forEach { groups.remove(it) }
        }
        return GroupResult(groups, broken)
    }

    /** Basename only, either slash, case-insensitive, no quotes. */
    internal fun normalizeReference(reference: String): String = basename(reference).lowercase()

    private fun basename(reference: String): String =
        reference
            .trim()
            .trim('"')
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()

    private fun <T> resolveSibling(
        reference: String,
        siblings: Map<String, List<T>>,
        nameOf: (T) -> String,
    ): T? {
        val matches = siblings[normalizeReference(reference)].orEmpty()
        return matches.singleOrNull() ?: matches.singleOrNull { nameOf(it) == basename(reference) }
    }

    private fun readReferences(
        extension: String,
        input: InputStream?,
    ): List<String> {
        // An unreadable manifest is not an empty one. Never overwrite known tracks on a read failure.
        val lines = input?.readLines() ?: throw IOException("Cannot open game manifest")
        return lines.mapNotNull { line ->
            val text = line.removePrefix("\uFEFF")
            referenceRange(extension, text)?.let { text.substring(it).trim('"') }
        }.distinct()
    }

    /** The exact path field, shared by the library scanner and the Flycast cache. */
    private fun referenceRange(
        extension: String,
        line: String,
    ): IntRange? {
        val pattern =
            when (extension) {
                "cue" -> cueFile
                "gdi" -> gdiFile
                "m3u" -> {
                    val text = line.trim()
                    if (text.isEmpty() || text.startsWith('#')) return null
                    val start = line.indexOf(text)
                    return start until start + text.length
                }
                else -> return null
            }
        val groups = pattern.matchEntire(line)?.groups ?: return null
        return (groups[1] ?: groups[2])?.range
    }

    /** Only substitute paths with actual sibling names. Never use a manifest path as a destination. */
    internal fun resolveManifest(
        extension: String,
        contents: String,
        names: List<String>,
    ): String {
        val siblings = names.groupBy(::normalizeReference)
        return Regex("""[^\r\n]+""").replace(contents.removePrefix("\uFEFF")) { match ->
            val line = match.value
            val range = referenceRange(extension, line) ?: return@replace line
            val reference = line.substring(range)
            val name =
                resolveSibling(reference, siblings) { it }
                    ?: throw IOException("Missing or ambiguous disc file: $reference")
            line.replaceRange(range, name)
        }
    }
}
