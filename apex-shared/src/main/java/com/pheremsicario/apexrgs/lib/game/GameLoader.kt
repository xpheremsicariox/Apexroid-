/*
 * GameLoader.kt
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

package com.pheremsicario.apexrgs.lib.game

import android.content.Context
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.system.Os
import com.pheremsicario.apexrgs.lib.bios.BiosManager
import com.pheremsicario.apexrgs.lib.core.CoreVariable
import com.pheremsicario.apexrgs.lib.core.CoreVariablesManager
import com.pheremsicario.apexrgs.lib.library.ApexLibrary
import com.pheremsicario.apexrgs.lib.library.CoreID
import com.pheremsicario.apexrgs.lib.library.GameSystem
import com.pheremsicario.apexrgs.lib.library.SystemCoreConfig
import com.pheremsicario.apexrgs.lib.library.db.ApexDatabase
import com.pheremsicario.apexrgs.lib.library.db.entity.Game
import com.pheremsicario.apexrgs.lib.migration.DesmumeMigrationHandler
import com.pheremsicario.apexrgs.lib.saves.SaveState
import com.pheremsicario.apexrgs.lib.saves.SavesCoherencyEngine
import com.pheremsicario.apexrgs.lib.saves.SavesManager
import com.pheremsicario.apexrgs.lib.saves.StatesManager
import com.pheremsicario.apexrgs.lib.storage.DirectoriesManager
import com.pheremsicario.apexrgs.lib.storage.RomFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import timber.log.Timber
import java.io.File
import java.nio.ByteBuffer

private const val MAX_CUE_BYTES = 64 * 1024

/**
 * Flycast discs whose manifest references sibling files must load
 * from the cache as real files; single-file containers may direct
 * load through the VFS. Other cores are unaffected.
 */
internal fun flycastRequiresCacheRoute(
    coreID: CoreID,
    fileName: String,
): Boolean =
    coreID == CoreID.FLYCAST &&
        fileName.substringAfterLast('.', "").lowercase() in setOf("cue", "gdi", "m3u")

class GameLoader(
    private val apexLibrary: ApexLibrary,
    private val statesManager: StatesManager,
    private val savesManager: SavesManager,
    private val coreVariablesManager: CoreVariablesManager,
    private val apexDatabase: ApexDatabase,
    private val savesCoherencyEngine: SavesCoherencyEngine,
    private val directoriesManager: DirectoriesManager,
    private val biosManager: BiosManager,
    private val desmumeMigrationHandler: DesmumeMigrationHandler,
) {
    sealed class LoadingState {
        object LoadingCore : LoadingState()

        object LoadingGame : LoadingState()

        class Ready(
            val gameData: GameData,
        ) : LoadingState()
    }

    fun load(
        appContext: Context,
        game: Game,
        loadSave: Boolean,
        systemCoreConfig: SystemCoreConfig,
        directLoad: Boolean,
    ): Flow<LoadingState> =
        flow {
            try {
                emit(LoadingState.LoadingCore)

                val system = GameSystem.findById(game.systemId)

                if (system.systemCoreConfigs.none { it.coreID == systemCoreConfig.coreID }) {
                    throw GameLoaderException(GameLoaderError.LoadCore)
                }
                if (!isArchitectureSupported(systemCoreConfig)) {
                    throw GameLoaderException(GameLoaderError.UnsupportedArchitecture)
                }

                val systemDirectory = directoriesManager.getSystemDirectory()

                val coreLibrary =
                    runCatching {
                        findLibrary(appContext, systemCoreConfig.coreID)?.absolutePath
                            ?: throw GameLoaderException(GameLoaderError.LoadCore)
                    }.getOrElse { throw GameLoaderException(GameLoaderError.LoadCore) }

                prepareCore(appContext, systemCoreConfig.coreID)
                emit(LoadingState.LoadingGame)

                val missingBiosFiles = biosManager.getMissingBiosFiles(systemCoreConfig, game)
                if (missingBiosFiles.isNotEmpty()) {
                    throw GameLoaderException(GameLoaderError.MissingBiosFiles(missingBiosFiles))
                }

                val storedSave =
                    if (systemCoreConfig.coreID.managesOwnSaves) {
                        SavesManager.SaveRam(null, false)
                    } else {
                        prepareSave(GameLoaderError.Saves) { savesManager.getSaveRAM(game, systemCoreConfig) }
                    }
                val saveRAM =
                    prepareSave(GameLoaderError.Saves) {
                        desmumeMigrationHandler.resolveSaveData(game, systemCoreConfig.coreID, storedSave.data)
                    }
                val saveRAMData = saveRAM.data

                val quickSaveData =
                    prepareSave(GameLoaderError.AutoState) {
                        if (systemCoreConfig.statesSupported &&
                            loadSave &&
                            !savesCoherencyEngine.shouldDiscardAutoSaveState(
                                game,
                                systemCoreConfig.coreID,
                                saveRAM.timestampOverride,
                            )
                        ) {
                            statesManager.getAutoSave(game, systemCoreConfig.coreID, systemCoreConfig.statesVersion)
                        } else {
                            null
                        }
                    }

                // Wait until the save is readable before copying ROMs or opening virtual file descriptors.
                // Flycast manifest formats (CUE/GDI/M3U) reference sibling
                // track files by name. Over SAF/VFS those names can miss
                // (case, subdir, ./ prefix) and retro_load_game fails
                // with error 1, so always cache-route them: real files
                // side by side. Single-file CDI/CHD keep Direct Load.
                val useVFS =
                    systemCoreConfig.supportsLibretroVFS &&
                        directLoad &&
                        !flycastRequiresCacheRoute(systemCoreConfig.coreID, game.fileName)
                val dataFiles = apexDatabase.dataFileDao().selectDataFilesForGame(game.id)
                val originalFiles = apexLibrary.getGameFiles(game, dataFiles, useVFS)
                rejectPs2DiscOnPs1Core(game, systemCoreConfig.coreID, originalFiles)
                val gameFiles =
                    if (systemCoreConfig.coreID == CoreID.PLAY && originalFiles is RomFiles.Standard) {
                        preparePlayDisc(appContext, originalFiles)
                    } else {
                        originalFiles
                    }

                val coreVariables =
                    coreVariablesManager
                        .getOptionsForCore(
                            system.id,
                            systemCoreConfig,
                            // Same game key the Controller tab writes
                            // the per-game pad choice under, so the
                            // PCSX pad-type injection matches it.
                            gameKey = "${game.systemId}|${game.fileUri}",
                        ).toTypedArray()

                // Diagnostics only: which exact disc revision booted
                // (e.g. Tekken Tag SLUS-20001 vs PAL SLES-50001 have
                // different Play! compatibility). Never a load gate.
                val discSerial =
                    if (systemCoreConfig.coreID == CoreID.PLAY &&
                        gameFiles is RomFiles.Standard
                    ) {
                        gameFiles.files
                            .firstOrNull()
                            ?.takeIf { it.extension.lowercase() in setOf("iso", "bin") }
                            ?.let { Ps2DiscInspector.serial(it) }
                    } else {
                        null
                    }

                val savesDirectory = directoriesManager.getSavesDirectory()

                emit(
                    LoadingState.Ready(
                        GameData(
                            game,
                            coreLibrary,
                            gameFiles,
                            quickSaveData,
                            saveRAMData,
                            coreVariables,
                            systemDirectory,
                            savesDirectory,
                            storedSave.recovered,
                        ),
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GameLoaderException) {
                Timber.e(e, "Error while preparing game")
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error while preparing game")
                throw GameLoaderException(GameLoaderError.Generic)
            }
        }

    // PS1 and PS2 discs share ISO9660 identifiers and serial prefixes, so a
    // PS2 image indexed before BOOT2 detection existed can still carry the
    // PS1 system id. Never hand it to PCSX ReARMed: correct the library row
    // to PS2 and ask for a relaunch, which then selects the Play! core.
    // Virtual Direct Load files are checked through their open descriptor
    // with positional reads, so this guard no longer depends on the
    // Direct game load setting or copies the disc into cache first.
    private data class DiscCandidate(
        val name: String,
        val inspect: () -> Ps2DiscInspector.Result,
        val readText: () -> String,
        // Closes only an inspection-owned dup stream, never the
        // descriptor handed to the core. No-op for plain files.
        val closeInspectionStream: () -> Unit = {},
    )

    private fun rejectPs2DiscOnPs1Core(
        game: Game,
        coreID: CoreID,
        files: RomFiles,
    ) {
        if (coreID != CoreID.PCSX_REARMED) return
        val candidates =
            when (files) {
                is RomFiles.Standard ->
                    files.files.map { file ->
                        DiscCandidate(
                            name = file.name,
                            inspect = { Ps2DiscInspector.inspect(file) },
                            readText = {
                                runCatching {
                                    file.inputStream().use { input ->
                                        val bytes = ByteArray(MAX_CUE_BYTES)
                                        var total = 0
                                        while (total < bytes.size) {
                                            val read = input.read(bytes, total, bytes.size - total)
                                            if (read < 0) break
                                            total += read
                                        }
                                        String(bytes, 0, total, Charsets.US_ASCII)
                                    }
                                }.getOrDefault("")
                            },
                        )
                    }
                is RomFiles.Virtual -> {
                    val virtualCandidates = mutableListOf<DiscCandidate>()
                    try {
                        files.files.forEach { entry ->
                            // Inspect through a dup we own. Wrapping the
                            // borrowed entry.fd in an owning stream let
                            // GC/cleaner close the descriptor the core
                            // still needs (same ownership class as the
                            // VFS fdsan double-close). The dup stream is
                            // retained by the candidate and closed in
                            // the finally below; entry.fd is untouched.
                            val inspectionStream =
                                ParcelFileDescriptor.AutoCloseInputStream(entry.fd.dup())
                            val channel = inspectionStream.channel
                            DiscCandidate(
                                name = entry.filePath.substringAfterLast('/'),
                                inspect = { Ps2DiscInspector.inspect(channel) },
                                readText = {
                                    runCatching {
                                        val buffer = ByteBuffer.allocate(MAX_CUE_BYTES)
                                        var position = 0L
                                        while (buffer.hasRemaining()) {
                                            val read = channel.read(buffer, position)
                                            if (read < 0) break
                                            position += read
                                        }
                                        String(buffer.array(), 0, position.toInt(), Charsets.US_ASCII)
                                    }.getOrDefault("")
                                },
                                closeInspectionStream = {
                                    runCatching { inspectionStream.close() }
                                },
                            ).also { virtualCandidates += it }
                        }
                    } catch (e: Exception) {
                        // A failed dup must not leak earlier dup streams.
                        virtualCandidates.forEach { it.closeInspectionStream() }
                        throw e
                    }
                    virtualCandidates
                }
            }
        try {
            rejectPs2Candidate(game, candidates)
        } finally {
            candidates.forEach { it.closeInspectionStream() }
        }
    }

    private fun rejectPs2Candidate(
        game: Game,
        candidates: List<DiscCandidate>,
    ) {
        val primary = candidates.firstOrNull() ?: return
        val extension = primary.name.substringAfterLast('.', "").lowercase()
        val isPs2Disc =
            when (extension) {
                "iso", "bin" -> primary.inspect() == Ps2DiscInspector.Result.PS2
                "cue" -> {
                    val referenced = Ps2DiscInspector.referencedFileNames(primary.readText())
                    val dataFiles =
                        candidates
                            .drop(1)
                            .filter { candidate ->
                                referenced.any { it.equals(candidate.name, ignoreCase = true) }
                            }.ifEmpty {
                                candidates.drop(1).filter {
                                    it.name.substringAfterLast('.', "").lowercase() in setOf("bin", "iso")
                                }
                            }
                    dataFiles.any { it.inspect() == Ps2DiscInspector.Result.PS2 }
                }
                // PS1 cannot use these containers; in this library they are PS2 images.
                // CHD is deliberately excluded: PS1 CHDs are legitimate and a
                // compressed CHD cannot be BOOT2-inspected here.
                "cso", "isz", "elf" -> true
                else -> false
            }
        if (!isPs2Disc) return
        runCatching {
            apexDatabase.gameDao().correctSystem(game.id, "ps2", game.title)
        }.onFailure { Timber.w(it, "Could not correct PS2 game system") }
        throw GameLoaderException(GameLoaderError.Ps2DiscIndexedAsPs1)
    }

    private fun preparePlayDisc(
        context: Context,
        files: RomFiles.Standard,
    ): RomFiles.Standard {
        val primary = files.files.firstOrNull() ?: throw GameLoaderException(GameLoaderError.LoadGame)
        val extension = primary.extension.lowercase()
        if (extension !in Ps2DiscInspector.supportedExtensions) {
            throw GameLoaderException(GameLoaderError.InvalidPs2Disc)
        }
        if (extension == "iso" || extension == "bin") {
            val result = Ps2DiscInspector.inspect(primary)
            if (result != Ps2DiscInspector.Result.PS2) {
                throw GameLoaderException(GameLoaderError.InvalidPs2Disc)
            }
        }
        if (extension != "bin") return files

        // Play! dispatches disc loading by extension and does not accept a standalone BIN.
        // An app-private alias lets its automatic sector detection read the original bytes.
        val directory = File(context.cacheDir, "play-disc")
        if (!directory.mkdirs() && !directory.isDirectory) {
            throw GameLoaderException(GameLoaderError.LoadGame)
        }
        val alias = File(directory, "disc.iso")
        alias.delete()
        Os.symlink(primary.absolutePath, alias.absolutePath)
        return RomFiles.Standard(listOf(alias) + files.files.drop(1))
    }

    // This runs in the dedicated :game process before LibretroDroid loads the library.
    private fun prepareCore(
        context: Context,
        core: CoreID,
    ) {
        when (core) {
            CoreID.PLAY -> {
                // Play! uses EXTERNAL_STORAGE for configuration and memory cards on Android.
                val storage = File(context.filesDir, "play")
                if (!storage.mkdirs() && !storage.isDirectory) throw GameLoaderException(GameLoaderError.Saves)
                // Match Play!'s DefaultAppConfig and preserve its directory-based cards.
                val data = File(storage, "Play Data Files")
                for (name in listOf("vfs/mc0", "vfs/mc1", "vfs/rom0", "vfs/host", "vfs/hdd", "logs")) {
                    val directory = File(data, name)
                    if (!directory.mkdirs() && !directory.isDirectory) {
                        throw GameLoaderException(GameLoaderError.Saves)
                    }
                }
                Os.setenv("EXTERNAL_STORAGE", storage.absolutePath, true)
            }
            CoreID.ARMSX2 -> {
                val system = directoriesManager.getSystemDirectory()
                val root = File(system, "pcsx2")
                if (!biosManager.prepareArmsx2Bios()) {
                    throw GameLoaderException(GameLoaderError.MissingBiosFiles(listOf("PS2 BIOS")))
                }
                if (!File(root, "resources/GameIndex.yaml").isFile) {
                    throw GameLoaderException(GameLoaderError.LoadCore)
                }
            }
            CoreID.FLYCAST -> {
                // Stage user BIOS into system/dc; absent = HLE
                // reios boot, never a load gate.
                runCatching { biosManager.prepareDreamcastBios() }
                    .onFailure { Timber.w(it, "Dreamcast BIOS staging failed; HLE boot") }
                Unit
            }
            CoreID.DOLPHIN -> {
                try {
                    DolphinSystemFiles.prepare(context, directoriesManager.getSystemDirectory())
                } catch (e: Exception) {
                    throw GameLoaderException(GameLoaderError.LoadCore, e)
                }
            }
            else -> Unit
        }
    }

    private inline fun <T> prepareSave(
        error: GameLoaderError,
        read: () -> T,
    ): T =
        try {
            read()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw GameLoaderException(error, e)
        }

    private fun isArchitectureSupported(systemCoreConfig: SystemCoreConfig): Boolean {
        val supportedOnlyArchitectures = systemCoreConfig.supportedOnlyArchitectures ?: return true
        val abi = if (Process.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS
        return abi.firstOrNull()?.let { it in supportedOnlyArchitectures } ?: false
    }

    private fun findLibrary(
        context: Context,
        coreID: CoreID,
    ): File? {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val fileName = coreID.libretroFileName
        val bundled = File(nativeDir, fileName)
        val abis = if (Process.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS
        val abi = abis.firstOrNull() ?: return null
        if (NativeCoreHeader.matches(bundled, abi)) return bundled
        if (coreID.bundledInApp) return null

        // Preserve bundled-core priority and restrict fallback to engine directories.
        val coresDirectory = directoriesManager.getCoresDirectory()
        val matching = File(coresDirectory, "1.17.0/$abi/$fileName")
        if (NativeCoreHeader.matches(matching, abi)) return matching
        return nativeDir.walkBottomUp().firstOrNull { it.name == fileName && NativeCoreHeader.matches(it, abi) }
            ?: coresDirectory.walkTopDown().firstOrNull { it.name == fileName && NativeCoreHeader.matches(it, abi) }
    }

    @Suppress("ArrayInDataClass")
    data class GameData(
        val game: Game,
        val coreLibrary: String,
        val gameFiles: RomFiles,
        val quickSaveData: SaveState?,
        val saveRAMData: ByteArray?,
        val coreVariables: Array<CoreVariable>,
        val systemDirectory: File,
        val savesDirectory: File,
        val recoveredSave: Boolean,
        val discSerial: String? = null,
    )
}
