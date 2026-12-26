package com.pheremsicario.apexrgs.app.shared.game

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.unit.Density
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pheremsicario.apexrgs.R
import com.pheremsicario.apexrgs.app.mobile.feature.game.GameService
import com.pheremsicario.apexrgs.app.mobile.feature.settings.SettingsManager
import com.pheremsicario.apexrgs.app.shared.coreoptions.CoreOption
import com.pheremsicario.apexrgs.app.shared.game.viewmodel.ApexRailTab
import com.pheremsicario.apexrgs.app.shared.game.viewmodel.GameViewModelInput
import com.pheremsicario.apexrgs.app.shared.game.viewmodel.GameViewModelRetroGameView
import com.pheremsicario.apexrgs.app.shared.game.viewmodel.GameViewModelSaves
import com.pheremsicario.apexrgs.app.shared.game.viewmodel.GameViewModelSideEffects
import com.pheremsicario.apexrgs.app.shared.game.viewmodel.GameViewModelTilt
import com.pheremsicario.apexrgs.app.shared.game.viewmodel.GameViewModelTouchControls
import com.pheremsicario.apexrgs.app.shared.gamecrash.GameExitDiagnostics
import com.pheremsicario.apexrgs.app.shared.input.InputDeviceManager
import com.pheremsicario.apexrgs.app.shared.rumble.RumbleManager
import com.pheremsicario.apexrgs.app.shared.settings.ControllerConfigsManager
import com.pheremsicario.apexrgs.app.shared.settings.HapticFeedbackMode
import com.pheremsicario.apexrgs.app.shared.settings.PerformanceProfile
import com.pheremsicario.apexrgs.common.longAnimationDuration
import com.pheremsicario.apexrgs.lib.controller.ControllerConfig
import com.pheremsicario.apexrgs.lib.core.CoreVariablesManager
import com.pheremsicario.apexrgs.lib.core.FlycastOptions
import com.pheremsicario.apexrgs.lib.core.PcsxRearmedOptions
import com.pheremsicario.apexrgs.lib.game.GameLoader
import com.pheremsicario.apexrgs.lib.library.GameSystem
import com.pheremsicario.apexrgs.lib.library.SystemCoreConfig
import com.pheremsicario.apexrgs.lib.library.SystemID
import com.pheremsicario.apexrgs.lib.library.db.entity.Game
import com.pheremsicario.apexrgs.lib.saves.SavesManager
import com.pheremsicario.apexrgs.lib.saves.StatesManager
import com.pheremsicario.apexrgs.lib.saves.StatesPreviewManager
import com.pheremsicario.apexrgs.touchinput.apex.ApexEvent
import com.pheremsicario.apexrgs.touchinput.radial.sensors.ApexTiltState
import com.pheremsicario.apexrgs.touchinput.radial.sensors.TiltConfiguration
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerSettingsManager
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class BaseGameScreenViewModel(
    private val appContext: Context,
    private val game: Game,
    settingsManager: SettingsManager,
    private val inputDeviceManager: InputDeviceManager,
    controllerConfigsManager: ControllerConfigsManager,
    private val system: GameSystem,
    private val systemCoreConfig: SystemCoreConfig,
    private val sharedPreferences: SharedPreferences,
    savesManager: SavesManager,
    statesManager: StatesManager,
    statesPreviewManager: StatesPreviewManager,
    coreVariablesManager: CoreVariablesManager,
    rumbleManager: RumbleManager,
) : ViewModel(),
    DefaultLifecycleObserver {
    class Factory(
        private val appContext: Context,
        private val game: Game,
        private val settingsManager: SettingsManager,
        private val inputDeviceManager: InputDeviceManager,
        private val controllerConfigsManager: ControllerConfigsManager,
        private val system: GameSystem,
        private val systemCoreConfig: SystemCoreConfig,
        private val sharedPreferences: SharedPreferences,
        private val savesManager: SavesManager,
        private val statesManager: StatesManager,
        private val statesPreviewManager: StatesPreviewManager,
        private val coreVariablesManager: CoreVariablesManager,
        private val rumbleManager: RumbleManager,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BaseGameScreenViewModel(
                appContext,
                game,
                settingsManager,
                inputDeviceManager,
                controllerConfigsManager,
                system,
                systemCoreConfig,
                sharedPreferences,
                savesManager,
                statesManager,
                statesPreviewManager,
                coreVariablesManager,
                rumbleManager,
            ) as T
    }

    private val sideEffects = GameViewModelSideEffects(viewModelScope)
    val retroGameView =
        GameViewModelRetroGameView(
            appContext,
            system,
            systemCoreConfig,
            settingsManager,
            coreVariablesManager,
            sideEffects,
            rumbleManager,
            viewModelScope,
            gameKey = "${game.systemId}|${game.fileUri}",
        )
    private val tilt = GameViewModelTilt(appContext, settingsManager)
    private val inputs =
        GameViewModelInput(
            appContext,
            system,
            systemCoreConfig,
            inputDeviceManager,
            controllerConfigsManager,
            retroGameView,
            tilt,
            sideEffects,
            gameKey = "${game.systemId}|${game.fileUri}",
        )
    private val touchControls =
        GameViewModelTouchControls(
            settingsManager,
            TouchControllerSettingsManager(sharedPreferences),
            retroGameView,
            inputs,
            tilt,
            viewModelScope,
            gameKey = "${game.systemId}|${game.fileUri}",
            gameTitle = game.displayName(),
        )
    private val saves =
        GameViewModelSaves(
            appContext,
            system,
            game,
            systemCoreConfig,
            retroGameView,
            settingsManager,
            savesManager,
            statesManager,
            statesPreviewManager,
            sideEffects,
        )

    val supportsQuickSave = systemCoreConfig.statesSupported
    val supportsFastForward = system.fastForwardSupport
    val hasQuickSave = saves.hasQuickSave
    private val playback =
        GamePlayback(sharedPreferences.getBoolean(appContext.getString(R.string.pref_key_mute_fast_forward), false))
    val fastForward = playback.fastForward
    val soundEnabled get() = playback.soundEnabled
    val loadingState = MutableStateFlow(false)

    // Rail-menu state: real core options, discs, slots, physical pads.
    val railCoreOptions = MutableStateFlow<List<ApexMenuCoreOption>>(emptyList())
    val railCoreOptionsLoading = MutableStateFlow(false)
    val railDiskState = MutableStateFlow(0 to 1)
    val railSlotDates = MutableStateFlow<List<Long?>>(emptyList())
    val railPhysicalPads = MutableStateFlow<List<String>>(emptyList())
    val railGpuRenderer = MutableStateFlow<String?>(null)

    /** PSX BIOS/HLE status line for the Fixes tab; null off PSX. */
    val railPsxBiosStatus = MutableStateFlow<String?>(null)

    /** Port-1 pad type options (DualShock/Standard on PSX). */
    val railPadOptions: List<ControllerConfig> get() = inputs.availablePadOptions()
    val railSelectedPad = MutableStateFlow<ControllerConfig?>(null)

    /** Boot pad at load/last restart; differs from selected = show recovery. */
    val railActivePad = MutableStateFlow<ControllerConfig?>(null)
    val railAcceptedControllerId = MutableStateFlow<Int?>(null)
    val railControllerMatchNote = MutableStateFlow<String?>(null)
    val railPhysicalAnalogEvents = MutableStateFlow(0L)
    val railTouchAnalogEvents = MutableStateFlow(0L)
    val railLastTouchAnalog = MutableStateFlow<String?>(null)
    val railTouchButtonEvents = MutableStateFlow(0L)
    val railLastTouchButton = MutableStateFlow<String?>(null)

    fun setRailPadType(controllerName: String) {
        viewModelScope.launch {
            inputs.setPadType(controllerName)
            railSelectedPad.value = inputs.selectedPad()
        }
    }

    /** PSX slot-1 memory card file name (identity unchanged). */
    val menuMemoryCardName: String
        get() = game.fileName.substringBeforeLast(".") + ".srm"
    val menuIsMultiDiscFile: Boolean
        get() = game.fileName.endsWith(".m3u", ignoreCase = true)
    val fastForwardSpeed =
        MutableStateFlow(sharedPreferences.getInt(PREF_FF_SPEED, 2).coerceIn(2, 8))
    val frameLimit =
        MutableStateFlow(sharedPreferences.getBoolean(PREF_FRAME_LIMIT, true))

    // Automatic Save Progress: same pref the exit/launch autosave
    // path reads (pref_key_autosave, default on).
    val railAutoSaveEnabled =
        MutableStateFlow(sharedPreferences.getBoolean(PREF_AUTOSAVE, true))
    val railAutoSaveDate = MutableStateFlow<Long?>(null)

    fun setRailAutoSaveEnabled(enabled: Boolean) {
        railAutoSaveEnabled.value = enabled
        sharedPreferences.edit().putBoolean(PREF_AUTOSAVE, enabled).apply()
    }

    fun deleteRailAutoSave() {
        viewModelScope.launch {
            if (saves.deleteAutoSave()) railAutoSaveDate.value = null
        }
    }

    val menuSystemLabel: String get() = appContext.getString(system.titleResId)
    val menuCoreName: String get() = systemCoreConfig.coreID.coreName
    val menuSystemId: String get() = system.id.dbname
    val menuCoverUrl: String? get() = game.displayCoverUrl()
    val menuFormat: String
        get() =
            game.fileName
                .substringAfterLast('.', "")
                .uppercase()
                .ifBlank { "ROM" }
    val menuChangedCoreOptions: Int
        get() =
            ApexMenuCoreOptions.changedCount(
                railCoreOptions.value,
                systemCoreConfig.defaultSettings.associate { it.key to it.value },
            )
    val hasMultiDisk: Boolean get() = system.hasMultiDiskSupport
    val menuPerformanceProfileKey: String get() = PerformanceProfile.preferenceKey(system.id)

    init {
        viewModelScope.launch {
            inputDeviceManager.getGamePadsObservable().collect { pads ->
                railPhysicalPads.value = pads.map { it.name }
            }
        }
        viewModelScope.launch {
            // Live-selected pad; railActivePad keeps the boot
            // pad for switch-back recovery.
            inputs.selectedPadState.collect { pad ->
                railSelectedPad.value = pad
            }
        }
        viewModelScope.launch {
            inputs.activePad.collect { pad -> railActivePad.value = pad }
        }
        viewModelScope.launch {
            inputs.acceptedControllerIds.collect { ids ->
                railAcceptedControllerId.value = ids[0]
            }
        }
        viewModelScope.launch {
            inputs.controllerMatchNote.collect { note ->
                railControllerMatchNote.value = note
            }
        }
        viewModelScope.launch {
            inputs.physicalAnalogEvents.collect { count ->
                railPhysicalAnalogEvents.value = count
            }
        }
        viewModelScope.launch {
            touchControls.touchAnalogEvents.collect { count ->
                railTouchAnalogEvents.value = count
            }
        }
        viewModelScope.launch {
            touchControls.lastTouchAnalog.collect { last ->
                railLastTouchAnalog.value = last
            }
        }
        viewModelScope.launch {
            touchControls.touchButtonEvents.collect { count ->
                railTouchButtonEvents.value = count
            }
        }
        viewModelScope.launch {
            touchControls.lastTouchButton.collect { last ->
                railLastTouchButton.value = last
            }
        }
    }

    private inline fun withLoading(block: () -> Unit) {
        loadingState.value = true
        try {
            block()
        } finally {
            loadingState.value = false
        }
    }

    fun getGameState(): Flow<GameViewModelRetroGameView.GameState> = retroGameView.getGameState()

    fun getSideEffects(): Flow<GameViewModelSideEffects.UiEffect> = sideEffects.getUiEffects()

    fun getTiltConfiguration(): Flow<TiltConfiguration> = tilt.getTiltConfiguration()

    fun getSimulatedTiltEvents(): Flow<ApexTiltState> = tilt.getSimulatedTiltEvents()

    fun getTouchControlsSettings(
        density: Density,
        insets: WindowInsets,
    ): Flow<TouchControllerSettingsManager.Settings?> = touchControls.getTouchControlsSettings(density, insets)

    fun getTouchHapticFeedbackMode(): Flow<HapticFeedbackMode> = touchControls.getTouchHapticFeedbackMode()

    private var autoSaveRestoreStarted = false

    fun createRetroView(
        context: Context,
        lifecycle: LifecycleOwner,
    ): GLRetroView {
        val (gameData, result) = retroGameView.createRetroView(context, lifecycle)
        // View recreation returns the existing view; only restore once.
        if (!autoSaveRestoreStarted) {
            autoSaveRestoreStarted = true
            viewModelScope.launch {
                gameData.quickSaveData?.let {
                    saves.restoreAutoSaveAsync(it)
                }
            }
        }
        return result
    }

    suspend fun loadGame(
        applicationContext: Context,
        game: Game,
        systemCoreConfig: SystemCoreConfig,
        gameLoader: GameLoader,
        requestLoadSave: Boolean,
    ) {
        Timber.i("Calling load game: $game")
        retroGameView.initialize(applicationContext, game, systemCoreConfig, gameLoader, requestLoadSave)
    }

    fun showEditControls(
        show: Boolean,
        initialTab: ApexRailTab = ApexRailTab.PLAY,
    ) {
        touchControls.showEditControls(show, initialTab)
    }

    /** Primary in-game menu: right-side rail + panel, Game tab first. */
    fun openRailMenu() {
        touchControls.openRailMenu(ApexRailTab.PLAY)
    }

    fun isEditControlShown(): Flow<Boolean> = touchControls.isEditControlsShown()

    fun railMenuInitialTab(): Flow<ApexRailTab> = touchControls.railMenuInitialTab()

    fun railMenuOpenCount(): Flow<Int> = touchControls.railMenuOpenCount()

    fun updateTouchControllerSettings(touchControllerSettings: TouchControllerSettingsManager.Settings) {
        touchControls.updateTouchControllerSettings(touchControllerSettings)
    }

    fun resetTouchControls() {
        touchControls.resetTouchControls()
    }

    fun resetSystemTouchControls() {
        touchControls.resetSystemTouchControls()
    }

    fun saveTouchControlsAsSystemDefault(settings: TouchControllerSettingsManager.Settings) {
        touchControls.saveTouchControlsAsSystemDefault(settings)
    }

    fun getTouchControlPresets(): Flow<Map<String, TouchControllerSettingsManager.Settings>> =
        touchControls.getTouchControlPresets()

    fun saveTouchControlPreset(
        name: String,
        settings: TouchControllerSettingsManager.Settings,
    ) {
        touchControls.saveTouchControlPreset(name, settings)
    }

    fun deleteTouchControlPreset(name: String) {
        touchControls.deleteTouchControlPreset(name)
    }

    fun duplicateTouchControlPreset(name: String) {
        touchControls.duplicateTouchControlPreset(name)
    }

    fun touchControlsGameTitle(): String = touchControls.gameTitle

    fun onScreenOrientationChanged(orientation: TouchControllerSettingsManager.Orientation) {
        touchControls.updateScreenOrientation(orientation)
    }

    fun isTouchControllerVisible(): Flow<Boolean> = touchControls.isTouchControllerVisible()

    fun getTouchControllerConfig(): Flow<ControllerConfig> = touchControls.getTouchControllerConfig()

    fun changeTiltConfiguration(tiltConfig: TiltConfiguration) {
        tilt.changeTiltConfiguration(tiltConfig)
    }

    suspend fun saveSlot(index: Int) {
        if (loadingState.value) return
        withLoading {
            saves.saveSlot(index)
        }
    }

    suspend fun loadSlot(index: Int) {
        if (loadingState.value) return
        withLoading {
            saves.loadSlot(index)
        }
    }

    fun saveQuickSave() {
        Timber.d("Saving quick save")
        if (!supportsQuickSave || loadingState.value) return
        withLoading {
            saves.saveQuickSave()
        }
    }

    fun loadQuickSave() {
        Timber.d("Loading quick save")
        if (!supportsQuickSave || loadingState.value) return
        withLoading {
            saves.loadQuickSave()
        }
    }

    /**
     * Load everything the rail menu shows inline: exposed core options
     * (IO, never main — a busy core must not ANR the menu), disc state
     * for multi-disc systems only, save-slot timestamps, GPU name.
     * PS2/Play! exposes no options, so its variables are never queried.
     */
    fun refreshRailMenuData() {
        viewModelScope.launch {
            // File stats off the main thread: menu must open instantly.
            withContext(Dispatchers.IO) {
                railSlotDates.value =
                    saves.slotInfo().map { if (it.exists) it.date else null }
                railAutoSaveDate.value =
                    saves.autoSaveInfo()?.let { if (it.exists) it.date else null }
            }
            if (system.hasMultiDiskSupport) {
                railDiskState.value =
                    withContext(Dispatchers.IO) {
                        val view = retroGameView.retroGameView
                        val current =
                            runCatching { view?.getCurrentDisk() ?: 0 }.getOrDefault(0)
                        val available =
                            runCatching { view?.getAvailableDisks() ?: 1 }.getOrDefault(1)
                        current to available.coerceAtLeast(1)
                    }
            }
            if (system.id == SystemID.PSX && railPsxBiosStatus.value == null) {
                railPsxBiosStatus.value =
                    try {
                        val biosManager =
                            com.pheremsicario.apexrgs.lib.bios.BiosManager(
                                com.pheremsicario.apexrgs.lib.storage
                                    .DirectoriesManager(appContext),
                            )
                        val detected =
                            biosManager
                                .getBiosInfoAsync()
                                .detected
                                .filter { it.systemID == SystemID.PSX }
                                .map { "${it.description} (${it.libretroFileName})" }
                        PcsxRearmedOptions.biosStatusText(detected, game.displayName())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        PcsxRearmedOptions.biosStatusText(emptyList(), game.displayName())
                    }
            }
            if (railGpuRenderer.value == null) {
                railGpuRenderer.value =
                    withContext(Dispatchers.IO) { queryGpuRenderer() }
            }
            // Core options are cached after the first load this
            // session: re-querying the core (Dolphin especially) on
            // every menu open contends with emulation and made taps
            // feel delayed. Changes apply to the cached list in
            // setRailCoreOption, so it never goes stale in-session.
            if (railCoreOptions.value.isNotEmpty()) return@launch
            val exposed =
                systemCoreConfig.exposedSettings.map { it to false } +
                    systemCoreConfig.exposedAdvancedSettings.map { it to true }
            if (exposed.isEmpty()) {
                railCoreOptions.value = emptyList()
                return@launch
            }
            railCoreOptionsLoading.value = true
            try {
                val variables =
                    withContext(Dispatchers.IO) {
                        runCatching { retroGameView.retroGameView?.getVariables() }
                            .getOrNull()
                            ?.mapNotNull {
                                runCatching { CoreOption.fromLibretroDroidVariable(it) }
                                    .getOrNull()
                            }?.associateBy { it.variable.key }
                            ?: emptyMap()
                    }
                val exposedOptions =
                    exposed.mapNotNull { (setting, advanced) ->
                        val coreOption = variables[setting.key] ?: return@mapNotNull null
                        val values =
                            if (setting.values.isNotEmpty()) {
                                setting.values
                                    .filter { it.key in coreOption.optionValues }
                                    .map { it.key to appContext.getString(it.titleId) }
                            } else {
                                coreOption.optionValues.map { value ->
                                    value to
                                        value
                                            .replace('_', ' ')
                                            .replaceFirstChar { it.uppercase() }
                                }
                            }
                        if (values.isEmpty()) {
                            null
                        } else {
                            ApexMenuCoreOption(
                                key = setting.key,
                                title =
                                    curatedCoreOptionTitle(setting.key)
                                        ?: appContext.getString(setting.titleId),
                                values = values,
                                current = coreOption.variable.value,
                                advanced = advanced,
                                defaultValue =
                                    systemCoreConfig.defaultSettings
                                        .firstOrNull { it.key == setting.key }
                                        ?.value,
                                helpText =
                                    PcsxRearmedOptions.helpText(setting.key)
                                        ?: FlycastOptions.helpText(setting.key),
                                disabledReason = multitapDisabledReason(setting.key),
                            )
                        }
                    }
                // Every other option the core itself exposes also
                // surfaces (Fixes groups partition the full list), so
                // nothing is silently filtered by the whitelist above.
                // Dolphin showed only its 5 whitelisted settings while
                // the core exposes far more. Titles come from the
                // core's own option descriptions.
                val exposedKeys = exposedOptions.map { it.key }.toSet()
                val extraOptions =
                    variables.values
                        .filter { it.variable.key !in exposedKeys }
                        .mapNotNull { coreOption ->
                            val values =
                                coreOption.optionValues.distinct().map { value ->
                                    value to
                                        value
                                            .replace('_', ' ')
                                            .replaceFirstChar { it.uppercase() }
                                }
                            if (values.isEmpty()) {
                                null
                            } else {
                                ApexMenuCoreOption(
                                    key = coreOption.variable.key,
                                    title =
                                        curatedCoreOptionTitle(coreOption.variable.key)
                                            ?: coreOption.name
                                                .trim()
                                                .trimEnd(':')
                                                .ifBlank {
                                                    coreOption.variable.key
                                                        .replace('_', ' ')
                                                        .replaceFirstChar { it.uppercase() }
                                                },
                                    values = values,
                                    current = coreOption.variable.value,
                                    advanced = true,
                                    defaultValue =
                                        systemCoreConfig.defaultSettings
                                            .firstOrNull { it.key == coreOption.variable.key }
                                            ?.value,
                                    helpText =
                                        PcsxRearmedOptions.helpText(coreOption.variable.key)
                                            ?: FlycastOptions.helpText(coreOption.variable.key),
                                    disabledReason =
                                        multitapDisabledReason(coreOption.variable.key),
                                )
                            }
                        }.sortedBy { it.title.lowercase() }
                railCoreOptions.value = exposedOptions + extraOptions
            } finally {
                railCoreOptionsLoading.value = false
            }
        }
    }

    private fun curatedCoreOptionTitle(key: String): String? =
        PcsxRearmedOptions.curatedTitle(key) ?: FlycastOptions.curatedTitle(key)

    /**
     * Persist a core option and apply it live, except restart-required
     * options (resolution / render scale / texture scaling / backend):
     * pushing those into a running core crashed PPSSPP to the library
     * when Resolution changed live. Those only persist here and load
     * through CoreVariablesManager on next game start; the menu row
     * labels them "Applies next start" before the tap.
     */
    private fun multitapDisabledReason(key: String): String? =
        if (PcsxRearmedOptions.isMultitapKey(key)) {
            "Not routed by ApexRGS yet. Enabling it can break normal pad input, " +
                "so it stays disabled until frontend port routing works."
        } else {
            null
        }

    fun setRailCoreOption(
        key: String,
        value: String,
    ) {
        // Multitap is honesty-disabled: never persist or push it.
        if (PcsxRearmedOptions.isMultitapKey(key)) return
        // Pad type is synced from the Controller tab per game;
        // persisting it here would write a system-scoped cv_ pref
        // that leaks one game's pad into every PS1 game.
        if (PcsxRearmedOptions.isPadTypeKey(key)) return
        val option = railCoreOptions.value.firstOrNull { it.key == key }
        railCoreOptions.value =
            railCoreOptions.value.map {
                if (it.key == key) it.copy(current = value) else it
            }
        val prefKey = CoreVariablesManager.computeSharedPreferenceKey(key, system.id.dbname)
        sharedPreferences.edit().apply {
            if (value == "enabled" || value == "disabled") {
                putBoolean(prefKey, value == "enabled")
            } else {
                putString(prefKey, value)
            }
            apply()
        }
        // PS2/Play! exposes no menu options; never push variables into
        // it from the menu even if a stale option list somehow exists.
        // Other cores apply off the main thread: updateVariables can
        // sync with a busy emulation thread.
        if (system.id != SystemID.PS2 &&
            (option == null || !ApexMenuCoreOptions.isRestartRequired(option))
        ) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    // Use the same raw Flycast values on live updates and launch.
                    val pushed =
                        if (system.id == SystemID.DREAMCAST) {
                            FlycastOptions.normalizeForCore(key, value)
                        } else {
                            value
                        }
                    retroGameView.retroGameView?.updateVariables(Variable(key, pushed))
                }
            }
        }
    }

    fun changeRailDisk(index: Int) {
        if (!system.hasMultiDiskSupport) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { retroGameView.retroGameView?.changeDisk(index) }
            railDiskState.value = index to railDiskState.value.second
        }
    }

    fun setFastForwardSpeed(speed: Int) {
        val clamped = speed.coerceIn(2, 8)
        fastForwardSpeed.value = clamped
        sharedPreferences.edit().putInt(PREF_FF_SPEED, clamped).apply()
        applyFrameSpeed()
    }

    fun setFrameLimit(enabled: Boolean) {
        frameLimit.value = enabled
        sharedPreferences.edit().putBoolean(PREF_FRAME_LIMIT, enabled).apply()
        applyFrameSpeed()
    }

    private fun applyFrameSpeed() {
        if (!supportsFastForward) return
        val view = retroGameView.retroGameView ?: return
        val target =
            if (fastForward.value || !frameLimit.value) fastForwardSpeed.value else 1
        if (view.frameSpeed != target) view.frameSpeed = target
        val audioTarget = playback.outputEnabled && frameLimit.value
        if (view.audioEnabled != audioTarget) view.audioEnabled = audioTarget
    }

    /** Capture the current frame into Pictures/ApexRGS. */
    fun saveScreenshotToGallery() {
        viewModelScope.launch {
            val bitmap = saves.captureScreenshot()
            val saved =
                bitmap != null &&
                    withContext(Dispatchers.IO) { writeScreenshot(bitmap) }
            sideEffects.showToast(
                appContext.getString(
                    if (saved) {
                        R.string.apex_menu_screenshot_saved
                    } else {
                        R.string.apex_menu_screenshot_failed
                    },
                ),
            )
        }
    }

    private fun writeScreenshot(bitmap: Bitmap): Boolean =
        runCatching {
            val name = "apex_${System.currentTimeMillis()}.png"
            val values =
                ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_PICTURES + "/ApexRGS",
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
            val resolver = appContext.contentResolver
            val uri =
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return false
            val wrote =
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            wrote
        }.getOrDefault(false)

    suspend fun diagnosticsText(): String =
        withContext(Dispatchers.IO) {
            buildString {
                append(GameExitDiagnostics.manualReport(appContext))
                append("\nGame: ${game.displayName()}\n")
                append("System: ${system.id.dbname} / ${systemCoreConfig.coreID.coreName}\n")
                append("Format: $menuFormat\n")
            }
        }

    private fun queryGpuRenderer(): String? =
        runCatching {
            val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return null
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return null
            try {
                val configAttribs =
                    intArrayOf(
                        EGL14.EGL_RENDERABLE_TYPE,
                        EGL14.EGL_OPENGL_ES2_BIT,
                        EGL14.EGL_SURFACE_TYPE,
                        EGL14.EGL_PBUFFER_BIT,
                        EGL14.EGL_NONE,
                    )
                val configs = arrayOfNulls<EGLConfig>(1)
                val numConfigs = IntArray(1)
                if (!EGL14.eglChooseConfig(
                        display,
                        configAttribs,
                        0,
                        configs,
                        0,
                        1,
                        numConfigs,
                        0,
                    ) ||
                    numConfigs[0] == 0
                ) {
                    return null
                }
                val contextAttribs =
                    intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
                val context: EGLContext =
                    EGL14.eglCreateContext(
                        display,
                        configs[0],
                        EGL14.EGL_NO_CONTEXT,
                        contextAttribs,
                        0,
                    )
                if (context == EGL14.EGL_NO_CONTEXT) return null
                try {
                    val surfaceAttribs =
                        intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
                    val surface: EGLSurface =
                        EGL14.eglCreatePbufferSurface(display, configs[0], surfaceAttribs, 0)
                    if (surface == EGL14.EGL_NO_SURFACE) return null
                    try {
                        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                            return null
                        }
                        GLES20.glGetString(GLES20.GL_RENDERER)
                    } finally {
                        EGL14.eglMakeCurrent(
                            display,
                            EGL14.EGL_NO_SURFACE,
                            EGL14.EGL_NO_SURFACE,
                            EGL14.EGL_NO_CONTEXT,
                        )
                        EGL14.eglDestroySurface(display, surface)
                    }
                } finally {
                    EGL14.eglDestroyContext(display, context)
                }
            } finally {
                EGL14.eglTerminate(display)
            }
        }.getOrNull()

    /**
     * Old game-menu dialog, demoted to core-options surface only
     * (upscale/texture/filter, core options, swap disc from rail rows)
     * plus the physical-gamepad/TV menu shortcut. Touch ≡ and quick
     * actions open the rail menu instead.
     */
    fun openCoreOptionsMenu() = sideEffects.showMenu(tilt, inputs)

    fun toggleFastForward() = setFastForward(!fastForward.value)

    fun setFastForward(enabled: Boolean) {
        if (!supportsFastForward) return
        val view = retroGameView.retroGameView ?: return
        if (enabled == fastForward.value) return
        fastForward.value = enabled
        // Mute before speeding up and restore sound only after returning to normal speed.
        if (enabled && !playback.outputEnabled && view.audioEnabled) view.audioEnabled = false
        applyFrameSpeed()
    }

    fun setGameAudio(enabled: Boolean) {
        playback.soundEnabled = enabled
        retroGameView.retroGameView?.let { view ->
            if (view.audioEnabled != playback.outputEnabled) view.audioEnabled = playback.outputEnabled
        }
    }

    suspend fun reset() =
        withLoading {
            try {
                delay(appContext.longAnimationDuration().toLong())
                // Native reset can wait on the emulation thread; a busy
                // Play! core must not block input dispatch on main, and
                // reset must serialize with surface/viewport transitions.
                // Live pad variables/device are already applied;
                // the reboot polls the selected pad from boot,
                // which is the recovery path for games that
                // reject a live switch. Boot pad updates only
                // after the restart actually ran.
                retroGameView.resetCore()
                inputs.markPadActiveAfterRestart()
            } catch (e: Throwable) {
                Timber.e(e, "Error in reset")
            }
        }

    fun requestFinish() {
        if (loadingState.value) return
        viewModelScope.launch {
            withLoading {
                try {
                    saves.saveProgress(useEmulationThread = true)
                    sideEffects.requestSuccessfulFinish()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Saving on exit failed")
                    sideEffects.requestSaveFailureOnExit()
                }
            }
        }
    }

    fun requestBackgroundSave() {
        if (loadingState.value) return
        GameService.schedule {
            try {
                saves.saveProgress(useEmulationThread = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Background save failed")
                sideEffects.showToast(appContext.getString(R.string.game_toast_save_failed))
            }
        }
    }

    fun setTouchCombo(
        keys: Set<Int>,
        pressed: Boolean,
    ) {
        touchControls.setTouchCombo(keys, pressed)
    }

    fun handleVirtualInputEvent(events: List<ApexEvent>) {
        touchControls.handleVirtualInputEvent(events)
    }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)

        owner.lifecycle.addObserver(tilt)
        owner.lifecycle.addObserver(inputs)
        owner.lifecycle.addObserver(retroGameView)
        owner.lifecycle.addObserver(touchControls)
    }

    fun sendKeyEvent(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean = inputs.sendKeyEvent(keyCode, event)

    fun sendMotionEvent(event: MotionEvent): Boolean = inputs.sendMotionEvent(event)

    companion object {
        private const val PREF_FF_SPEED = "apex_ff_speed"
        private const val PREF_FRAME_LIMIT = "apex_frame_limit"
        private const val PREF_AUTOSAVE = "autosave"
    }
}
