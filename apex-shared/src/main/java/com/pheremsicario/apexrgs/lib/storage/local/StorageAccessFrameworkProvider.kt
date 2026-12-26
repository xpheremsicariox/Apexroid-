package com.pheremsicario.apexrgs.lib.storage.local

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import androidx.leanback.preference.LeanbackPreferenceFragment
import com.pheremsicario.apexrgs.lib.R
import com.pheremsicario.apexrgs.lib.library.EntryPresence
import com.pheremsicario.apexrgs.lib.library.SystemID
import com.pheremsicario.apexrgs.lib.library.classifyDocumentProbe
import com.pheremsicario.apexrgs.lib.library.db.entity.DataFile
import com.pheremsicario.apexrgs.lib.library.db.entity.Game
import com.pheremsicario.apexrgs.lib.library.isDocumentUnderTree
import com.pheremsicario.apexrgs.lib.preferences.SharedPreferencesHelper
import com.pheremsicario.apexrgs.lib.storage.BaseStorageFile
import com.pheremsicario.apexrgs.lib.storage.RomFiles
import com.pheremsicario.apexrgs.lib.storage.StorageFile
import com.pheremsicario.apexrgs.lib.storage.StorageProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.InputStream

class StorageAccessFrameworkProvider(
    private val context: Context,
) : StorageProvider {
    override val id: String = "access_framework"

    override val name: String = context.getString(R.string.local_storage)

    override val uriSchemes = listOf("content")

    override val prefsFragmentClass: Class<LeanbackPreferenceFragment>? = null

    override val enabledByDefault = true

    override val isConfigured: Boolean
        get() = getExternalFolder() != null

    @Volatile
    override var lastListingComplete: Boolean = true
        private set

    @Volatile
    override var lastListingError: String? = null
        private set

    override fun ownsUri(uri: String): Boolean {
        val folder = getExternalFolder() ?: return false
        val treeId =
            runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(folder)) }.getOrNull() ?: return false
        val documentId =
            runCatching { DocumentsContract.getDocumentId(Uri.parse(uri)) }.getOrNull() ?: return false
        return isDocumentUnderTree(documentId, treeId)
    }

    override fun probeUri(uri: String): EntryPresence {
        val parsed = runCatching { Uri.parse(uri) }.getOrNull() ?: return EntryPresence.UNCHECKABLE
        if (!DocumentsContract.isDocumentUri(context, parsed)) return EntryPresence.UNCHECKABLE
        val documentFound: Boolean? =
            try {
                context.contentResolver
                    .query(
                        parsed,
                        arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor -> cursor.moveToFirst() }
            } catch (_: Exception) {
                null
            }
        if (documentFound == true) return EntryPresence.EXISTS
        return classifyDocumentProbe(documentFound, folderRootAccessible(parsed))
    }

    /**
     * An empty document result only proves deletion when the granted folder
     * root still answers. Unmounted card or revoked grant: keep entries.
     */
    private fun folderRootAccessible(documentUri: Uri): Boolean {
        val documentId =
            runCatching { DocumentsContract.getDocumentId(documentUri) }.getOrNull() ?: return false
        val grant =
            context.contentResolver.persistedUriPermissions.firstOrNull { permission ->
                permission.isReadPermission &&
                    permission.uri.authority == documentUri.authority &&
                    runCatching { DocumentsContract.getTreeDocumentId(permission.uri) }
                        .getOrNull()
                        ?.let { treeId -> isDocumentUnderTree(documentId, treeId) } == true
            } ?: return false
        val treeId = runCatching { DocumentsContract.getTreeDocumentId(grant.uri) }.getOrNull() ?: return false
        val rootDocument = DocumentsContract.buildDocumentUriUsingTree(grant.uri, treeId)
        return try {
            context.contentResolver
                .query(
                    rootDocument,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor -> cursor.moveToFirst() } == true
        } catch (_: Exception) {
            false
        }
    }

    override fun listBaseStorageFiles(): Flow<List<BaseStorageFile>> =
        getExternalFolder()?.let { folder ->
            traverseDirectoryEntries(Uri.parse(folder))
        } ?: emptyFlow()

    override fun getStorageFile(baseStorageFile: BaseStorageFile): StorageFile? =
        DocumentFileParser.parseDocumentFile(context, baseStorageFile)

    private fun getExternalFolder(): String? {
        val prefString = context.getString(R.string.pref_key_extenral_folder)
        val preferenceManager = SharedPreferencesHelper.getLegacySharedPreferences(context)
        return preferenceManager.getString(prefString, null)
    }

    private fun traverseDirectoryEntries(rootUri: Uri): Flow<List<BaseStorageFile>> =
        flow {
            lastListingComplete = true
            lastListingError = null
            // Document IDs may be opaque. Track folder names separately for platform detection.
            val directoryDocumentIds = ArrayDeque<Pair<String, String>>()
            val root = DocumentsContract.getTreeDocumentId(rootUri)
            val rootDocument = DocumentsContract.buildDocumentUriUsingTree(rootUri, root)
            val displayName =
                runCatching {
                    context.contentResolver
                        .query(
                            rootDocument,
                            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                            null,
                            null,
                            null,
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        }
                }.getOrNull()
            val rootPath = if (displayName.isNullOrBlank()) root else "$root/$displayName"
            directoryDocumentIds.addLast(root to rootPath)
            val visited = mutableSetOf<String>()
            var isRoot = true
            while (directoryDocumentIds.isNotEmpty()) {
                val (directory, path) = directoryDocumentIds.removeFirst()
                if (!visited.add(directory)) continue
                val listing =
                    try {
                        listBaseStorageFiles(rootUri, directory, path)
                    } catch (e: Exception) {
                        // One unreadable subfolder (deleted mid-scan, grant
                        // hiccup, provider still loading) must not poison
                        // the whole scan. The listing is marked incomplete
                        // so missing entries are kept and reported with the
                        // reason, while every readable folder still scans.
                        lastListingComplete = false
                        lastListingError = e.message ?: e.javaClass.simpleName
                        Timber.w(e, "Could not list folder $path; scan continues")
                        if (isRoot) throw e
                        continue
                    }
                isRoot = false
                val (files, directories) = listing
                emit(files)
                directoryDocumentIds.addAll(directories)
            }
        }

    private fun listBaseStorageFiles(
        treeUri: Uri,
        rootDocumentId: String,
        path: String,
    ): Pair<List<BaseStorageFile>, List<Pair<String, String>>> {
        val resultFiles = mutableListOf<BaseStorageFile>()
        val resultDirectories = mutableListOf<Pair<String, String>>()

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocumentId)

        Timber.d("Querying files in directory: $childrenUri")

        val projection =
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
        // Some providers (Downloads, cloud) answer the first query with
        // EXTRA_LOADING and an empty cursor. Treating that as a failed scan
        // kept every ghost entry forever; requery briefly instead.
        var cursor =
            context.contentResolver.query(childrenUri, projection, null, null, null)
                ?: throw IOException("Could not list the selected folder")
        var attempt = 1
        while (cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING) && attempt < 3) {
            cursor.close()
            Thread.sleep(400)
            cursor =
                context.contentResolver.query(childrenUri, projection, null, null, null)
                    ?: throw IOException("Could not list the selected folder")
            attempt++
        }
        cursor.use {
            val extras = it.extras
            val loading = extras.getBoolean(DocumentsContract.EXTRA_LOADING)
            val providerError = extras.getString(DocumentsContract.EXTRA_ERROR)
            if (loading) {
                throw IOException("Folder listing still loading after retries: $path")
            }
            if (providerError != null) {
                throw IOException("Folder listing error: $providerError")
            }
            while (it.moveToNext()) {
                val documentId = it.getString(0)
                val documentName = it.getString(1)
                val documentSize = it.getLong(2)
                val mimeType = it.getString(3)

                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    resultDirectories.add(documentId to "$path/$documentName")
                } else {
                    val documentUri =
                        DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            documentId,
                        )
                    resultFiles.add(
                        BaseStorageFile(
                            name = documentName,
                            size = documentSize,
                            uri = documentUri,
                            path = "$path/$documentName",
                        ),
                    )
                }
            }
        }

        return resultFiles to resultDirectories
    }

    override fun getGameRomFiles(
        game: Game,
        dataFiles: List<DataFile>,
        allowVirtualFiles: Boolean,
    ): RomFiles {
        if (allowVirtualFiles && dataFiles.isNotEmpty()) return getGameRomFilesVirtual(game, dataFiles)
        val main = describeSource(game.fileUri, game.fileName, allowZip = dataFiles.isEmpty())
        if (allowVirtualFiles && !main.zipped && !main.sevenZip) return getGameRomFilesVirtual(game, dataFiles)

        val sources = listOf(main) + dataFiles.map { describeSource(it.fileUri, it.fileName, allowZip = false) }
        val cache = GameCache(File(context.cacheDir, SAF_CACHE_SUBFOLDER))
        val open = { uri: String -> getInputStream(Uri.parse(uri)) }
        val files =
            if (game.systemId == SystemID.DREAMCAST.dbname && dataFiles.isNotEmpty()) {
                cache.prepareDreamcast(sources, open = open)
            } else {
                cache.prepare(sources, open)
            }
        return RomFiles.Standard(files)
    }

    private fun describeSource(
        uri: String,
        name: String,
        allowZip: Boolean,
    ): RomSource {
        val projection =
            arrayOf(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
        val cursor =
            context.contentResolver.query(Uri.parse(uri), projection, null, null, null)
                ?: throw IOException("Cannot query game file")
        return cursor.use {
            if (!it.moveToFirst()) throw IOException("Game file not found")
            val displayName =
                it.getString(it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)) ?: name
            val mime = it.getString(it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE))
            val zip = displayName.endsWith(".zip", ignoreCase = true) || mime == "application/zip"
            RomSource(
                uri,
                name,
                it.optionalLong(DocumentsContract.Document.COLUMN_SIZE),
                it.optionalLong(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                allowZip && zip && displayName != name,
                allowZip && displayName.endsWith(".7z", ignoreCase = true) && displayName != name,
            )
        }
    }

    private fun Cursor.optionalLong(column: String): Long {
        val index = getColumnIndex(column)
        return if (index < 0 || isNull(index)) 0L else getLong(index)
    }

    private fun getGameRomFilesVirtual(
        game: Game,
        dataFiles: List<DataFile>,
    ): RomFiles {
        val entries = mutableListOf<RomFiles.Virtual.Entry>()
        try {
            entries.add(openVirtual(game.fileName, game.fileUri))
            for (file in dataFiles) entries.add(openVirtual(file.fileName, file.fileUri))
            return RomFiles.Virtual(entries)
        } catch (failure: Throwable) {
            // A missing disc must not leak descriptors already opened for this playlist.
            for (entry in entries) {
                try {
                    entry.fd.close()
                } catch (e: IOException) {
                    failure.addSuppressed(e)
                }
            }
            throw failure
        }
    }

    private fun openVirtual(
        name: String,
        uri: String,
    ): RomFiles.Virtual.Entry {
        val descriptor =
            context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")
                ?: throw IOException("Cannot open game file")
        return RomFiles.Virtual.Entry("$VIRTUAL_FILE_PATH/$name", descriptor)
    }

    override fun getInputStream(uri: Uri): InputStream? = context.contentResolver.openInputStream(uri)

    companion object {
        const val SAF_CACHE_SUBFOLDER = "storage-framework-games"
        const val VIRTUAL_FILE_PATH = "/virtual/file/path"
    }
}
