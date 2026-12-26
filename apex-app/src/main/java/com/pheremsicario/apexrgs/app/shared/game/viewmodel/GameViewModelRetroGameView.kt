package com.pheremsicario.apexrgs.app.shared.game.viewmodel

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.RectF
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.pheremsicario.apexrgs.R
import com.pheremsicario.apexrgs.app.mobile.feature.settings.SettingsManager
import com.pheremsicario.apexrgs.app.shared.game.CheatCodes
import com.pheremsicario.apexrgs.app.shared.game.CheatFormat
import com.pheremsicario.apexrgs.app.shared.game.GameplaySmoothness
import com.pheremsicario.apexrgs.app.shared.game.ShaderChooser
import com.pheremsicario.apexrgs.app.shared.gamecrash.GameExitDiagnostics
import com.pheremsicario.apexrgs.app.shared.rumble.RumbleManager
import com.pheremsicario.apexrgs.app.shared.settings.GameVideoSettings
import com.pheremsicario.apexrgs.app.shared.settings.GameViewport
import com.pheremsicario.apexrgs.app.shared.settings.PerformanceProfile
import com.pheremsicario.apexrgs.app.shared.settings.Ps2SafeMode
import com.pheremsicario.apexrgs.app.utils.android.getGLSLVersion
import com.pheremsicario.apexrgs.common.coroutines.MutableStateProperty
import com.pheremsicario.apexrgs.common.coroutines.launchOnState
import com.pheremsicario.apexrgs.common.view.disableTouchEvents
import com.pheremsicario.apexrgs.lib.core.CoreVariable
import com.pheremsicario.apexrgs.lib.core.CoreVariablesManager
import com.pheremsicario.apexrgs.lib.core.FlycastOptions
import com.pheremsicario.apexrgs.lib.game.GameLoader
import com.pheremsicario.apexrgs.lib.game.GameLoaderError
import com.pheremsicario.apexrgs.lib.game.GameLoaderException
import com.pheremsicario.apexrgs.lib.library.GameSystem
import com.pheremsicario.apexrgs.lib.library.SystemCoreConfig
import com.pheremsicario.apexrgs.lib.library.SystemID
import com.pheremsicario.apexrgs.lib.library.db.entity.Game
import com.pheremsicario.apexrgs.lib.preferences.SharedPreferencesHelper
import com.pheremsicario.apexrgs.lib.storage.RomFiles
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ImmersiveMode
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.Variable
import com.swordfish.libretrodroid.ViewportAlignment
import com.swordfish.libretrodroid.VirtualFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

@OptIn(FlowPreview::class)
class GameViewModelRetroGameView(
    private val appContext: Context,
    private val system: GameSystem,
    systemCoreConfig: SystemCoreConfig,
    private val settingsManager: SettingsManager,
    private val coreVariablesManager: CoreVariablesManager,
    private val sideEffects: GameViewModelSideEffects,
    private val rumbleManager: RumbleManager,
    private val scope: CoroutineScope,
    private val gameKey: String? = null,
) : DefaultLifecycleObserver {
    sealed interface GameState {
        data object Uninitialized : GameState

        data class Loading(
            val message: String,
        ) : GameState

        data class Loaded(
            val gameData: GameLoader.GameData,
            val retroViewData: GLRetroViewData,
            val video: GameVideoSettings,
        ) : GameState

        data object Ready : GameState
    }

    private var cheats: CheatCodes? = null
    private var createdGameData: GameLoader.GameData? = null
    private var appliedCodes = emptyList<String>()
    private var gameSize = "100"
    private var alignment = "center"

    // Surface lifecycle gate: native viewport/reset work only ever
    // lands on the live surface generation, serialized on one mutex.
    // #163 moved the viewport setter off main (ANR fix) but left it
    // unordered against surface create/destroy: an async apply could
    // land before the surface existed or after rotate tore it down,
    // racing Play!'s GS present path (SIGSEGV, exit reason 2).
    private val surfaceGate = ApexSurfaceGate()
    private val nativeSurfaceMutex = Mutex()
    private var lastViewport: RectF? = null
    private var lastViewportGeneration = 0

    @Volatile
    private var pendingViewport: RectF? = null

    suspend fun updateViewport(area: RectF) {
        updateViewport(area, surfaceGate.currentGeneration())
    }

    private suspend fun updateViewport(
        area: RectF,
        requestedGeneration: Int,
    ) {
        val scaled =
            if (gameSize == "100") {
                area
            } else {
                val bounds =
                    GameViewport(area.left, area.top, area.right, area.bottom).scaled(gameSize, alignment)
                RectF(bounds.left, bounds.top, bounds.right, bounds.bottom)
            }
        val clean =
            ApexSurfaceGate.sanitize(
                ApexSurfaceGate.Rect(scaled.left, scaled.top, scaled.right, scaled.bottom),
            ) ?: return
        val viewport = RectF(clean.left, clean.top, clean.right, clean.bottom)
        when (val decision = surfaceGate.decide(requestedGeneration)) {
            is ApexSurfaceGate.Decision.DropStale -> {
                Timber.w("Dropping stale viewport for dead surface generation")
                return
            }
            ApexSurfaceGate.Decision.Defer -> {
                // No live surface yet (early layout, mid-rotate): keep
                // the newest intent, apply on surfaceChanged.
                pendingViewport = viewport
                return
            }
            is ApexSurfaceGate.Decision.Apply -> applyViewport(viewport, decision.generation)
        }
    }

    private suspend fun applyViewport(
        viewport: RectF,
        generation: Int,
    ) {
        // Layout passes repeat identical bounds (menu open, OSD ticks);
        // only a real change for this generation touches native.
        if (viewport == lastViewport && generation == lastViewportGeneration) return
        val view = retroGameViewFlow()
        nativeSurfaceMutex.withLock {
            // Recheck inside the lock: rotate may have destroyed the
            // surface while this apply waited its turn.
            if (!surfaceGate.isAlive(generation)) {
                pendingViewport = viewport
                return
            }
            if (viewport == lastViewport && generation == lastViewportGeneration) return
            lastViewport = RectF(viewport)
            lastViewportGeneration = generation
            pendingViewport = null
            val startedAt = android.os.SystemClock.elapsedRealtime()
            try {
                withContext(Dispatchers.IO) { view.viewport = viewport }
            } catch (e: IllegalStateException) {
                if (e.message?.contains("session is closed") != true) throw e
                Timber.w("Ignoring viewport update after emulator session closed")
            }
            val tookMs = android.os.SystemClock.elapsedRealtime() - startedAt
            if (tookMs > 250) Timber.w("Viewport update took ${tookMs}ms")
            val surface = surfaceGate.surfaceSize()
            GameExitDiagnostics.recordAction(
                appContext,
                "viewport applied gen=$generation rect=" +
                    "%.3f,%.3f-%.3f,%.3f".format(
                        viewport.left,
                        viewport.top,
                        viewport.right,
                        viewport.bottom,
                    ) + " surface=${surface?.let { "${it.first}x${it.second}" } ?: "none"}",
            )
        }
    }

    /** Native reset, serialized with viewport/surface transitions. */
    suspend fun resetCore() {
        val view = retroGameViewFlow()
        nativeSurfaceMutex.withLock {
            withContext(Dispatchers.IO) { view.reset() }
        }
        GameExitDiagnostics.recordAction(appContext, "core reset")
    }

    private var sessionCoreConfig = systemCoreConfig
    private var loadDiagnostic = "system=${system.id} core=${systemCoreConfig.coreID.coreName}"
    private var sessionRumbleEnabled = false
    private val gameState: MutableStateFlow<GameState> = MutableStateFlow(GameState.Uninitialized)

    private val retroGameViewFlow = MutableStateFlow<GLRetroView?>(null)
    var retroGameView: GLRetroView? by MutableStateProperty(retroGameViewFlow)

    fun getGameState(): Flow<GameState> = gameState

    suspend fun initialize(
        applicationContext: Context,
        game: Game,
        systemCoreConfig: SystemCoreConfig,
        gameLoader: GameLoader,
        requestLoadSave: Boolean,
    ) {
        val currentState = gameState.value
        if (currentState != GameState.Uninitialized) return

        val autoSaveEnabled = settingsManager.autoSave()
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val lowRamDevice = activityManager.isLowRamDevice
        val memoryInfo = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        val ps2SafeMode =
            system.id == SystemID.PS2 &&
                Ps2SafeMode.shouldForceSpeed(
                    totalMemBytes = memoryInfo.totalMem,
                    lowRamDevice = lowRamDevice,
                    previousNativeCrash = GameExitDiagnostics.previousPlayNativeCrash(appContext),
                )
        if (ps2SafeMode) {
            recordNativeStage("Play! safe mode: forcing SPEED profile")
        }
        val video =
            settingsManager
                .gameVideoSettings(system.id)
                .let { settings ->
                    if (ps2SafeMode) settings.copy(profile = PerformanceProfile.SPEED) else settings
                }.resolve(
                    lowRam = lowRamDevice,
                    glesVersion = appContext.getGLSLVersion(),
                ).let {
                    if (system.id == SystemID.PS2 ||
                        system.id == SystemID.GAMECUBE ||
                        system.id == SystemID.DREAMCAST
                    ) {
                        it.copy(screenFilter = "smooth", hdQuality = null, immersiveMode = false)
                    } else {
                        it
                    }
                }
        // Keep the same defaults when returning from the in-game options menu.
        sessionCoreConfig = video.profile.configure(systemCoreConfig)
        alignment = settingsManager.viewportAlignment()
        gameSize = settingsManager.gameSize()
        // Crackle-prone sessions keep the stable audio buffer; see GameplaySmoothness.
        val lowLatencyAudio =
            GameplaySmoothness.resolveLowLatencyAudio(
                userEnabled =
                    settingsManager.lowLatencyAudio() &&
                        system.id != SystemID.GAMECUBE &&
                        system.id != SystemID.PS2 &&
                        system.id != SystemID.DREAMCAST,
                lowRamDevice = lowRamDevice,
                speedProfile = video.profile == PerformanceProfile.SPEED,
            )
        sessionRumbleEnabled = sessionCoreConfig.rumbleSupported && settingsManager.enableRumble()
        val directLoad = settingsManager.allowDirectGameLoad()
        // Decisive crash context without title/path: which system/core the
        // library row selected, container, source scheme and load route.
        loadDiagnostic =
            "system=${game.systemId} core=${sessionCoreConfig.coreID.coreName} " +
            "ext=${game.fileName.substringAfterLast('.', "none").lowercase()} " +
            "source=${game.fileUri.substringBefore(':', "unknown")} " +
            "directLoad=$directLoad ps2SafeMode=$ps2SafeMode"
        recordNativeStage("Loading $loadDiagnostic")

        val hasMicrophonePermission =
            ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED

        val enableMicrophone = systemCoreConfig.supportsMicrophone && hasMicrophonePermission

        val loadingStatesFlow =
            gameLoader.load(
                applicationContext,
                game,
                requestLoadSave && autoSaveEnabled,
                sessionCoreConfig,
                directLoad,
            )

        loadingStatesFlow
            .flowOn(Dispatchers.IO)
            .catch {
                val message =
                    if (it is GameLoaderException) {
                        getErrorMessage(it.error)
                    } else {
                        ""
                    }
                sideEffects.requestFailureFinish(message)
            }.debounce(200)
            .collect { loadingState ->
                gameState.value =
                    if (loadingState is GameLoader.LoadingState.Ready) {
                        Timber.i("Setting state to loaded")
                        val retroViewData =
                            buildRetroViewData(
                                applicationContext,
                                systemCoreConfig,
                                loadingState.gameData,
                                video,
                                alignment,
                                lowLatencyAudio,
                                sessionRumbleEnabled,
                                enableMicrophone,
                            )
                        GameState.Loaded(
                            gameData = loadingState.gameData,
                            retroViewData = retroViewData,
                            video = video,
                        )
                    } else {
                        GameState.Loading(getLoadingMessage(loadingState))
                    }
            }
    }

    fun createRetroView(
        context: Context,
        lifecycle: LifecycleOwner,
    ): Pair<GameLoader.GameData, GLRetroView> {
        val currentState = gameState.value
        if (currentState is GameState.Ready) {
            // AndroidView can be recreated (rotation, resume, recomposition)
            // after the first creation moved state Loaded -> Ready. Returning
            // the existing view keeps that from crashing the session with
            // IllegalStateException("Game is not loaded.").
            val existingView = retroGameViewFlow.value
            val existingData = createdGameData
            if (existingView != null && existingData != null) {
                return existingData to existingView
            }
        }
        if (currentState !is GameState.Loaded) throw IllegalStateException("Game is not loaded.")

        createdGameData = currentState.gameData
        val game = currentState.gameData.game
        // These variables reach the core through GLRetroViewData at
        // creation. Seeding the applied set stops the RESUMED flow
        // re-pushing identical values via updateVariables() into a
        // core still in early GS boot (PS2 SIGSEGV window).
        lastAppliedVariables = currentState.gameData.coreVariables.toList()
        recordNativeStage("Preparing ${sessionCoreConfig.coreID.coreName} view")
        GameExitDiagnostics.recordAction(
            appContext,
            "core view created serial=${currentState.gameData.discSerial ?: "unknown"} " +
                "format=${game.fileName.substringAfterLast('.', "?").lowercase()} " +
                "load=${if (currentState.gameData.gameFiles is RomFiles.Virtual) "direct" else "file"} " +
                "core=${sessionCoreConfig.coreID.coreName} " +
                "profile=${currentState.video.profile.key} " +
                "surfaceCap=${currentState.video.profile.maxHeight ?: "native"} " +
                "vars=" +
                currentState.gameData.coreVariables.joinToString(",") {
                    "${it.key}=${it.value}"
                },
        )
        if (CheatFormat.forSystem(game.systemId) != null) {
            cheats = CheatCodes(SharedPreferencesHelper.getSharedPreferences(appContext), game)
        }
        val result =
            GLRetroView(context, currentState.retroViewData)
                .apply {
                    isFocusable = false
                    isFocusableInTouchMode = false
                }

        if (currentState.video.profile.maxHeight != null) {
            val video = currentState.video
            // Dedupe: layout passes fire constantly (menu, OSD,
            // overlay); re-issuing setFixedSize for the same size
            // churns the EGL surface under a booting core.
            var appliedFixedSize: Pair<Int, Int>? = null
            var appliedSizeFromLayout = false
            result.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                val size = video.fixedSurfaceSize(view.width, view.height)
                if (size == null) {
                    if (!appliedSizeFromLayout) {
                        appliedSizeFromLayout = true
                        appliedFixedSize = null
                        result.holder.setSizeFromLayout()
                    }
                } else if (size != appliedFixedSize) {
                    appliedFixedSize = size
                    appliedSizeFromLayout = false
                    result.holder.setFixedSize(size.first, size.second)
                }
            }
        }

        requestFixedFrameRate(result)

        if (!system.hasTouchScreen) {
            result.disableTouchEvents()
        }

        recordNativeStage("Initializing ${sessionCoreConfig.coreID.coreName} native core")
        lifecycle.lifecycle.addObserver(result)

        // No debug getVariables() probe here: debug APKs are the
        // daily-driver build, and querying a busy Play! core on the
        // main thread is an ANR risk for zero user benefit.

        if (currentState.gameData.recoveredSave) {
            sideEffects.showToast(appContext.getString(R.string.game_toast_save_recovered))
        }
        retroGameViewFlow.value = result
        gameState.value = GameState.Ready
        scope.launch {
            if (system.id == SystemID.PS2 || system.id == SystemID.DREAMCAST) {
                // Hardware cores can submit frames that present black;
                // FrameRendered alone proved nothing for Dreamcast CDI.
                // Track submitted/dupe/audio/probe so a black screen
                // report carries the exact native state.
                val isDreamcast = system.id == SystemID.DREAMCAST
                val label = if (isDreamcast) "Flycast" else "Play!"

                fun audioFrames() =
                    if (isDreamcast) {
                        LibretroDroid.getFlycastAudioFrames()
                    } else {
                        LibretroDroid.getPlayAudioFrames()
                    }

                fun videoProbe() =
                    if (isDreamcast) {
                        LibretroDroid.getFlycastVideoProbe()
                    } else {
                        LibretroDroid.getPlayVideoProbe()
                    }

                fun dupeFrames() = if (isDreamcast) LibretroDroid.getFlycastDupeFrames() else 0
                recordNativeStage("$label initialized; waiting for native video")
                var lastStage = ""
                var firstFrameRecorded = false
                repeat(20) {
                    delay(1000)
                    val videoFrames = LibretroDroid.getSubmittedVideoFrames()
                    if (videoFrames > 0 && !firstFrameRecorded) {
                        firstFrameRecorded = true
                        GameExitDiagnostics.recordAction(
                            appContext,
                            "$label first video frame submitted",
                        )
                    }
                    if (videoProbe() == 2) {
                        recordNativeStage("$label nonblack output detected")
                        // Heartbeat: a later native crash then reports how far
                        // gameplay got instead of staying at first output.
                        repeat(20) { beat ->
                            delay(30_000)
                            recordNativeStage("$label running heartbeat ${beat + 1}")
                        }
                        return@launch
                    }
                    if (it % 2 == 1) {
                        val stage =
                            "$label video=$videoFrames dupe=${dupeFrames()} " +
                                "audio=${audioFrames()} probe=${videoProbe()}"
                        if (stage != lastStage) {
                            lastStage = stage
                            recordNativeStage(stage)
                        }
                    }
                }
                if (lifecycle.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    val video = LibretroDroid.getSubmittedVideoFrames()
                    val audio = audioFrames()
                    val probe = videoProbe()
                    recordNativeStage(
                        "$label video=$video dupe=${dupeFrames()} audio=$audio probe=$probe",
                    )
                    val message =
                        appContext.getString(
                            if (isDreamcast) {
                                R.string.dreamcast_boot_diagnostic
                            } else {
                                R.string.ps2_boot_diagnostic
                            },
                            video,
                            audio,
                            probe,
                        )
                    sideEffects.showToast(message)
                }
            } else {
                result.getGLRetroEvents().filterIsInstance<GLRetroView.GLRetroEvents.FrameRendered>().first()
                recordNativeStage("Running ${sessionCoreConfig.coreID.coreName}: first frame rendered")
            }
        }

        return currentState.gameData to result
    }

    private fun recordNativeStage(stage: String) {
        GameExitDiagnostics.record(appContext, stage)
        if (Build.VERSION.SDK_INT >= 30) {
            runCatching {
                appContext
                    .getSystemService(ActivityManager::class.java)
                    ?.setProcessStateSummary(stage.toByteArray(Charsets.UTF_8))
            }
        }
    }

    suspend fun retroGameViewFlow() =
        retroGameViewFlow
            .filterNotNull()
            .first()

    suspend fun waitRetroGameViewInitialized() {
        retroGameViewFlow()
    }

    suspend inline fun <reified T> waitGLEvent() {
        val retroView = retroGameViewFlow()
        retroView
            .getGLRetroEvents()
            .filterIsInstance<T>()
            .first()
    }

    /**
     * Surface lifecycle gate + fixed 60 Hz source-rate hint. Every
     * creation starts a new generation; viewport work deferred while
     * no surface is alive flushes on the first sane surfaceChanged,
     * and the last viewport reapplies after a recreate (rotate).
     * Frame-rate hint is a no-op below API 30; gating is not.
     */
    private fun requestFixedFrameRate(view: GLRetroView) {
        view.holder.addCallback(
            object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) {
                    val generation = surfaceGate.surfaceCreated()
                    GameExitDiagnostics.recordAction(
                        appContext,
                        "surface created gen=$generation",
                    )
                    applyFrameRate(holder)
                }

                override fun surfaceChanged(
                    holder: SurfaceHolder,
                    format: Int,
                    width: Int,
                    height: Int,
                ) {
                    val generation = surfaceGate.surfaceChanged(width, height)
                    GameExitDiagnostics.recordAction(
                        appContext,
                        "surface changed ${width}x$height gen=${generation ?: -1}",
                    )
                    applyFrameRate(holder)
                    if (generation != null) {
                        pendingViewport?.let { pending ->
                            scope.launch { updateViewport(pending, generation) }
                        }
                    }
                }

                override fun surfaceDestroyed(holder: SurfaceHolder) {
                    // Keep the last viewport as pending so the next
                    // surface generation reapplies it exactly once.
                    pendingViewport = pendingViewport ?: lastViewport
                    lastViewport = null
                    lastViewportGeneration = 0
                    val generation = surfaceGate.surfaceDestroyed()
                    GameExitDiagnostics.recordAction(
                        appContext,
                        "surface destroyed gen=$generation",
                    )
                }

                private fun applyFrameRate(holder: SurfaceHolder) {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
                    runCatching {
                        holder.surface.setFrameRate(
                            GameplaySmoothness.CORE_FRAME_RATE,
                            Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                        )
                    }
                }
            },
        )
    }

    private fun buildRetroViewData(
        appContext: Context,
        systemCoreConfig: SystemCoreConfig,
        gameData: GameLoader.GameData,
        video: GameVideoSettings,
        alignment: String,
        lowLatencyAudio: Boolean,
        requestRumble: Boolean,
        requestMicrophone: Boolean,
    ): GLRetroViewData =
        GLRetroViewData(appContext).apply {
            coreFilePath = gameData.coreLibrary

            when (val gameFiles = gameData.gameFiles) {
                is RomFiles.Standard -> {
                    gameFilePath = gameFiles.files.first().absolutePath
                }

                is RomFiles.Virtual -> {
                    gameVirtualFiles = gameFiles.files.map { VirtualFile(it.filePath, it.fd) }
                }
            }

            systemDirectory = gameData.systemDirectory.absolutePath
            savesDirectory = gameData.savesDirectory.absolutePath
            variables = gameData.coreVariables.map { Variable(it.key, it.value) }.toTypedArray()
            saveRAMState = gameData.saveRAMData
            shader = ShaderChooser.getShaderForSystem(video, system)
            viewportAlignment =
                when (alignment) {
                    "top" -> ViewportAlignment.TOP
                    "bottom" -> ViewportAlignment.BOTTOM
                    else -> ViewportAlignment.CENTER
                }
            preferLowLatencyAudio = lowLatencyAudio
            rumbleEventsEnabled = requestRumble
            skipDuplicateFrames = systemCoreConfig.skipDuplicateFrames
            enableMicrophone = requestMicrophone
            immersiveMode = buildImmersiveModeConfiguration(video.immersiveMode)
        }

    private fun buildImmersiveModeConfiguration(enableImmersiveMode: Boolean): ImmersiveMode? =
        if (enableImmersiveMode) {
            ImmersiveMode(blendFactor = 0.05f)
        } else {
            null
        }

    private fun getLoadingMessage(loadingState: GameLoader.LoadingState): String =
        when (loadingState) {
            is GameLoader.LoadingState.LoadingCore -> {
                appContext.getString(com.pheremsicario.apexrgs.ext.R.string.game_loading_download_core)
            }

            is GameLoader.LoadingState.LoadingGame -> {
                appContext.getString(R.string.game_loading_preparing_game)
            }

            else -> ""
        }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)

        owner.launchOnState(Lifecycle.State.STARTED) {
            initializeRetroGameViewErrorsFlow()
        }

        owner.launchOnState(Lifecycle.State.RESUMED) {
            initializeCoreVariablesFlow()
            applyCheats()
        }

        owner.launchOnState(Lifecycle.State.RESUMED) {
            initializeRumbleFlow()
        }
    }

    private suspend fun applyCheats() {
        val store = cheats ?: return
        val codes = store.active()
        val view = retroGameViewFlow()
        waitGLEvent<GLRetroView.GLRetroEvents.FrameRendered>()
        // Reset and replace together between frames. Keep the applied list on the GL thread.
        view.queueEvent {
            if (appliedCodes == codes) return@queueEvent
            try {
                LibretroDroid.resetCheat()
                codes.forEachIndexed { index, code ->
                    view.setCheat(index, true, code, useEmulationThread = false)
                }
                appliedCodes = codes
            } catch (e: Exception) {
                runCatching { LibretroDroid.resetCheat() }
                appliedCodes = emptyList()
                sideEffects.showToast(appContext.getString(R.string.cheats_failed))
            }
        }
    }

    private suspend fun initializeCoreVariablesFlow() {
        try {
            waitRetroGameViewInitialized()
            // Same game key as load: the PCSX pad-type override
            // must be reapplied here too, or a stale saved
            // cv_psx_*pad1type would revert the pad on resume.
            val options =
                coreVariablesManager.getOptionsForCore(system.id, sessionCoreConfig, gameKey)
            // A resume after closing the menu must respect "Applies next start".
            if (system.id == SystemID.DREAMCAST) {
                val changed =
                    options.filterNot {
                        FlycastOptions.isRestartRequired(it.key) || it in lastAppliedVariables.orEmpty()
                    }
                pushCoreVariables(changed)
            } else {
                updateCoreVariables(options)
            }
        } catch (e: Exception) {
            Timber.e(e)
        }
    }

    private suspend fun initializeRumbleFlow() {
        val retroGameView = retroGameViewFlow()
        if (sessionRumbleEnabled) {
            rumbleManager.collectAndProcessRumbleEvents(retroGameView.getRumbleEvents())
        }
    }

    private suspend fun initializeRetroGameViewErrorsFlow() {
        retroGameViewFlow()
            .getGLRetroErrors()
            .catch { Timber.e(it, "Exception in GLRetroErrors. Ironic.") }
            .collect { handleRetroViewError(it) }
    }

    private var lastAppliedVariables: List<CoreVariable>? = null

    /**
     * Apply core variables off the main thread, only when they changed.
     * This runs on every RESUMED (menu return, background/foreground);
     * re-pushing identical Play! variables into a busy core on main
     * each resume is needless ANR exposure. Initial values already
     * reach the core through GLRetroViewData.variables at creation.
     */
    private suspend fun updateCoreVariables(options: List<CoreVariable>) {
        if (options.toSet() == lastAppliedVariables?.toSet()) return
        lastAppliedVariables = options
        val updatedVariables =
            options
                .map { Variable(it.key, it.value) }
                .toTypedArray()
        updatedVariables.forEach {
            Timber.i("Updating core variable: ${it.key} ${it.value}")
        }
        try {
            withContext(Dispatchers.IO) {
                retroGameView?.updateVariables(*updatedVariables)
            }
        } catch (e: IllegalStateException) {
            if (e.message?.contains("session is closed") != true) throw e
            Timber.w("Ignoring core variable update after emulator session closed")
        }
    }

    /**
     * Push a small variable set into the running core now (live
     * PCSX pad-type sync on pad switch) and fold it into
     * [lastAppliedVariables] so the resume re-push compares
     * against the truth instead of reverting it.
     */
    suspend fun pushCoreVariables(variables: List<CoreVariable>) {
        if (variables.isEmpty()) return
        lastAppliedVariables =
            (
                lastAppliedVariables.orEmpty().associateBy { it.key } +
                    variables.associateBy { it.key }
            ).values.toList()
        try {
            withContext(Dispatchers.IO) {
                retroGameView?.updateVariables(
                    *variables.map { Variable(it.key, it.value) }.toTypedArray(),
                )
            }
        } catch (e: IllegalStateException) {
            if (e.message?.contains("session is closed") != true) throw e
            Timber.w("Ignoring core variable push after emulator session closed")
        }
    }

    private fun handleRetroViewError(errorCode: Int) {
        Timber.e("Error in GLRetroView $errorCode")
        recordNativeStage("Native view error: $errorCode $loadDiagnostic")
        val gameLoaderError =
            when (errorCode) {
                GLRetroView.ERROR_GL_NOT_COMPATIBLE -> GameLoaderError.GLIncompatible
                GLRetroView.ERROR_LOAD_GAME -> GameLoaderError.LoadGame
                GLRetroView.ERROR_LOAD_LIBRARY -> GameLoaderError.LoadCore
                GLRetroView.ERROR_SERIALIZATION -> GameLoaderError.Saves
                else -> GameLoaderError.Generic
            }

        sideEffects.requestFailureFinish(getErrorMessage(gameLoaderError))
    }

    private fun getErrorMessage(gameError: GameLoaderError): String {
        val message =
            when (gameError) {
                is GameLoaderError.GLIncompatible -> {
                    appContext.getString(R.string.game_loader_error_gl_incompatible)
                }
                is GameLoaderError.Generic -> {
                    appContext.getString(R.string.game_loader_error_generic)
                }
                is GameLoaderError.LoadCore -> {
                    appContext.getString(com.pheremsicario.apexrgs.ext.R.string.game_loader_error_load_core)
                }
                is GameLoaderError.LoadGame -> {
                    appContext.getString(R.string.game_loader_error_load_game)
                }
                is GameLoaderError.AutoState -> {
                    appContext.getString(R.string.game_loader_error_auto_state)
                }
                is GameLoaderError.Saves -> {
                    appContext.getString(R.string.game_loader_error_save)
                }
                GameLoaderError.InvalidPs2Disc -> appContext.getString(R.string.ps2_invalid_disc)
                GameLoaderError.Ps2DiscIndexedAsPs1 ->
                    appContext.getString(R.string.ps2_disc_indexed_as_ps1)
                GameLoaderError.InsufficientSpace -> appContext.getString(R.string.game_loader_space)
                is GameLoaderError.UnsupportedArchitecture -> {
                    appContext.getString(R.string.game_loader_error_unsupported_architecture)
                }
                is GameLoaderError.MissingBiosFiles -> {
                    appContext.getString(R.string.game_loader_error_missing_bios, gameError.missingFiles)
                }
            }

        return message
    }
}
