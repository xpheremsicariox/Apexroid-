package com.pheremsicario.apexrgs.app.mobile.feature.game

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pheremsicario.apexrgs.R
import com.pheremsicario.apexrgs.app.shared.game.ApexControllerSection
import com.pheremsicario.apexrgs.app.shared.game.ApexFixGroup
import com.pheremsicario.apexrgs.app.shared.game.ApexMenuCoreOption
import com.pheremsicario.apexrgs.app.shared.game.ApexMenuCoreOptions
import com.pheremsicario.apexrgs.app.shared.game.BaseGameScreenViewModel
import com.pheremsicario.apexrgs.app.shared.game.viewmodel.ApexRailTab
import com.pheremsicario.apexrgs.app.utils.android.settings.booleanPreferenceState
import com.pheremsicario.apexrgs.app.utils.android.settings.indexPreferenceState
import com.pheremsicario.apexrgs.app.utils.android.settings.intPreferenceState
import com.pheremsicario.apexrgs.lib.controller.ControllerConfig
import com.pheremsicario.apexrgs.lib.core.PcsxRearmedOptions
import com.pheremsicario.apexrgs.lib.preferences.SharedPreferencesHelper
import com.pheremsicario.apexrgs.touchinput.apex.ApexControlKind
import com.pheremsicario.apexrgs.touchinput.apex.ApexLayoutMath
import com.pheremsicario.apexrgs.touchinput.apex.ApexMotionSource
import com.pheremsicario.apexrgs.touchinput.apex.ApexSpecs
import com.pheremsicario.apexrgs.touchinput.apex.apexHidden
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControlOffset
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerID
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerSettingsManager
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerSettingsManager.Pad
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerSettingsManager.Settings
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerSettingsManager.Side
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.pheremsicario.apexrgs.touchinput.controller.R as TouchR

// Menu color tokens: back to the blue/navy reference palette at
// Mike's call ("go back to that blue"). Deep navy panel, darker
// navy rail, lighter navy cards, blue accent for selected rail /
// chips / toggles / sliders / Done. Red survives only as the small
// changed-from-default dot and destructive actions. The controller
// skin stays Apex black/red; only the menu is blue.
private val ApexPanelColor = Color(0xFF0F2438)
private val ApexRailColor = Color(0xFF0B1C2E)
private val ApexCardColor = Color(0xFF1B3049)
private val ApexChipColor = Color(0xFF132A42)
private val ApexAccent = Color(0xFF64A8FF)
private val ApexDanger = Color(0xFFE5484D)
private val ApexBolt = Color(0xFFFFC94D)
private val ApexGreen = Color(0xFF69F0AE)
private val ApexSecondaryText = Color(0xFF9FB3C8)
private val ApexDivider = Color(0xFF2A4560)

private fun controllerDisplayName(id: TouchControllerID): String =
    when (id) {
        TouchControllerID.GB -> "Game Boy pad"
        TouchControllerID.NES -> "NES pad"
        TouchControllerID.GBA -> "Game Boy Advance pad"
        TouchControllerID.SNES -> "SNES pad"
        TouchControllerID.DESMUME, TouchControllerID.MELONDS -> "Nintendo DS pad"
        TouchControllerID.PSX -> "PlayStation pad"
        TouchControllerID.PSX_DUALSHOCK -> "DualShock pad"
        TouchControllerID.PS2_DUALSHOCK -> "DualShock 2 pad"
        TouchControllerID.PSP -> "PSP pad"
        TouchControllerID.N64 -> "Nintendo 64 pad"
        TouchControllerID.GAMECUBE -> "GameCube pad"
        TouchControllerID.DREAMCAST -> "Dreamcast pad"
        TouchControllerID.NINTENDO_3DS -> "Nintendo 3DS pad"
        TouchControllerID.GENESIS_3 -> "Genesis 3-button pad"
        TouchControllerID.GENESIS_6 -> "Genesis 6-button pad"
        TouchControllerID.SMS -> "Master System pad"
        TouchControllerID.GG -> "Game Gear pad"
        TouchControllerID.ATARI2600 -> "Atari 2600 joystick"
        TouchControllerID.ATARI7800 -> "Atari 7800 pad"
        TouchControllerID.ARCADE_4 -> "Arcade stick · 4 buttons"
        TouchControllerID.ARCADE_6 -> "Arcade stick · 6 buttons"
        TouchControllerID.LYNX -> "Atari Lynx pad"
        TouchControllerID.PCE -> "PC Engine pad"
        TouchControllerID.NGP -> "Neo Geo Pocket pad"
        TouchControllerID.DOS -> "DOS gamepad"
        TouchControllerID.WS_LANDSCAPE, TouchControllerID.WS_PORTRAIT -> "WonderSwan pad"
    }

/** True while any menu slider is pressed/dragging: panel scroll locks. */
private val LocalSliderDragActive =
    staticCompositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Primary in-game menu matching the reference setup Mike supplied:
 * navy right-side panel (~55% landscape) plus separate navy rail
 * strip, dense scrollable cards, chips/toggles/sliders, per-game
 * header, Fixes/Controller submenus. Every row is wired to a real
 * frontend or core setting; rows a core cannot honor are disabled
 * with the reason, never fake toggles. Core options render inline
 * grouped Display/Performance/Fixes. Tapping the active rail icon
 * collapses to rail only; collapsed from Controller edit, buttons
 * drag full-screen. While dragging the menu hides.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MenuEditTouchControls(
    viewModel: BaseGameScreenViewModel,
    controllerConfig: ControllerConfig,
    settings: Settings,
    selectedControlId: String?,
    dragging: Boolean,
    snap: Boolean,
    onSnapChange: (Boolean) -> Unit,
    onUpdate: (Settings) -> Unit,
    showFpsOsd: Boolean = true,
    onShowFpsOsdChange: (Boolean) -> Unit = {},
    osdColorIndex: Int = 0,
    onOsdColorChange: (Int) -> Unit = {},
    osdPositionIndex: Int = 0,
    onOsdPositionChange: (Int) -> Unit = {},
    touchModeIndex: Int = 0,
    onTouchModeChange: (Int) -> Unit = {},
    initialTab: ApexRailTab = ApexRailTab.PLAY,
    openCount: Int = 0,
    onTabChange: (ApexRailTab?) -> Unit = {},
    onEditModeChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var tab by remember(openCount, initialTab) {
        mutableStateOf<ApexRailTab?>(initialTab)
    }
    LaunchedEffect(openCount) { onTabChange(tab) }
    LaunchedEffect(openCount) { viewModel.refreshRailMenuData() }
    // Reset scroll per tab/subpage; LazyColumn only composes visible
    // rows, so a 76-option Fixes tab no longer composes every row on
    // switch (the old scrolling Column did, and tabs lagged seconds).
    var fixGroup by remember(openCount) { mutableStateOf<ApexFixGroup?>(null) }
    // One scroll state per tab, kept across tab switches and
    // rotation: the old single state was recreated on every tab/sub
    // change, so scroll position reset and reverse scrolling fought
    // a fresh list. Fixes group pages get their own state per group.
    val playListState = remember { LazyListState() }
    val displayListState = remember { LazyListState() }
    val fixesListState = remember { LazyListState() }
    val performanceListState = remember { LazyListState() }
    val controllerListState = remember { LazyListState() }
    val fixGroupListState = remember(fixGroup) { LazyListState() }
    // Count of sliders currently pressed/dragging; scroll locks only
    // while at least one is active and always releases (SliderRow
    // reports inactive on dispose, so a removed slider cannot leave
    // the panel permanently unscrollable).
    var sliderActiveCount by remember { mutableIntStateOf(0) }
    // Collapsed edit mode: panel + rail hidden, slim toolbar only.
    var editing by remember(openCount) { mutableStateOf(false) }
    // Debug-only tab timing (logcat, nothing on screen): rail tap to
    // first composed frame of the new tab, so a phone test can prove
    // or disprove tab delay with numbers.
    var tabTapAtMs by remember { mutableStateOf(0L) }
    LaunchedEffect(tab) {
        val tappedAt = tabTapAtMs
        if (tappedAt > 0L && tab != null) {
            androidx.compose.runtime.withFrameNanos { }
            android.util.Log.d(
                "ApexMenu",
                "tab $tab first frame " +
                    (android.os.SystemClock.elapsedRealtime() - tappedAt) + "ms after tap",
            )
        }
    }
    var toolbarMinimized by remember { mutableStateOf(false) }
    LaunchedEffect(editing) { onEditModeChange(editing) }
    var side by remember { mutableStateOf(Side.BOTH) }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    var selectedSlot by remember { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(!viewModel.soundEnabled) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs = remember(context) { SharedPreferencesHelper.getSharedPreferences(context) }
    var menuOnRight by remember(openCount) {
        mutableStateOf(prefs.getString("apex_quick_menu_side", "right") != "left")
    }

    val layoutModeState =
        indexPreferenceState(
            R.string.pref_key_game_layout_mode,
            "full",
            listOf("full", "compact", "mini"),
        )
    val rumbleState = booleanPreferenceState(R.string.pref_key_enable_rumble, false)
    val deviceRumbleState =
        booleanPreferenceState(R.string.pref_key_enable_device_rumble, false)
    val vibrationStrength = intPreferenceState("apex_vibration_strength", 100)
    val performanceModeState =
        booleanPreferenceState(R.string.pref_key_performance_mode, false)
    val profileState =
        indexPreferenceState(
            viewModel.menuPerformanceProfileKey,
            "inherit",
            listOf("inherit", "speed", "balanced", "quality"),
        )
    val hdModeState = booleanPreferenceState(R.string.pref_key_hd_mode, false)
    val hdQualityState =
        intPreferenceState(stringResource(R.string.pref_key_hd_mode_quality), 1)
    val immersiveState =
        booleanPreferenceState(R.string.pref_key_enable_immersive_mode, false)
    val shaderValues = stringArrayResource(R.array.pref_key_shader_filter_values).toList()
    val shaderLabels = stringArrayResource(R.array.pref_key_shader_filter_display_names).toList()
    val shaderState =
        indexPreferenceState(R.string.pref_key_shader_filter, "auto", shaderValues)
    val gameSizeValues = stringArrayResource(R.array.game_size_values).toList()
    val gameSizeState =
        indexPreferenceState(R.string.pref_key_game_size, "100", gameSizeValues)
    val alignmentState =
        indexPreferenceState(
            R.string.pref_key_viewport_alignment,
            "center",
            listOf("top", "center", "bottom"),
        )

    val coreOptions by viewModel.railCoreOptions.collectAsState()
    val coreOptionsLoading by viewModel.railCoreOptionsLoading.collectAsState()
    val diskState by viewModel.railDiskState.collectAsState()
    val slotDates by viewModel.railSlotDates.collectAsState()
    val physicalPads by viewModel.railPhysicalPads.collectAsState()
    val gpuRenderer by viewModel.railGpuRenderer.collectAsState()
    val fastForward by viewModel.fastForward.collectAsState()
    val ffSpeed by viewModel.fastForwardSpeed.collectAsState()
    val frameLimit by viewModel.frameLimit.collectAsState()
    val autoSaveEnabled by viewModel.railAutoSaveEnabled.collectAsState()
    val autoSaveDate by viewModel.railAutoSaveDate.collectAsState()
    val isPs2 = controllerConfig.touchControllerID == TouchControllerID.PS2_DUALSHOCK
    val isPsx = viewModel.menuSystemId == "psx"
    val psxBiosStatus by viewModel.railPsxBiosStatus.collectAsState()
    val selectedPad by viewModel.railSelectedPad.collectAsState()
    val activePad by viewModel.railActivePad.collectAsState()
    val acceptedControllerId by viewModel.railAcceptedControllerId.collectAsState()
    val controllerMatchNote by viewModel.railControllerMatchNote.collectAsState()
    val physicalAnalogEvents by viewModel.railPhysicalAnalogEvents.collectAsState()
    val touchAnalogEvents by viewModel.railTouchAnalogEvents.collectAsState()
    val lastTouchAnalog by viewModel.railLastTouchAnalog.collectAsState()
    val touchButtonEvents by viewModel.railTouchButtonEvents.collectAsState()
    val lastTouchButton by viewModel.railLastTouchButton.collectAsState()
    val headerCover = remember(openCount) { viewModel.menuCoverUrl }
    val headerTitle = remember(openCount) { viewModel.touchControlsGameTitle() }
    val headerFormat = remember(openCount) { viewModel.menuFormat }
    val headerSystem = remember(openCount) { viewModel.menuSystemLabel }
    val headerCore = remember(openCount) { viewModel.menuCoreName }
    val headerChanged = remember(coreOptions) { viewModel.menuChangedCoreOptions }

    if (dragging) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Surface(
                modifier = Modifier.padding(top = 7.dp, bottom = 2.dp),
                shape = RoundedCornerShape(16.dp),
                color = ApexPanelColor.copy(alpha = 0.9f),
                contentColor = Color.White,
            ) {
                Text(
                    stringResource(R.string.touch_release_to_finish),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
        return
    }

    val pad = settings.pad(side)
    val allControls =
        remember(controllerConfig.touchControllerID) {
            ApexSpecs.controls(controllerConfig.touchControllerID)
        }
    val hideable =
        remember(controllerConfig.touchControllerID) {
            hideableControls(controllerConfig.touchControllerID)
        }
    val selectedControl = allControls.firstOrNull { it.id == selectedControlId }
    val selectedLabel =
        selectedControl?.let {
            if (it.isMenu) {
                stringResource(R.string.touch_menu_button)
            } else {
                hideable.firstOrNull { pair -> pair.first == it.id }?.second
                    ?: stringResource(R.string.touch_button)
            }
        }
    val selectedHidden = selectedControl?.let { settings.apexHidden(it) } ?: false
    val selectedIsMenu = selectedControl?.isMenu == true

    fun edit(change: Pad.() -> Pad) = onUpdate(settings.edit(side, change))

    fun toggleSelectedHidden() {
        val control = selectedControl ?: return
        if (selectedIsMenu) return
        val withoutLegacy =
            control.legacyId?.let {
                settings.copy(hiddenControls = settings.hiddenControls - it)
            } ?: settings
        onUpdate(withoutLegacy.withControlHidden(control.id, !selectedHidden))
    }

    fun selectTab(next: ApexRailTab) {
        // State first, synchronously in the tap: selected rail paint
        // and content swap land in the same frame, and the parent is
        // told in the same batch (no LaunchedEffect frame later).
        if (tab == next) {
            tab = null
            onTabChange(null)
        } else {
            tab = next
            fixGroup = null
            editing = false
            onTabChange(next)
        }
        tabTapAtMs = android.os.SystemClock.elapsedRealtime()
    }

    @Composable
    fun Header(layout: ApexMenuLayout) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val cover = headerCover
            if (cover != null) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(layout.headerCoverDp.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ApexCardColor),
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .size(layout.headerCoverDp.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ApexCardColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.SportsEsports,
                        contentDescription = null,
                        tint = ApexAccent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                // Title gets the full column width and wraps to two
                // lines; format chip + changed marker moved to the
                // subtitle row so they no longer squeeze the title
                // into "Luigi's Ma…" in portrait.
                Text(
                    headerTitle.ifBlank { stringResource(R.string.touch_edit_title) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        headerFormat,
                        color = ApexSecondaryText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier =
                            Modifier
                                .border(1.dp, ApexDivider, RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                    Text(
                        "$headerSystem · $headerCore · " +
                            controllerDisplayName(controllerConfig.touchControllerID),
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexSecondaryText,
                        // Landscape: one line, pad name ellipsizes
                        // first. Portrait: wrap instead of clipping.
                        maxLines = if (layout.landscape) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val changed = headerChanged
                    if (changed > 0) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .background(ApexDanger, CircleShape),
                        )
                        Text(
                            "\u25c6$changed",
                            color = Color(0xFFB388FF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
            Button(
                onClick = { viewModel.showEditControls(false) },
                contentPadding =
                    androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 0.dp,
                    ),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = ApexAccent,
                        contentColor = Color.White,
                    ),
                modifier = Modifier.height(40.dp),
            ) {
                Text(
                    stringResource(TouchR.string.touch_customize_button_done),
                    maxLines = 1,
                )
            }
        }
    }

    @Composable
    fun OsdRows() {
        SwitchRow(
            stringResource(R.string.apex_menu_fps_osd),
            checked = showFpsOsd,
        ) { onShowFpsOsdChange(it) }
        ChipRow(
            stringResource(R.string.apex_menu_osd_color),
            listOf(
                stringResource(R.string.apex_menu_osd_green),
                stringResource(R.string.apex_menu_osd_white),
                stringResource(R.string.apex_menu_osd_blue),
                stringResource(R.string.apex_menu_osd_yellow),
            ),
            osdColorIndex,
            onOsdColorChange,
        )
        ChipRow(
            stringResource(R.string.apex_menu_stats_position),
            listOf(
                stringResource(R.string.apex_menu_pos_top_left),
                stringResource(R.string.apex_menu_pos_top_right),
                stringResource(R.string.apex_menu_pos_top_center),
                stringResource(R.string.apex_menu_pos_bottom_left),
            ),
            osdPositionIndex,
            onOsdPositionChange,
        )
    }

    @Composable
    fun SpeedRows() {
        if (viewModel.supportsFastForward) {
            SwitchRow(
                stringResource(R.string.apex_menu_frame_limit),
                stringResource(R.string.apex_menu_frame_limit_hint),
                frameLimit,
            ) { viewModel.setFrameLimit(it) }
            SwitchRow(
                stringResource(R.string.game_menu_fast_forward),
                checked = fastForward,
            ) { viewModel.setFastForward(it) }
            ChipRow(
                stringResource(R.string.apex_menu_ff_speed),
                listOf("2x", "3x", "4x", "8x"),
                listOf(2, 3, 4, 8).indexOf(ffSpeed).coerceAtLeast(0),
            ) { viewModel.setFastForwardSpeed(listOf(2, 3, 4, 8)[it]) }
        } else {
            DisabledRow(
                stringResource(R.string.game_menu_fast_forward),
                stringResource(R.string.apex_menu_ff_unsupported),
            )
        }
    }

    /**
     * One core option as its own lazy item card. Restart-required
     * options (resolution class) are labeled before the tap and only
     * persist; the ViewModel never pushes them into the running core.
     * Options with many values render as a compact select row instead
     * of a chip wall (Resolution had 10 chips, Locked CPU Speed 13).
     */
    @Composable
    fun CoreOptionCard(option: ApexMenuCoreOption) {
        MenuCard {
            val markedTitle =
                if (option.defaultValue != null && option.defaultValue != option.current) {
                    option.title + "  \u25cf"
                } else {
                    option.title
                }
            val subtitle =
                listOfNotNull(
                    if (ApexMenuCoreOptions.isRestartRequired(option)) {
                        stringResource(R.string.apex_menu_applies_next_start)
                    } else {
                        null
                    },
                    option.helpText,
                ).joinToString(" ").ifBlank { null }
            if (option.disabledReason != null) {
                DisabledRow(markedTitle, option.disabledReason)
            } else if (option.isBoolean) {
                SwitchRow(
                    markedTitle,
                    subtitle,
                    checked = option.current == "enabled",
                ) { enabled ->
                    viewModel.setRailCoreOption(
                        option.key,
                        if (enabled) "enabled" else "disabled",
                    )
                }
            } else {
                ChipRow(
                    markedTitle,
                    subtitle,
                    option.values.map { it.second },
                    option.values
                        .indexOfFirst { it.first == option.current }
                        .coerceAtLeast(0),
                ) { index ->
                    viewModel.setRailCoreOption(option.key, option.values[index].first)
                }
            }
        }
    }

    @Composable
    fun CoreOptionsEmptyOrLoading(empty: Boolean) {
        if (coreOptionsLoading) {
            Text(
                stringResource(R.string.apex_menu_loading_options),
                style = MaterialTheme.typography.bodySmall,
                color = ApexSecondaryText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else if (empty) {
            Text(
                stringResource(R.string.apex_menu_no_core_options),
                style = MaterialTheme.typography.bodySmall,
                color = ApexSecondaryText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    @Composable
    fun PlayMainCard() {
        MenuCard {
            ActionRow(
                stringResource(R.string.apex_menu_resume),
                stringResource(R.string.apex_menu_resume_hint),
            ) { viewModel.showEditControls(false) }
            if (viewModel.supportsQuickSave) {
                SwitchRow(
                    stringResource(R.string.apex_menu_autosave_progress),
                    stringResource(R.string.apex_menu_autosave_hint),
                    autoSaveEnabled,
                ) { viewModel.setRailAutoSaveEnabled(it) }
                ActionRow(
                    stringResource(R.string.apex_menu_delete_progress),
                    if (autoSaveDate != null) {
                        stringResource(R.string.apex_menu_delete_progress_hint)
                    } else {
                        stringResource(R.string.apex_menu_delete_progress_none)
                    },
                    enabled = autoSaveDate != null,
                ) { confirmAction = "deleteprogress" }
            } else {
                DisabledRow(
                    stringResource(R.string.apex_menu_autosave_progress),
                    stringResource(R.string.apex_menu_autosave_unsupported),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_delete_progress),
                    stringResource(R.string.apex_menu_autosave_unsupported),
                )
            }
            if (!viewModel.supportsFastForward) {
                DisabledRow(
                    stringResource(R.string.apex_menu_ff_resume),
                    stringResource(R.string.apex_menu_ff_unsupported),
                )
            }
            if (viewModel.supportsFastForward) {
                ActionRow(
                    stringResource(R.string.apex_menu_ff_resume),
                    stringResource(R.string.apex_menu_ff_resume_hint),
                ) {
                    viewModel.setFastForwardSpeed(8)
                    viewModel.setFastForward(true)
                    viewModel.showEditControls(false)
                }
            }
            ActionRow(
                stringResource(R.string.game_menu_restart),
                stringResource(R.string.apex_menu_restart_hint),
            ) { confirmAction = "restart" }
            if (viewModel.hasMultiDisk && diskState.second > 1) {
                Text(
                    stringResource(R.string.apex_menu_swap_disc),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                Text(
                    stringResource(R.string.apex_menu_swap_disc_hint),
                    color = ApexSecondaryText,
                    fontSize = 12.sp,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0 until diskState.second).forEach { disc ->
                        ApexChip(
                            selected = disc == diskState.first,
                            onClick = { viewModel.changeRailDisk(disc) },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.apex_menu_disc_number,
                                        disc + 1,
                                    ),
                                )
                            },
                        )
                    }
                }
            } else {
                DisabledRow(
                    stringResource(R.string.apex_menu_swap_disc),
                    stringResource(R.string.apex_menu_single_disc),
                )
            }
            ActionRow(
                stringResource(R.string.apex_menu_capture),
                stringResource(R.string.apex_menu_capture_hint),
            ) { viewModel.saveScreenshotToGallery() }
            ActionRow(
                stringResource(R.string.apex_menu_report),
                stringResource(R.string.apex_menu_report_hint),
            ) {
                scope.launch {
                    val report = viewModel.diagnosticsText()
                    val intent =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "ApexRGS problem report")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                    context.startActivity(Intent.createChooser(intent, null))
                }
            }
            ActionRow(
                stringResource(R.string.apex_menu_close_game),
                stringResource(R.string.apex_menu_close_hint),
            ) { confirmAction = "quit" }
        }
    }

    @Composable
    fun PlayOnScreenCard() {
        MenuCard(stringResource(R.string.apex_menu_on_screen)) {
            DisabledRow(
                stringResource(R.string.apex_menu_tap_pause),
                stringResource(R.string.apex_menu_tap_pause_hint),
            )
            DisabledRow(
                stringResource(R.string.apex_menu_second_screen),
                stringResource(R.string.apex_menu_second_screen_hint),
            )
            SpeedRows()
            OsdRows()
            ChipRow(
                stringResource(R.string.apex_menu_quick_side),
                listOf(
                    stringResource(R.string.apex_menu_left),
                    stringResource(R.string.apex_menu_right),
                ),
                if (menuOnRight) 1 else 0,
            ) { index ->
                menuOnRight = index == 1
                prefs
                    .edit()
                    .putString("apex_quick_menu_side", if (menuOnRight) "right" else "left")
                    .apply()
            }
        }
    }

    @Composable
    fun PlaySavesCard() {
        MenuCard(stringResource(R.string.apex_menu_load_manage_saves)) {
            if (viewModel.supportsQuickSave) {
                val slotDate = slotDates.getOrNull(selectedSlot)
                Text(
                    stringResource(R.string.apex_menu_slot, selectedSlot + 1),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                Text(
                    if (slotDate == null) {
                        stringResource(R.string.apex_menu_slot_empty)
                    } else {
                        SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault())
                            .format(Date(slotDate))
                    },
                    color = ApexSecondaryText,
                    fontSize = 12.sp,
                )
                BoxWithConstraints {
                    val slotWidth =
                        minOf(40.dp, (maxWidth - 24.dp) / 7).coerceAtLeast(22.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (0 until 7).forEach { slot ->
                            ApexChip(
                                selected = slot == selectedSlot,
                                onClick = { selectedSlot = slot },
                                fixedWidth = slotWidth,
                                label = {
                                    Text(
                                        (slot + 1).toString(),
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                viewModel.saveSlot(selectedSlot)
                                viewModel.refreshRailMenuData()
                            }
                        },
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = ApexCardColor,
                                contentColor = Color.White,
                            ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            stringResource(R.string.apex_menu_save_state),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                viewModel.loadSlot(selectedSlot)
                                viewModel.showEditControls(false)
                            }
                        },
                        enabled = slotDate != null,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = ApexCardColor,
                                contentColor = ApexAccent,
                                disabledContainerColor = ApexChipColor,
                                disabledContentColor = ApexSecondaryText,
                            ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            stringResource(R.string.apex_menu_load_state),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ActionRow(stringResource(R.string.quick_save)) {
                    viewModel.saveQuickSave()
                }
                ActionRow(
                    stringResource(R.string.quick_load),
                    enabled = viewModel.hasQuickSave.collectAsState().value,
                ) { confirmAction = "quickload" }
            } else {
                Text(
                    stringResource(R.string.apex_menu_no_states),
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexSecondaryText,
                )
            }
        }
    }

    @Composable
    fun DisplayRendererCard() {
        if (isPsx) {
            // PCSX ReARMed renders with its NEON/software GPU inside
            // the core; there is no frontend renderer switch. The old
            // Auto/OpenGL chips were no-ops, so show the truth.
            MenuCard(stringResource(R.string.apex_menu_renderer)) {
                DisabledRow(
                    stringResource(R.string.apex_menu_psx_renderer),
                    stringResource(R.string.apex_menu_psx_renderer_hint),
                )
            }
            return
        }
        MenuCard(stringResource(R.string.apex_menu_renderer)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ApexChip(
                    selected = true,
                    onClick = {},
                    label = { Text(stringResource(R.string.apex_menu_renderer_auto)) },
                )
                ApexChip(
                    selected = false,
                    onClick = {},
                    label = { Text(stringResource(R.string.apex_menu_renderer_opengl)) },
                )
                ApexChip(
                    selected = false,
                    onClick = {},
                    enabled = false,
                    label = { Text(stringResource(R.string.apex_menu_renderer_vulkan)) },
                )
                ApexChip(
                    selected = false,
                    onClick = {},
                    enabled = false,
                    label = { Text(stringResource(R.string.apex_menu_renderer_software)) },
                )
            }
            Text(
                stringResource(R.string.apex_menu_not_in_core),
                style = MaterialTheme.typography.bodySmall,
                color = ApexSecondaryText,
            )
        }
    }

    @Composable
    fun DisplayGpuCard() {
        MenuCard(
            if (isPsx) {
                stringResource(R.string.apex_menu_gpu_frontend)
            } else {
                stringResource(R.string.apex_menu_gpu_driver)
            },
        ) {
            Text(
                gpuRenderer ?: Build.MODEL,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.apex_menu_gpu_hint),
                    color = ApexSecondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.apex_menu_gpu_active),
                    color = ApexGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier =
                        Modifier
                            .border(1.dp, ApexGreen, RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
    }

    @Composable
    fun DisplayFilterCard() {
        MenuCard {
            ChipRow(
                stringResource(R.string.apex_menu_screen_filter),
                stringResource(R.string.apex_menu_screen_filter_hint),
                shaderLabels,
                shaderState.value.coerceAtLeast(0),
                enabled = !performanceModeState.value && !hdModeState.value,
            ) { shaderState.value = it }
            SwitchRow(
                stringResource(R.string.apex_menu_hd_mode),
                stringResource(R.string.apex_menu_screen_filter_hint),
                hdModeState.value,
                enabled = !performanceModeState.value,
            ) { hdModeState.value = it }
            if (hdModeState.value) {
                ChipRow(
                    stringResource(R.string.apex_menu_hd_quality),
                    listOf(
                        stringResource(R.string.apex_menu_low),
                        stringResource(R.string.apex_menu_medium),
                        stringResource(R.string.apex_menu_high),
                    ),
                    hdQualityState.value.coerceIn(0, 2),
                ) { hdQualityState.value = it }
            }
            SwitchRow(
                stringResource(R.string.apex_menu_immersive),
                stringResource(R.string.apex_menu_screen_filter_hint),
                immersiveState.value,
                enabled = !performanceModeState.value,
            ) { immersiveState.value = it }
        }
    }

    @Composable
    fun DisplayLayoutCard() {
        MenuCard {
            ChipRow(
                stringResource(R.string.apex_menu_display_mode),
                stringResource(R.string.apex_menu_display_mode_hint),
                listOf(
                    stringResource(R.string.apex_menu_layout_full),
                    stringResource(R.string.apex_menu_layout_compact),
                    stringResource(R.string.apex_menu_layout_mini),
                ),
                layoutModeState.value.coerceAtLeast(0),
            ) { layoutModeState.value = it }
            ChipRow(
                stringResource(R.string.apex_menu_game_size),
                stringResource(R.string.apex_menu_display_mode_hint),
                gameSizeValues.map { "$it%" },
                gameSizeState.value.coerceAtLeast(0),
            ) { gameSizeState.value = it }
            ChipRow(
                stringResource(R.string.apex_menu_alignment),
                stringResource(R.string.apex_menu_display_mode_hint),
                listOf(
                    stringResource(R.string.apex_menu_align_top),
                    stringResource(R.string.apex_menu_align_center),
                    stringResource(R.string.apex_menu_align_bottom),
                ),
                alignmentState.value.coerceAtLeast(0),
            ) { alignmentState.value = it }
        }
    }

    @Composable
    fun DisplayDisabledCard() {
        MenuCard {
            DisabledRow(
                stringResource(R.string.apex_menu_overlay_artwork),
                stringResource(R.string.apex_menu_overlay_artwork_hint),
            )
            DisabledRow(
                stringResource(R.string.apex_menu_texture_packs),
                stringResource(R.string.apex_menu_texture_packs_hint),
            )
            DisabledRow(
                stringResource(R.string.apex_menu_shader_packs),
                stringResource(R.string.apex_menu_shader_packs_hint),
            )
        }
    }

    @Composable
    fun FixesListCards(
        fixCounts: Map<ApexFixGroup, Int>,
        totalCount: Int,
    ) {
        if (isPsx) {
            MenuCard(stringResource(R.string.apex_menu_psx_bios_card)) {
                Text(
                    psxBiosStatus ?: stringResource(R.string.apex_menu_psx_bios_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexSecondaryText,
                )
                HorizontalDivider(color = ApexDivider)
                Text(
                    stringResource(
                        R.string.apex_menu_psx_memory_card,
                        viewModel.menuMemoryCardName,
                    ) +
                        if (viewModel.menuIsMultiDiscFile) {
                            " " + stringResource(R.string.apex_menu_psx_memory_card_multidisc)
                        } else {
                            " " + stringResource(R.string.apex_menu_psx_memory_card_note)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexSecondaryText,
                )
            }
        }
        MenuCard(
            stringResource(R.string.apex_menu_fixes_for_game, totalCount),
        ) {
            ApexFixGroup.entries.forEach { entry ->
                ActionRow(
                    fixGroupTitle(entry),
                    trailing = "${fixCounts[entry] ?: 0}",
                    chevron = true,
                ) { fixGroup = entry }
            }
        }
        MenuCard {
            ActionRow(stringResource(R.string.touch_reset_game_layout)) {
                viewModel.resetTouchControls()
            }
            ActionRow(
                stringResource(R.string.game_menu_restart),
                stringResource(R.string.apex_menu_restart_hint),
            ) { confirmAction = "restart" }
        }
    }

    @Composable
    fun FixesGroupExtra(
        group: ApexFixGroup,
        optionsEmpty: Boolean,
    ) {
        if (group == ApexFixGroup.PINE) {
            Text(
                stringResource(R.string.apex_menu_pine_hint),
                style = MaterialTheme.typography.bodySmall,
                color = ApexSecondaryText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (isPs2 && group == ApexFixGroup.RECOMPILER) {
            Text(
                stringResource(R.string.apex_menu_ps2_core_note),
                style = MaterialTheme.typography.bodySmall,
                color = ApexSecondaryText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            MenuCard {
                DisabledRow(
                    stringResource(R.string.apex_menu_ee_cycle),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_mtvu),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_iop_thread),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_recompiler),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
            }
        } else if (group != ApexFixGroup.PINE && !coreOptionsLoading && optionsEmpty) {
            Text(
                stringResource(R.string.apex_menu_no_fixes_group),
                style = MaterialTheme.typography.bodySmall,
                color = ApexSecondaryText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    @Composable
    fun PerformanceTuningCard() {
        MenuCard {
            SwitchRow(
                stringResource(R.string.apex_menu_auto_tuning),
                stringResource(R.string.apex_menu_auto_tuning_hint),
                performanceModeState.value,
            ) { performanceModeState.value = it }
            ChipRow(
                stringResource(R.string.apex_menu_profile),
                stringResource(R.string.apex_menu_profile_hint),
                listOf(
                    stringResource(R.string.apex_menu_profile_inherit),
                    stringResource(R.string.apex_menu_profile_speed),
                    stringResource(R.string.apex_menu_profile_balanced),
                    stringResource(R.string.apex_menu_profile_quality),
                ),
                profileState.value.coerceAtLeast(0),
            ) { profileState.value = it }
        }
    }

    @Composable
    fun PerformanceSpeedCard() {
        MenuCard {
            SpeedRows()
            DisabledRow(
                stringResource(R.string.apex_menu_fps_cap),
                stringResource(R.string.apex_menu_fps_cap_hint),
            )
            if (!isPsx) {
                DisabledRow(
                    stringResource(R.string.apex_menu_frame_skip),
                    stringResource(R.string.apex_menu_frame_skip_hint),
                )
            }
            SwitchRow(
                stringResource(R.string.apex_menu_mute_audio),
                stringResource(R.string.apex_menu_mute_hint),
                muted,
            ) {
                muted = it
                viewModel.setGameAudio(!it)
            }
        }
    }

    @Composable
    fun PerformancePs2Card(coreOptionsEmpty: Boolean) {
        if (isPs2) {
            MenuCard {
                DisabledRow(
                    stringResource(R.string.apex_menu_ee_cycle),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_mtvu),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_iop_thread),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_recompiler),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_ee_clamping),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_vu_clamping),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_ee_round),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_fast_cdvd),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
                DisabledRow(
                    stringResource(R.string.apex_menu_vu1_aot),
                    stringResource(R.string.apex_menu_play_core_no_ee),
                )
            }
        } else if (!coreOptionsLoading && coreOptionsEmpty) {
            Text(
                stringResource(R.string.apex_menu_no_perf_options),
                style = MaterialTheme.typography.bodySmall,
                color = ApexSecondaryText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    @Composable
    fun PerformanceStatsCard() {
        MenuCard(stringResource(R.string.apex_menu_stats)) {
            OsdRows()
        }
    }

    @Composable
    fun SectionTitle(title: String) {
        Text(
            title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }

    /** Pad Size slider reading 50-150%, 100% = true default size. */
    @Composable
    fun PadSizeSliderRow(
        scale: Float,
        onScale: (Float) -> Unit,
    ) {
        SliderRow(
            stringResource(R.string.touch_size),
            ApexLayoutMath.padScalePercent(scale),
            50f..150f,
            valueLabel = "${ApexLayoutMath.padScalePercent(scale).toInt()}%",
            subtitle = stringResource(R.string.apex_menu_size_hint),
        ) { percent -> onScale(ApexLayoutMath.percentToPadScale(percent)) }
    }

    /**
     * Secondary edit options under the Edit layout entry: hide-button
     * chips (the way back for hidden controls), side size target,
     * rotation, hide side/all. Primary editing happens collapsed
     * with the floating toolbar so the pad is fully visible; size and
     * opacity live once, in Skins + Size + Opacity below.
     */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    fun EditExtrasCard() {
        MenuCard {
            Text(
                stringResource(R.string.touch_hide_buttons),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            Text(
                stringResource(R.string.touch_hide_hint),
                style = MaterialTheme.typography.bodySmall,
                color = ApexSecondaryText,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                hideable.forEach { (controlId, label) ->
                    val control = allControls.firstOrNull { it.id == controlId }
                    val hidden =
                        control?.let { settings.apexHidden(it) } ?: false
                    ApexChip(
                        selected = hidden,
                        onClick = {
                            val withoutLegacy =
                                control?.legacyId?.let {
                                    settings.copy(
                                        hiddenControls =
                                            settings.hiddenControls - it,
                                    )
                                } ?: settings
                            onUpdate(
                                withoutLegacy.withControlHidden(controlId, !hidden),
                            )
                        },
                        label = { Text(label) },
                    )
                }
            }
            ChipRow(
                stringResource(R.string.touch_size),
                listOf(
                    stringResource(R.string.touch_both),
                    stringResource(R.string.touch_left),
                    stringResource(R.string.touch_right),
                ),
                Side.entries.indexOf(side),
            ) { side = Side.entries[it] }
            PadSizeSliderRow(pad.scale) { value -> edit { copy(scale = value) } }
            if (controllerConfig.allowTouchRotation) {
                SliderRow(
                    stringResource(R.string.touch_rotation),
                    pad.rotation,
                    0f..1f,
                    formatPercent = true,
                ) { value -> edit { copy(rotation = value) } }
            }
            SwitchRow(
                stringResource(R.string.touch_hide_side),
                checked = pad.hidden,
            ) { hidden -> edit { copy(hidden = hidden) } }
            SwitchRow(
                stringResource(R.string.touch_hide_all),
                checked = settings.hideAll,
            ) { onUpdate(settings.copy(hideAll = it)) }
        }
    }

    /**
     * Controller tab flattened into ONE scroll in logical order
     * (ApexControllerSection.entries): on-screen mode, edit layout,
     * button style, skin color + size + opacity, analog (+ core
     * options), hotkeys/macros, mapping, rumble, presets/reset.
     * Mike: "controller options in different places" — no more
     * hunting subpages. The Edit page remains only as the toolbar's
     * Panel return target.
     */
    fun LazyListScope.controllerItems(controllerCoreOptions: List<ApexMenuCoreOption>) {
        ApexControllerSection.entries.forEach { section ->
            when (section) {
                ApexControllerSection.ON_SCREEN ->
                    item(key = "controller-on-screen") {
                        MenuCard {
                            ChipRow(
                                stringResource(R.string.apex_menu_on_screen_controls),
                                stringResource(R.string.apex_menu_controls_hint),
                                listOf(
                                    stringResource(R.string.apex_menu_controls_auto),
                                    stringResource(R.string.apex_menu_controls_always),
                                    stringResource(R.string.apex_menu_controls_off),
                                    stringResource(R.string.apex_menu_controls_autohide),
                                ),
                                touchModeIndex,
                                onSelect = onTouchModeChange,
                            )
                        }
                    }
                ApexControllerSection.EDIT_LAYOUT ->
                    item(key = "controller-edit-layout") {
                        var extrasExpanded by remember { mutableStateOf(false) }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MenuCard {
                                // One entry, written once: the card
                                // title, description and row used to
                                // repeat "Edit on-screen touch layout"
                                // three times (Mike's video).
                                ActionRow(
                                    stringResource(R.string.apex_menu_edit_layout),
                                    stringResource(R.string.apex_menu_drag_controls_hint),
                                    chevron = true,
                                ) {
                                    // Straight to the pad: panel and
                                    // rail hide, slim toolbar floats,
                                    // every control visible + draggable
                                    // including the menu button.
                                    editing = true
                                    toolbarMinimized = false
                                    tab = null
                                    onTabChange(null)
                                }
                                ActionRow(
                                    stringResource(R.string.touch_show_all),
                                ) {
                                    onUpdate(
                                        settings
                                            .copy(hiddenControls = emptySet(), hideAll = false)
                                            .edit(Side.BOTH) { it.copy(hidden = false) },
                                    )
                                }
                                ActionRow(
                                    stringResource(R.string.touch_reset_game_layout),
                                ) { viewModel.resetTouchControls() }
                                ActionRow(
                                    stringResource(R.string.touch_hide_buttons),
                                    chevron = true,
                                ) { extrasExpanded = !extrasExpanded }
                            }
                            if (extrasExpanded) {
                                EditExtrasCard()
                            }
                        }
                    }
                ApexControllerSection.BUTTON_STYLE_SKIN ->
                    item(key = "controller-style-skin") {
                        // Button style (shape/spacing) and skin color
                        // are separate choices, labeled as such.
                        // Style applies live: overlay controls beside
                        // the panel redraw in the new style at once,
                        // and it saves per game with the skin.
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MenuCard(stringResource(R.string.apex_menu_button_style)) {
                                val styles =
                                    listOf(
                                        TouchControllerSettingsManager.STYLE_RETRO,
                                        TouchControllerSettingsManager.STYLE_ARCADE,
                                        TouchControllerSettingsManager.STYLE_CONSOLE,
                                        TouchControllerSettingsManager.STYLE_MOBILE,
                                    )
                                ChipRow(
                                    stringResource(R.string.apex_menu_button_style),
                                    stringResource(
                                        when (settings.buttonStyle) {
                                            TouchControllerSettingsManager.STYLE_RETRO ->
                                                R.string.apex_menu_style_retro_hint
                                            TouchControllerSettingsManager.STYLE_ARCADE ->
                                                R.string.apex_menu_style_arcade_hint
                                            TouchControllerSettingsManager.STYLE_MOBILE ->
                                                R.string.apex_menu_style_mobile_hint
                                            else -> R.string.apex_menu_style_console_hint
                                        },
                                    ),
                                    listOf(
                                        stringResource(R.string.apex_menu_style_retro),
                                        stringResource(R.string.apex_menu_style_arcade),
                                        stringResource(R.string.apex_menu_style_console),
                                        stringResource(R.string.apex_menu_style_mobile),
                                    ),
                                    styles.indexOf(settings.buttonStyle).coerceAtLeast(0),
                                ) { index ->
                                    onUpdate(settings.copy(buttonStyle = styles[index]))
                                }
                            }
                            MenuCard(stringResource(R.string.apex_menu_skin_color)) {
                                ChipRow(
                                    stringResource(R.string.apex_menu_skin_color),
                                    controllerDisplayName(controllerConfig.touchControllerID),
                                    listOf(
                                        stringResource(R.string.apex_menu_skin_apex),
                                        stringResource(R.string.apex_menu_skin_ghost),
                                        stringResource(R.string.apex_menu_skin_console),
                                    ),
                                    listOf(
                                        TouchControllerSettingsManager.SKIN_APEX,
                                        TouchControllerSettingsManager.SKIN_GHOST,
                                        TouchControllerSettingsManager.SKIN_CONSOLE,
                                    ).indexOf(settings.skin).coerceAtLeast(0),
                                ) { index ->
                                    onUpdate(
                                        settings.copy(
                                            skin =
                                                listOf(
                                                    TouchControllerSettingsManager.SKIN_APEX,
                                                    TouchControllerSettingsManager.SKIN_GHOST,
                                                    TouchControllerSettingsManager.SKIN_CONSOLE,
                                                )[index],
                                        ),
                                    )
                                }
                                PadSizeSliderRow(
                                    settings.pad(Side.BOTH).scale,
                                ) { value ->
                                    onUpdate(settings.edit(Side.BOTH) { it.copy(scale = value) })
                                }
                                SliderRow(
                                    stringResource(R.string.touch_opacity),
                                    settings.opacity,
                                    0.25f..1f,
                                    formatPercent = true,
                                ) { onUpdate(settings.copy(opacity = it.coerceAtLeast(0.25f))) }
                            }
                        }
                    }
                ApexControllerSection.ANALOG -> {
                    item(key = "controller-analog") {
                        MenuCard(stringResource(R.string.apex_menu_analog_sticks)) {
                            val padOptions = viewModel.railPadOptions
                            if (padOptions.size > 1) {
                                val padRecovery =
                                    isPsx &&
                                        PcsxRearmedOptions.liveSwitchRecoveryNeeded(
                                            activePad?.name,
                                            selectedPad?.name,
                                        )
                                // Recovery banner FIRST in the card,
                                // never below diagnostics/fold. Live
                                // switch is proven on supporting
                                // games (Parasite Eve II); a game
                                // that rejects it (MK4 insert-
                                // controller) gets Restart / Switch
                                // back visible immediately, not a
                                // dead pad with no way out.
                                if (padRecovery) {
                                    Text(
                                        stringResource(
                                            R.string.apex_menu_pad_recovery,
                                            selectedPad?.name ?: "?",
                                            activePad?.name ?: "?",
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ApexDanger,
                                    )
                                    ActionRow(
                                        stringResource(R.string.apex_menu_pad_restart_now),
                                        stringResource(
                                            R.string.apex_menu_pad_restart_now_hint,
                                        ),
                                    ) { confirmAction = "restart" }
                                    ActionRow(
                                        stringResource(
                                            R.string.apex_menu_pad_switch_back,
                                            activePad?.name ?: "?",
                                        ),
                                        stringResource(
                                            R.string.apex_menu_pad_switch_back_hint,
                                        ),
                                    ) {
                                        activePad?.name?.let { bootName ->
                                            viewModel.setRailPadType(bootName)
                                        }
                                    }
                                }
                                ChipRow(
                                    stringResource(R.string.apex_menu_pad_type),
                                    stringResource(R.string.apex_menu_pad_type_hint),
                                    padOptions.map { option ->
                                        val label = stringResource(option.displayName)
                                        if (padRecovery && option.name == activePad?.name) {
                                            stringResource(
                                                R.string.apex_menu_pad_boot_chip,
                                                label,
                                            )
                                        } else {
                                            label
                                        }
                                    },
                                    padOptions
                                        .indexOfFirst { it.name == selectedPad?.name }
                                        .coerceAtLeast(0),
                                ) { index ->
                                    // Live apply, no dialog friction.
                                    viewModel.setRailPadType(padOptions[index].name)
                                }
                                // Diagnostics name the LIVE pad
                                // (core/overlay now) plus boot pad
                                // when recovery is showing.
                                Text(
                                    stringResource(
                                        R.string.apex_menu_pad_diagnostics,
                                        selectedPad?.name ?: activePad?.name ?: "?",
                                        selectedPad?.libretroDescriptor
                                            ?: activePad?.libretroDescriptor ?: "?",
                                        acceptedControllerId?.toString() ?: "?",
                                        PcsxRearmedOptions.padTypeFor(
                                            selectedPad?.name ?: activePad?.name,
                                        ) ?: "?",
                                        physicalAnalogEvents.toString(),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ApexSecondaryText,
                                )
                                if (padRecovery) {
                                    Text(
                                        stringResource(
                                            R.string.apex_menu_pad_boot_diagnostics,
                                            activePad?.name ?: "?",
                                            selectedPad?.name ?: "?",
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ApexDanger,
                                    )
                                }
                                controllerMatchNote?.let { note ->
                                    Text(
                                        note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ApexSecondaryText,
                                    )
                                }
                                Text(
                                    stringResource(
                                        R.string.apex_menu_touch_analog_diagnostics,
                                        touchButtonEvents.toString(),
                                        lastTouchButton ?: "—",
                                        touchAnalogEvents.toString(),
                                        lastTouchAnalog ?: "—",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ApexSecondaryText,
                                )
                            }
                            SwitchRow(
                                stringResource(R.string.touch_diagonals),
                                checked = settings.allowDiagonals,
                            ) { onUpdate(settings.copy(allowDiagonals = it)) }
                            if (ApexSpecs.supportsStickDpadMirror(
                                    controllerConfig.touchControllerID,
                                )
                            ) {
                                SwitchRow(
                                    stringResource(R.string.touch_mirror_stick),
                                    checked = settings.mirrorStickToDpad,
                                ) { onUpdate(settings.copy(mirrorStickToDpad = it)) }
                            }
                            val stickControls = allControls
                            if (stickControls.any {
                                    it.kind == ApexControlKind.STICK &&
                                        it.motionSource == ApexMotionSource.LEFT_STICK
                                }
                            ) {
                                SwitchRow(
                                    stringResource(R.string.touch_floating_left_stick),
                                    checked = settings.floatingLeftStick,
                                ) { onUpdate(settings.copy(floatingLeftStick = it)) }
                            }
                            if (stickControls.any {
                                    it.kind == ApexControlKind.STICK &&
                                        it.motionSource == ApexMotionSource.RIGHT_STICK
                                }
                            ) {
                                SwitchRow(
                                    stringResource(R.string.touch_floating_right_stick),
                                    checked = settings.floatingRightStick,
                                ) { onUpdate(settings.copy(floatingRightStick = it)) }
                            }
                            Text(
                                stringResource(R.string.touch_floating_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = ApexSecondaryText,
                            )
                            SliderRow(
                                stringResource(R.string.touch_deadzone),
                                settings.stickDeadzone,
                                0f..0.4f,
                                formatPercent = true,
                            ) { onUpdate(settings.copy(stickDeadzone = it)) }
                            SliderRow(
                                stringResource(R.string.touch_sensitivity),
                                settings.stickSensitivity,
                                0.5f..2f,
                                valueLabel = "%.2fx".format(settings.stickSensitivity),
                            ) { onUpdate(settings.copy(stickSensitivity = it)) }
                        }
                    }
                    if (controllerCoreOptions.isNotEmpty()) {
                        item(key = "controller-core-title") {
                            SectionTitle(stringResource(R.string.apex_menu_core_controller))
                        }
                        items(controllerCoreOptions, key = { "core-${it.key}" }) { option ->
                            CoreOptionCard(option)
                        }
                    }
                }
                ApexControllerSection.HOTKEYS_MACROS ->
                    item(key = "controller-hotkeys") {
                        MenuCard(stringResource(R.string.apex_menu_hotkeys)) {
                            Text(
                                stringResource(R.string.apex_menu_hotkeys_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = ApexSecondaryText,
                            )
                            TouchComboSettings(controllerConfig, settings, onUpdate)
                        }
                    }
                ApexControllerSection.MAPPING ->
                    item(key = "controller-mapping") {
                        // Summary + expandable detail: the full list was
                        // every button row repeating the pad name, a
                        // long repetitive scroll (Mike's video).
                        var mappingExpanded by remember { mutableStateOf(false) }
                        val mappingControls = hideable
                        MenuCard(stringResource(R.string.apex_menu_mapping)) {
                            if (physicalPads.isEmpty()) {
                                Text(
                                    stringResource(R.string.apex_menu_mapping_none),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                )
                            } else {
                                physicalPads.forEach { padName ->
                                    Text(padName, color = Color.White, fontSize = 14.sp)
                                }
                            }
                            ActionRow(
                                stringResource(R.string.apex_menu_mapping_touch),
                                controllerDisplayName(controllerConfig.touchControllerID) +
                                    " · " + mappingControls.size,
                                chevron = true,
                            ) { mappingExpanded = !mappingExpanded }
                            if (mappingExpanded) {
                                HorizontalDivider(color = ApexDivider)
                                mappingControls.forEach { (_, label) ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            label,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            controllerDisplayName(
                                                controllerConfig.touchControllerID,
                                            ),
                                            color = ApexSecondaryText,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            DisabledRow(
                                stringResource(R.string.apex_menu_multitap),
                                stringResource(R.string.apex_menu_multitap_hint),
                            )
                            DisabledRow(
                                stringResource(R.string.apex_menu_usb_keyboard),
                                stringResource(R.string.apex_menu_not_in_apexrgs),
                            )
                            DisabledRow(
                                stringResource(R.string.apex_menu_gesture),
                                stringResource(R.string.apex_menu_not_in_apexrgs),
                            )
                        }
                    }
                ApexControllerSection.RUMBLE ->
                    item(key = "controller-rumble") {
                        MenuCard(stringResource(R.string.settings_title_enable_rumble)) {
                            SwitchRow(
                                stringResource(R.string.apex_menu_game_rumble),
                                stringResource(R.string.apex_menu_game_rumble_hint),
                                rumbleState.value,
                            ) { rumbleState.value = it }
                            SwitchRow(
                                stringResource(R.string.apex_menu_phone_vibration),
                                stringResource(R.string.apex_menu_phone_vibration_hint),
                                deviceRumbleState.value,
                            ) { deviceRumbleState.value = it }
                            SliderRow(
                                stringResource(R.string.apex_menu_vibration_strength),
                                vibrationStrength.value.toFloat(),
                                0f..100f,
                                valueLabel = "${vibrationStrength.value}%",
                                subtitle = stringResource(R.string.apex_menu_vibration_hint),
                            ) { vibrationStrength.value = it.toInt() }
                            Text(
                                stringResource(R.string.apex_menu_rumble_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = ApexSecondaryText,
                            )
                        }
                    }
                ApexControllerSection.PRESETS_RESET ->
                    item(key = "controller-presets") {
                        MenuCard(stringResource(R.string.apex_menu_presets_reset)) {
                            PresetSettings(viewModel, settings, onUpdate)
                            FlowRow(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TextButton(onClick = { viewModel.resetTouchControls() }) {
                                    Text(stringResource(R.string.touch_reset_game_layout))
                                }
                                TextButton(
                                    onClick = { viewModel.resetSystemTouchControls() },
                                ) {
                                    Text(stringResource(R.string.touch_reset_system_layout))
                                }
                                TextButton(
                                    onClick = {
                                        viewModel.saveTouchControlsAsSystemDefault(settings)
                                    },
                                ) {
                                    Text(stringResource(R.string.touch_save_system_default))
                                }
                            }
                        }
                    }
            }
        }
    }

    @Composable
    fun Panel(layout: ApexMenuLayout) {
        // Grouping/filtering cached per core-options list, computed
        // once here instead of inside every tab recomposition.
        // Wiimote options only on Wii: Dolphin exposes them for
        // GameCube games too and they polluted the Controller tab.
        val visibleCoreOptions =
            remember(coreOptions, headerSystem) {
                ApexMenuCoreOptions.visibleOptions(coreOptions, headerSystem)
            }
        val displayOptions =
            remember(visibleCoreOptions) {
                ApexMenuCoreOptions.displayOptions(visibleCoreOptions)
            }
        val performanceOptions =
            remember(visibleCoreOptions) {
                ApexMenuCoreOptions.performanceOptions(visibleCoreOptions)
            }
        val controllerCoreOptions =
            remember(visibleCoreOptions) {
                ApexMenuCoreOptions.controllerOptions(visibleCoreOptions)
            }
        val fixCounts =
            remember(visibleCoreOptions) {
                ApexFixGroup.entries.associateWith {
                    ApexMenuCoreOptions.fixOptions(visibleCoreOptions, it).size
                }
            }
        val currentFixOptions =
            remember(visibleCoreOptions, fixGroup) {
                fixGroup?.let { ApexMenuCoreOptions.fixOptions(visibleCoreOptions, it) }
                    ?: emptyList()
            }
        val listState =
            when (tab) {
                ApexRailTab.PLAY -> playListState
                ApexRailTab.DISPLAY -> displayListState
                ApexRailTab.FIXES -> if (fixGroup == null) fixesListState else fixGroupListState
                ApexRailTab.PERFORMANCE -> performanceListState
                ApexRailTab.CONTROLLER -> controllerListState
                null -> playListState
            }
        Surface(
            modifier =
                Modifier
                    .width(layout.panelWidthDp.dp)
                    .fillMaxHeight(),
            shape = RoundedCornerShape(16.dp),
            color = ApexPanelColor,
            contentColor = Color.White,
            shadowElevation = 8.dp,
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(ApexPanelColor)
                    .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Header (and Done) fixed on opaque panel color, never
                // scrolls away; the lazy viewport below is clipped so
                // rows can never draw under or through the header.
                Header(layout)
                Box(Modifier.weight(1f)) {
                    CompositionLocalProvider(
                        LocalSliderDragActive provides { active ->
                            sliderActiveCount =
                                if (active) {
                                    sliderActiveCount + 1
                                } else {
                                    (sliderActiveCount - 1).coerceAtLeast(0)
                                }
                        },
                    ) {
                        LazyColumn(
                            state = listState,
                            // Slider drag locks panel scroll so a
                            // slightly diagonal thumb drag adjusts the
                            // slider instead of scrolling the tab.
                            userScrollEnabled = sliderActiveCount == 0,
                            contentPadding = PaddingValues(end = 14.dp, bottom = 44.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp)),
                        ) {
                            when (tab) {
                                ApexRailTab.PLAY -> {
                                    item(key = "play-main") { PlayMainCard() }
                                    item(key = "play-on-screen") { PlayOnScreenCard() }
                                    item(key = "play-saves") { PlaySavesCard() }
                                }
                                ApexRailTab.DISPLAY -> {
                                    item(key = "display-renderer") { DisplayRendererCard() }
                                    item(key = "display-gpu") { DisplayGpuCard() }
                                    item(key = "display-core-title") {
                                        SectionTitle(
                                            stringResource(R.string.apex_menu_core_display),
                                        )
                                    }
                                    if (displayOptions.isEmpty()) {
                                        item(key = "display-core-empty") {
                                            CoreOptionsEmptyOrLoading(empty = true)
                                        }
                                    }
                                    items(
                                        displayOptions,
                                        key = { "display-${it.key}" },
                                    ) { option -> CoreOptionCard(option) }
                                    item(key = "display-filter") { DisplayFilterCard() }
                                    item(key = "display-layout") { DisplayLayoutCard() }
                                    item(key = "display-disabled") { DisplayDisabledCard() }
                                }
                                ApexRailTab.FIXES -> {
                                    val group = fixGroup
                                    if (group == null) {
                                        item(key = "fixes-list") {
                                            Column(
                                                verticalArrangement =
                                                    Arrangement.spacedBy(8.dp),
                                            ) { FixesListCards(fixCounts, visibleCoreOptions.size) }
                                        }
                                    } else {
                                        item(key = "fixes-back") {
                                            ActionRow(
                                                "‹  " +
                                                    stringResource(R.string.apex_menu_back),
                                                fixGroupTitle(group),
                                            ) { fixGroup = null }
                                        }
                                        item(key = "fixes-title") {
                                            SectionTitle(fixGroupTitle(group))
                                        }
                                        if (currentFixOptions.isEmpty() &&
                                            coreOptionsLoading
                                        ) {
                                            item(key = "fixes-loading") {
                                                CoreOptionsEmptyOrLoading(empty = false)
                                            }
                                        }
                                        items(
                                            currentFixOptions,
                                            key = { "fix-${it.key}" },
                                        ) { option -> CoreOptionCard(option) }
                                        item(key = "fixes-extra") {
                                            FixesGroupExtra(
                                                group,
                                                currentFixOptions.isEmpty(),
                                            )
                                        }
                                    }
                                }
                                ApexRailTab.PERFORMANCE -> {
                                    item(key = "performance-tuning") {
                                        PerformanceTuningCard()
                                    }
                                    item(key = "performance-speed") {
                                        PerformanceSpeedCard()
                                    }
                                    item(key = "performance-core-title") {
                                        SectionTitle(
                                            stringResource(
                                                R.string.apex_menu_core_performance,
                                            ),
                                        )
                                    }
                                    if (performanceOptions.isEmpty() && !isPs2) {
                                        item(key = "performance-core-empty") {
                                            CoreOptionsEmptyOrLoading(empty = true)
                                        }
                                    }
                                    items(
                                        performanceOptions,
                                        key = { "performance-${it.key}" },
                                    ) { option -> CoreOptionCard(option) }
                                    item(key = "performance-ps2") {
                                        PerformancePs2Card(performanceOptions.isEmpty())
                                    }
                                    item(key = "performance-stats") {
                                        PerformanceStatsCard()
                                    }
                                }
                                ApexRailTab.CONTROLLER ->
                                    controllerItems(controllerCoreOptions)
                                null -> Unit
                            }
                        }
                    }
                    // Scroll affordances: a slim draggable scrollbar on
                    // the panel edge (drag or tap to jump anywhere,
                    // including straight back to the top) plus a
                    // More/Top pill. More hides at the bottom and Top
                    // replaces it, so reverse scrolling never depends
                    // on a hard fling (Mike: "Can't scroll back up").
                    val scrollInfo by remember(listState) {
                        derivedStateOf {
                            val info = listState.layoutInfo
                            val first = info.visibleItemsInfo.firstOrNull()
                            val last = info.visibleItemsInfo.lastOrNull()
                            Triple(
                                ApexMenuLayoutMath.scrollProgress(
                                    firstVisibleIndex = listState.firstVisibleItemIndex,
                                    firstVisibleOffsetPx =
                                        listState.firstVisibleItemScrollOffset,
                                    firstVisibleSizePx = first?.size ?: 0,
                                    totalCount = info.totalItemsCount,
                                ),
                                ApexMenuLayoutMath.isAtBottom(
                                    lastVisibleIndex = last?.index ?: -1,
                                    lastVisibleBottomPx =
                                        (last?.offset ?: 0) + (last?.size ?: 0),
                                    viewportEndPx = info.viewportEndOffset,
                                    totalCount = info.totalItemsCount,
                                ),
                                info.totalItemsCount,
                            )
                        }
                    }
                    val (scrollProgress, atBottom, totalItems) = scrollInfo
                    val canScrollBackward by remember(listState) {
                        derivedStateOf { listState.canScrollBackward }
                    }
                    if (totalItems > 1 && (canScrollBackward || !atBottom)) {
                        BoxWithConstraints(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .width(16.dp)
                                .pointerInput(listState, totalItems) {
                                    detectTapGestures { offset ->
                                        val target =
                                            ApexMenuLayoutMath.scrollTargetIndex(
                                                offset.y / size.height,
                                                totalItems,
                                            )
                                        scope.launch { listState.scrollToItem(target) }
                                    }
                                }.pointerInput(listState, totalItems) {
                                    detectVerticalDragGestures { change, _ ->
                                        change.consume()
                                        val target =
                                            ApexMenuLayoutMath.scrollTargetIndex(
                                                change.position.y / size.height,
                                                totalItems,
                                            )
                                        scope.launch { listState.scrollToItem(target) }
                                    }
                                },
                        ) {
                            val thumbHeight = (maxHeight * 0.18f).coerceAtLeast(36.dp)
                            val thumbTravel = (maxHeight - thumbHeight).coerceAtLeast(0.dp)
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(y = thumbTravel * scrollProgress)
                                    .width(5.dp)
                                    .height(thumbHeight)
                                    .background(
                                        ApexAccent.copy(alpha = 0.75f),
                                        RoundedCornerShape(3.dp),
                                    ),
                            )
                        }
                    }
                    if (!atBottom || canScrollBackward) {
                        val showTop = atBottom && canScrollBackward
                        Surface(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 20.dp, bottom = 4.dp)
                                    .clickable {
                                        scope.launch {
                                            if (showTop) {
                                                listState.animateScrollToItem(0)
                                            } else {
                                                val info = listState.layoutInfo
                                                listState.animateScrollToItem(
                                                    ApexMenuLayoutMath.moreScrollTarget(
                                                        firstVisibleIndex =
                                                            listState.firstVisibleItemIndex,
                                                        visibleCount =
                                                            info.visibleItemsInfo.size,
                                                        totalCount = info.totalItemsCount,
                                                    ),
                                                )
                                            }
                                        }
                                    },
                            shape = RoundedCornerShape(12.dp),
                            color = ApexAccent,
                            contentColor = Color.White,
                            shadowElevation = 4.dp,
                        ) {
                            Text(
                                if (showTop) {
                                    "⌃  " + stringResource(R.string.apex_menu_top)
                                } else {
                                    "⌄  " + stringResource(R.string.apex_menu_more)
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier =
                                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun Rail(layout: ApexMenuLayout) {
        Column(
            modifier =
                Modifier
                    .width(layout.railWidthDp.dp)
                    .fillMaxHeight()
                    .background(ApexRailColor, RoundedCornerShape(16.dp))
                    .padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Top),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RailItem(
                Icons.Default.Menu,
                R.string.apex_menu_play,
                tab == ApexRailTab.PLAY,
                layout.railItemDp,
            ) { selectTab(ApexRailTab.PLAY) }
            RailItem(
                Icons.Default.Monitor,
                R.string.apex_menu_display,
                tab == ApexRailTab.DISPLAY,
                layout.railItemDp,
            ) { selectTab(ApexRailTab.DISPLAY) }
            RailItem(
                Icons.Default.Build,
                R.string.apex_menu_fixes,
                tab == ApexRailTab.FIXES,
                layout.railItemDp,
            ) { selectTab(ApexRailTab.FIXES) }
            RailItem(
                Icons.Default.FlashOn,
                R.string.apex_menu_performance,
                tab == ApexRailTab.PERFORMANCE,
                layout.railItemDp,
                accent = ApexBolt,
            ) { selectTab(ApexRailTab.PERFORMANCE) }
            RailItem(
                Icons.Default.SportsEsports,
                R.string.apex_menu_controller,
                tab == ApexRailTab.CONTROLLER,
                layout.railItemDp,
            ) { selectTab(ApexRailTab.CONTROLLER) }
        }
    }

    /**
     * Slim floating edit toolbar: panel and rail are completely
     * hidden in edit mode so the game and every control stay visible
     * (Mike: "when editing controller in the menu it covers screen
     * so I can't see what I'm doing"). One translucent row at the top
     * edge, horizontally scrollable, minimizable to a single chip.
     * The menu button is a first-class editable control here: tap to
     * select, drag anywhere, Size -/+ and Reset position apply; it
     * has no Hide chip, so it can never be hidden with no way back.
     */
    @Composable
    fun EditToolbar() {
        if (toolbarMinimized) {
            Surface(
                modifier =
                    Modifier
                        .padding(top = 6.dp)
                        .clickable { toolbarMinimized = false },
                shape = RoundedCornerShape(14.dp),
                color = ApexPanelColor.copy(alpha = 0.88f),
                contentColor = Color.White,
                shadowElevation = 6.dp,
            ) {
                Text(
                    stringResource(R.string.apex_edit_show_bar),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            return
        }
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            color = ApexPanelColor.copy(alpha = 0.88f),
            contentColor = Color.White,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier =
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selectedLabel ?: stringResource(R.string.apex_edit_tap_select),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp),
                )
                if (selectedControlId != null) {
                    if (!selectedIsMenu) {
                        ApexChip(
                            selected = selectedHidden,
                            onClick = { toggleSelectedHidden() },
                            label = {
                                Text(
                                    stringResource(
                                        if (selectedHidden) {
                                            R.string.touch_show_selected
                                        } else {
                                            R.string.touch_hide_selected
                                        },
                                        selectedLabel.orEmpty(),
                                    ),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                    ApexChip(
                        selected = false,
                        onClick = {
                            onUpdate(
                                settings.withControlScale(
                                    selectedControlId,
                                    settings.scaleFor(selectedControlId) - 0.1f,
                                ),
                            )
                        },
                        label = {
                            Text(
                                stringResource(R.string.apex_edit_size_down),
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        },
                    )
                    Text(
                        "${(settings.scaleFor(selectedControlId) * 100).toInt()}%",
                        color = ApexAccent,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                    ApexChip(
                        selected = false,
                        onClick = {
                            onUpdate(
                                settings.withControlScale(
                                    selectedControlId,
                                    settings.scaleFor(selectedControlId) + 0.1f,
                                ),
                            )
                        },
                        label = {
                            Text(
                                stringResource(R.string.apex_edit_size_up),
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        },
                    )
                    ApexChip(
                        selected = false,
                        onClick = {
                            onUpdate(
                                settings.withControlOffset(
                                    selectedControlId,
                                    TouchControlOffset(),
                                ),
                            )
                        },
                        enabled = !settings.offsetFor(selectedControlId).isZero(),
                        label = {
                            Text(
                                stringResource(R.string.touch_reset_position),
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        },
                    )
                }
                ApexChip(
                    selected = snap,
                    onClick = { onSnapChange(!snap) },
                    label = {
                        Text(
                            stringResource(R.string.touch_snap),
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    },
                )
                ApexChip(
                    selected = false,
                    onClick = {
                        onUpdate(
                            settings
                                .copy(hiddenControls = emptySet(), hideAll = false)
                                .edit(Side.BOTH) { it.copy(hidden = false) },
                        )
                    },
                    label = {
                        Text(
                            stringResource(R.string.touch_show_all),
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    },
                )
                ApexChip(
                    selected = false,
                    onClick = {
                        editing = false
                        tab = ApexRailTab.CONTROLLER
                        onTabChange(ApexRailTab.CONTROLLER)
                    },
                    label = {
                        Text(
                            stringResource(R.string.apex_edit_panel),
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    },
                )
                ApexChip(
                    selected = false,
                    onClick = { toolbarMinimized = true },
                    label = {
                        Text(
                            stringResource(R.string.apex_edit_minimize),
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    },
                )
                ApexChip(
                    selected = true,
                    onClick = {
                        editing = false
                        viewModel.showEditControls(false)
                    },
                    label = {
                        Text(
                            stringResource(TouchR.string.touch_customize_button_done),
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = if (menuOnRight) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        val layout = ApexMenuLayoutMath.compute(maxWidth.value, maxHeight.value)
        if (editing && tab == null) {
            // Edit mode: no panel, no rail. Only the slim toolbar at
            // the top edge; game + all controls fully visible.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                EditToolbar()
            }
        } else {
            Row(
                modifier = Modifier.fillMaxHeight(),
                horizontalArrangement =
                    Arrangement.spacedBy(
                        layout.gapDp.dp,
                        if (menuOnRight) Alignment.End else Alignment.Start,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (menuOnRight) {
                    if (tab != null) Panel(layout)
                    Rail(layout)
                } else {
                    Rail(layout)
                    if (tab != null) Panel(layout)
                }
            }
        }
    }

    when (confirmAction) {
        "restart" ->
            AlertDialog(
                onDismissRequest = { confirmAction = null },
                title = { Text(stringResource(R.string.pause_restart_title)) },
                text = { Text(stringResource(R.string.pause_progress)) },
                dismissButton = {
                    TextButton(onClick = { confirmAction = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmAction = null
                            scope.launch {
                                viewModel.reset()
                                viewModel.showEditControls(false)
                            }
                        },
                    ) {
                        Text(stringResource(R.string.game_menu_restart))
                    }
                },
            )
        "quit" ->
            AlertDialog(
                onDismissRequest = { confirmAction = null },
                title = { Text(stringResource(R.string.pause_quit_title)) },
                text = { Text(stringResource(R.string.pause_progress)) },
                dismissButton = {
                    TextButton(onClick = { confirmAction = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmAction = null
                            viewModel.requestFinish()
                        },
                    ) {
                        Text(stringResource(R.string.game_menu_quit), color = ApexDanger)
                    }
                },
            )
        "deleteprogress" ->
            AlertDialog(
                onDismissRequest = { confirmAction = null },
                title = { Text(stringResource(R.string.apex_menu_delete_progress)) },
                text = { Text(stringResource(R.string.apex_menu_delete_progress_hint)) },
                dismissButton = {
                    TextButton(onClick = { confirmAction = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmAction = null
                            viewModel.deleteRailAutoSave()
                        },
                    ) {
                        Text(
                            stringResource(R.string.apex_menu_delete_progress),
                            color = ApexDanger,
                        )
                    }
                },
            )
        "quickload" ->
            AlertDialog(
                onDismissRequest = { confirmAction = null },
                title = { Text(stringResource(R.string.quick_load)) },
                text = { Text(stringResource(R.string.quick_load_warning)) },
                dismissButton = {
                    TextButton(onClick = { confirmAction = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmAction = null
                            viewModel.loadQuickSave()
                            viewModel.showEditControls(false)
                        },
                    ) {
                        Text(stringResource(R.string.game_menu_load))
                    }
                },
            )
    }
}

@Composable
private fun fixGroupTitle(group: ApexFixGroup): String =
    stringResource(
        when (group) {
            ApexFixGroup.DISPLAY -> R.string.apex_menu_fix_display
            ApexFixGroup.UPSCALING -> R.string.apex_menu_fix_upscaling
            ApexFixGroup.HARDWARE -> R.string.apex_menu_fix_hardware
            ApexFixGroup.SOFTWARE -> R.string.apex_menu_fix_software
            ApexFixGroup.GAMEDB -> R.string.apex_menu_fix_gamedb
            ApexFixGroup.RECOMPILER -> R.string.apex_menu_fix_recompiler
            ApexFixGroup.MEMORY -> R.string.apex_menu_fix_memory
            ApexFixGroup.PINE -> R.string.apex_menu_fix_pine
        },
    )

/** Rail icon: blue rounded-square outline when selected, like reference. */
@Composable
private fun RailItem(
    icon: ImageVector,
    labelId: Int,
    selected: Boolean,
    itemDp: Float = 48f,
    accent: Color = ApexAccent,
    onClick: () -> Unit,
) {
    val label = stringResource(labelId)
    Box(
        modifier =
            Modifier
                .size(itemDp.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                ).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size((itemDp - 6f).dp)
                    .background(
                        if (selected) accent.copy(alpha = 0.14f) else Color.Transparent,
                        RoundedCornerShape(12.dp),
                    ).then(
                        if (selected) {
                            Modifier.border(1.5.dp, accent, RoundedCornerShape(12.dp))
                        } else {
                            Modifier
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) accent else ApexSecondaryText,
                modifier = Modifier.size(if (itemDp < 46f) 20.dp else 23.dp),
            )
        }
    }
}

/** Lighter navy card grouping dense rows, reference style. */
@Composable
private fun MenuCard(
    title: String? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(ApexCardColor, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (title != null) {
            Text(
                title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
        content()
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    chevron: Boolean = false,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (enabled) Color.White else ApexSecondaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = ApexSecondaryText,
                    fontSize = 12.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Text(
                trailing,
                color = ApexSecondaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(end = 4.dp),
            )
        }
        if (chevron) {
            Text("›", color = ApexSecondaryText, fontSize = 20.sp)
        }
    }
}

@Composable
private fun DisabledRow(
    title: String,
    subtitle: String,
) {
    ActionRow(title, subtitle, enabled = false) {}
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (enabled) Color.White else ApexSecondaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = ApexSecondaryText,
                    fontSize = 12.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Switch(
            modifier = Modifier.semantics { contentDescription = title },
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ApexAccent,
                    uncheckedThumbColor = ApexSecondaryText,
                    uncheckedTrackColor = ApexChipColor,
                    uncheckedBorderColor = ApexDivider,
                    disabledCheckedTrackColor = ApexDivider,
                    disabledUncheckedTrackColor = ApexChipColor,
                ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    ChipRow(title, null, options, selectedIndex, true, onSelect)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(
    title: String,
    subtitle: String?,
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
) {
    if (ApexMenuCoreOptions.usesSelectRow(options.size)) {
        SelectRow(title, subtitle, options, selectedIndex, enabled, onSelect)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            title,
            color = if (enabled) Color.White else ApexSecondaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        if (subtitle != null) {
            Text(subtitle, color = ApexSecondaryText, fontSize = 12.sp)
        }
        BoxWithConstraints {
            val chipMax = maxWidth
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                options.forEachIndexed { index, label ->
                    ApexChip(
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                        enabled = enabled,
                        maxWidth = chipMax,
                        label = { Text(label, fontSize = 12.sp) },
                    )
                }
            }
        }
    }
}

/** Dark navy chip, blue outline + blue text when selected. */
@Composable
private fun ApexChip(
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    maxWidth: Dp = 220.dp,
    fixedWidth: Dp? = null,
    label: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .then(
                    if (fixedWidth != null) {
                        Modifier.width(fixedWidth)
                    } else {
                        Modifier.widthIn(max = maxWidth)
                    },
                ).clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        selected -> ApexAccent.copy(alpha = 0.16f)
                        else -> ApexChipColor
                    },
                ).border(
                    1.dp,
                    when {
                        selected -> ApexAccent
                        else -> ApexDivider
                    },
                    RoundedCornerShape(10.dp),
                ).clickable(enabled = enabled, onClick = onClick)
                .padding(
                    horizontal = if (fixedWidth != null) 4.dp else 10.dp,
                    vertical = 6.dp,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(color = Color.Transparent) {
            Box {
                // Tint via composition local substitute: wrap label text
                // color by re-emitting with alpha when disabled.
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides
                        when {
                            !enabled -> ApexSecondaryText.copy(alpha = 0.55f)
                            selected -> ApexAccent
                            else -> Color.White
                        },
                ) {
                    label()
                }
            }
        }
    }
}

/**
 * Compact select row for options with many values: title + current
 * value button opening a dropdown, instead of a wall of chips that
 * made tabs compose slowly and scroll forever.
 */
@Composable
private fun SelectRow(
    title: String,
    subtitle: String?,
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            title,
            color = if (enabled) Color.White else ApexSecondaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        if (subtitle != null) {
            Text(subtitle, color = ApexSecondaryText, fontSize = 12.sp)
        }
        Box {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ApexChipColor)
                        .border(1.dp, ApexAccent, RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled) { expanded = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    options.getOrNull(selectedIndex).orEmpty(),
                    color = ApexAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("⌄", color = ApexAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier =
                    Modifier
                        .heightIn(max = 320.dp)
                        .background(ApexCardColor),
            ) {
                options.forEachIndexed { index, label ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (index == selectedIndex) "●  $label" else label,
                                color =
                                    if (index == selectedIndex) {
                                        ApexAccent
                                    } else {
                                        Color.White
                                    },
                                fontSize = 13.sp,
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(index)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    formatPercent: Boolean = false,
    valueLabel: String? = null,
    subtitle: String? = null,
    onChange: (Float) -> Unit,
) {
    // Local value while touching: the thumb follows the finger even
    // if the hoisted settings state recomposes or a debounced persist
    // emits an older value mid-drag. Previously every tick round-
    // tripped through root settings state and the whole non-lazy tab
    // recomposed, so drags stalled and only taps registered.
    var localValue by remember(title) { mutableStateOf(value) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val dragged by interactionSource.collectIsDraggedAsState()
    val active = pressed || dragged
    val setDragActive = LocalSliderDragActive.current
    var reportedActive by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active != reportedActive) {
            reportedActive = active
            setDragActive(active)
        }
    }
    // A slider removed mid-drag (tab switch, scroll) must release the
    // panel scroll lock, or the whole menu stops scrolling.
    DisposableEffect(Unit) {
        onDispose {
            if (reportedActive) setDragActive(false)
        }
    }
    LaunchedEffect(value, active) {
        if (!active) localValue = value
    }
    val shown = if (active) localValue else value
    Column {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
                if (active || valueLabel == null) {
                    when {
                        formatPercent -> "${(shown * 100).toInt()}%"
                        valueLabel != null && !active -> valueLabel
                        valueRange.endInclusive > 20f -> "${shown.toInt()}%"
                        else -> "%.2f".format(shown)
                    }
                } else {
                    valueLabel
                },
                color = ApexAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        if (subtitle != null) {
            Text(subtitle, color = ApexSecondaryText, fontSize = 12.sp)
        }
        Slider(
            value = shown.coerceIn(valueRange),
            onValueChange = { next ->
                localValue = next
                onChange(next)
            },
            valueRange = valueRange,
            interactionSource = interactionSource,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .semantics { contentDescription = title },
            colors =
                SliderDefaults.colors(
                    thumbColor = ApexAccent,
                    activeTrackColor = ApexAccent,
                    inactiveTrackColor = ApexChipColor,
                ),
        )
    }
}

private fun hideableControls(id: TouchControllerID): List<Pair<String, String>> {
    val controls = ApexSpecs.controls(id).filter { !it.isMenu }
    val duplicateLabels =
        controls.groupBy { it.label }.filterValues { it.size > 1 }.keys
    return controls.map { control ->
        val label =
            if (control.label in duplicateLabels) {
                val side =
                    when {
                        "left" in control.id -> " (left)"
                        "right" in control.id -> " (right)"
                        else -> ""
                    }
                control.label + side
            } else {
                control.label
            }
        control.id to label
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetSettings(
    viewModel: BaseGameScreenViewModel,
    settings: Settings,
    onUpdate: (Settings) -> Unit,
) {
    val presets by remember(viewModel) { viewModel.getTouchControlPresets() }
        .collectAsState(emptyMap())
    var name by remember(viewModel) {
        // Short default so the field never truncates mid-title in
        // portrait ("Luigi's M…"): drop region/revision suffixes.
        mutableStateOf(
            viewModel
                .touchControlsGameTitle()
                .substringBefore(" (")
                .trim()
                .take(40),
        )
    }
    Text(
        stringResource(R.string.touch_presets),
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    )
    // Portrait/narrow panel: name field and Save stack full-width
    // instead of squeezing side by side and truncating the name.
    BoxWithConstraints {
        if (maxWidth < 340.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 2,
                    placeholder = { Text(stringResource(R.string.touch_preset_name_hint)) },
                )
                Button(
                    onClick = { viewModel.saveTouchControlPreset(name, settings) },
                    enabled = name.isNotBlank(),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = ApexAccent,
                            contentColor = Color.White,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.touch_preset_save))
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.weight(1f),
                    singleLine = false,
                    maxLines = 2,
                    placeholder = { Text(stringResource(R.string.touch_preset_name_hint)) },
                )
                Button(
                    onClick = { viewModel.saveTouchControlPreset(name, settings) },
                    enabled = name.isNotBlank(),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = ApexAccent,
                            contentColor = Color.White,
                        ),
                ) {
                    Text(stringResource(R.string.touch_preset_save))
                }
            }
        }
    }
    presets.keys.sorted().forEach { presetName ->
        FlowRow(
            verticalArrangement = Arrangement.Center,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                presetName,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 170.dp),
            )
            TextButton(onClick = { presets[presetName]?.let(onUpdate) }) {
                Text(stringResource(R.string.touch_preset_load))
            }
            TextButton(onClick = { viewModel.duplicateTouchControlPreset(presetName) }) {
                Text(stringResource(R.string.touch_preset_duplicate))
            }
            TextButton(onClick = { viewModel.deleteTouchControlPreset(presetName) }) {
                Text(stringResource(R.string.touch_preset_delete))
            }
        }
    }
}

@Composable
private fun TouchComboSettings(
    controllerConfig: ControllerConfig,
    settings: Settings,
    onChange: (Settings) -> Unit,
) {
    val buttons = touchComboButtons(controllerConfig.touchControllerID)
    if (buttons.size < 2) return
    val enabled =
        settings.comboFirst?.let(buttons::containsKey) == true &&
            settings.comboSecond?.let(buttons::containsKey) == true &&
            settings.comboFirst != settings.comboSecond
    SwitchRow(
        stringResource(R.string.touch_combo_enable),
        checked = enabled,
    ) {
        onChange(
            if (it) {
                settings.copy(
                    comboFirst = buttons.keys.first(),
                    comboSecond = buttons.keys.elementAt(1),
                )
            } else {
                settings.copy(comboFirst = null, comboSecond = null)
            },
        )
    }
    if (enabled) {
        Text(
            stringResource(R.string.touch_combo_hint),
            style = MaterialTheme.typography.bodySmall,
            color = ApexSecondaryText,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                ComboPicker(buttons, settings.comboFirst, settings.comboSecond) {
                    onChange(settings.copy(comboFirst = it))
                }
            }
            Box(Modifier.weight(1f)) {
                ComboPicker(buttons, settings.comboSecond, settings.comboFirst) {
                    onChange(settings.copy(comboSecond = it))
                }
            }
        }
    }
}

@Composable
private fun ComboPicker(
    buttons: Map<Int, String>,
    selected: Int?,
    excluded: Int?,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                selected?.let { buttons[it] }.orEmpty(),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            buttons.filterKeys { it != excluded }.forEach { (key, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onSelect(key)
                    },
                )
            }
        }
    }
}
