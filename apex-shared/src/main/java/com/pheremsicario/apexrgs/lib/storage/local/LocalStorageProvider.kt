/*
 * LocalGameLibraryProvider.kt
 *
 * Copyright (C) 2017 Retrograde Project
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.pheremsicario.apexrgs.lib.storage.local

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.leanback.preference.LeanbackPreferenceFragment
import com.pheremsicario.apexrgs.lib.R
import com.pheremsicario.apexrgs.lib.library.EntryPresence
import com.pheremsicario.apexrgs.lib.library.SystemID
import com.pheremsicario.apexrgs.lib.library.classifyFileProbe
import com.pheremsicario.apexrgs.lib.library.db.entity.DataFile
import com.pheremsicario.apexrgs.lib.library.db.entity.Game
import com.pheremsicario.apexrgs.lib.library.isPathUnderRoot
import com.pheremsicario.apexrgs.lib.preferences.SharedPreferencesHelper
import com.pheremsicario.apexrgs.lib.storage.BaseStorageFile
import com.pheremsicario.apexrgs.lib.storage.DirectoriesManager
import com.pheremsicario.apexrgs.lib.storage.RomFiles
import com.pheremsicario.apexrgs.lib.storage.StorageFile
import com.pheremsicario.apexrgs.lib.storage.StorageProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.io.IOException
import java.io.InputStream

class LocalStorageProvider(
    private val context: Context,
    private val directoriesManager: DirectoriesManager,
) : StorageProvider {
    override val id: String = "local"

    override val name: String = context.getString(R.string.local_storage)

    override val uriSchemes = listOf("file")

    override val prefsFragmentClass: Class<LeanbackPreferenceFragment>? = null

    override val enabledByDefault = true

    @Volatile
    override var lastListingComplete: Boolean = true
        private set

    @Volatile
    override var lastListingError: String? = null
        private set

    private fun scanRoot(): File = getExternalFolder() ?: directoriesManager.getInternalRomsDirectory()

    override fun ownsUri(uri: String): Boolean {
        val path = runCatching { Uri.parse(uri).path }.getOrNull() ?: return false
        return isPathUnderRoot(path, scanRoot().path)
    }

    override fun probeUri(uri: String): EntryPresence {
        val path = runCatching { Uri.parse(uri).path }.getOrNull() ?: return EntryPresence.UNCHECKABLE
        val file = File(path)
        val parent = file.parentFile
        // Scoped storage can make an existing shared-storage file look
        // absent. Only a listable parent proves the file is really gone.
        val parentReadable =
            parent != null && parent.isDirectory && parent.canRead() && parent.listFiles() != null
        return classifyFileProbe(file.exists(), parentReadable)
    }

    override fun listBaseStorageFiles(): Flow<List<BaseStorageFile>> = walkDirectory(scanRoot())

    override fun getStorageFile(baseStorageFile: BaseStorageFile): StorageFile? {
        return DocumentFileParser.parseDocumentFile(context, baseStorageFile)
    }

    private fun getExternalFolder(): File? {
        val prefString = context.getString(R.string.pref_key_legacy_external_folder)
        val preferenceManager = SharedPreferencesHelper.getLegacySharedPreferences(context)
        return preferenceManager.getString(prefString, null)?.let { File(it) }
    }

    private fun walkDirectory(rootDirectory: File): Flow<List<BaseStorageFile>> =
        flow {
            lastListingComplete = true
            lastListingError = null
            val directories = ArrayDeque<File>()
            directories.addLast(rootDirectory)
            val visited = mutableSetOf<String>()
            var isRoot = true

            while (directories.isNotEmpty()) {
                val directory = directories.removeFirst()
                if (!visited.add(directory.canonicalPath)) continue
                val files = directory.listFiles()
                if (files == null) {
                    // One unreadable subfolder must not poison the whole
                    // scan, but the listing is incomplete, so missing
                    // entries from it are kept and reported, not removed.
                    lastListingComplete = false
                    lastListingError = "Could not list folder: ${directory.name}"
                    if (isRoot) throw IOException("Could not list ROM folder")
                    continue
                }
                isRoot = false
                val groups = files.filterNot { it.name.startsWith(".") }.groupBy { it.isDirectory }

                val newDirectories = groups[true] ?: listOf()
                val newFiles = groups[false] ?: listOf()

                directories.addAll(newDirectories)
                emit((newFiles.map { BaseStorageFile(it.name, it.length(), it.toUri(), it.path) }))
            }
        }

    // There is no need to handle anything. Data file have to be in the same directory for detection we expect them
    // to still be there.
    private fun getDataFile(dataFile: DataFile): File {
        val dataFilePath = Uri.parse(dataFile.fileUri).path
        return File(dataFilePath)
    }

    private fun getGameRom(game: Game): File {
        val gamePath = Uri.parse(game.fileUri).path
        val originalFile = File(gamePath)
        val extension = originalFile.extension.lowercase()
        if (extension !in setOf("zip", "7z") || originalFile.name == game.fileName) {
            return originalFile
        }

        val source =
            RomSource(
                game.fileUri,
                game.fileName,
                originalFile.length(),
                originalFile.lastModified(),
                zipped = extension == "zip",
                sevenZip = extension == "7z",
            )
        val cache = GameCache(File(context.cacheDir, LOCAL_STORAGE_CACHE_SUBFOLDER))
        return cache.prepare(listOf(source)) { originalFile.inputStream() }.single()
    }

    override fun getGameRomFiles(
        game: Game,
        dataFiles: List<DataFile>,
        allowVirtualFiles: Boolean,
    ): RomFiles {
        val files = listOf(getGameRom(game)) + dataFiles.map { getDataFile(it) }
        if (game.systemId != SystemID.DREAMCAST.dbname || dataFiles.isEmpty()) return RomFiles.Standard(files)
        val sources = files.map { RomSource(it.path, it.name, it.length(), it.lastModified()) }
        val cache = GameCache(File(context.cacheDir, LOCAL_STORAGE_CACHE_SUBFOLDER))
        return RomFiles.Standard(cache.prepareDreamcast(sources, files) { File(it).inputStream() })
    }

    override fun getInputStream(uri: Uri): InputStream {
        return File(uri.path).inputStream()
    }

    companion object {
        const val LOCAL_STORAGE_CACHE_SUBFOLDER = "local-storage-games"
    }
}
