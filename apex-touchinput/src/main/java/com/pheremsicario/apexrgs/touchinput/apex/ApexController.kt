package com.pheremsicario.apexrgs.touchinput.apex

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerID
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerSettingsManager
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Saved offset for a control, migrating pre-Apex (legacy id) layouts. */
fun TouchControllerSettingsManager.Settings.apexOffset(control: ApexControl): Pair<Float, Float> {
    val own = offsetFor(control.id)
    if (!own.isZero()) return own.x to own.y
    val legacy = control.legacyId?.let { offsetFor(it) }
    return if (legacy != null && !legacy.isZero()) legacy.x to legacy.y else 0f to 0f
}

/** Hidden state for a control, migrating pre-Apex (legacy id) layouts. */
fun TouchControllerSettingsManager.Settings.apexHidden(control: ApexControl): Boolean {
    if (control.isMenu) return false
    if (hideAll) return true
    if (control.id in hiddenControls) return true
    if (control.legacyId != null && control.legacyId in hiddenControls) return true
    val sideHidden =
        if (control.anchorX < 0.5f) {
            pad(TouchControllerSettingsManager.Side.LEFT).hidden
        } else {
            pad(TouchControllerSettingsManager.Side.RIGHT).hidden
        }
    return sideHidden
}

private val ApexBlack = Color(0xCC0A0A0C)
private val ApexRed = Color(0xFFD92632)
private val ApexWhite = Color(0xFFF2F2F2)

/** Apex look: filled controls only, never outline rings. */
object ApexStyle {
    const val OUTLINE_WIDTH = 0f
}

/**
 * Console pad skins: original Apex art that echoes each system's real
 * pad (DualShock symbols, SNES colors, GameCube A/B/C-stick, Genesis
 * rows...) without logos or copied artwork. [fill] is the button body,
 * [label] the legend color. Skin modes: console colors, apex
 * black/red, ghost translucent grey.
 */
private data class PadSkin(
    val fill: Color,
    val label: Color,
)

private val SkinDark = PadSkin(Color(0xE61B1B20), ApexWhite)

// Apex black/red (default): charcoal-black body lifted enough to
// read on black margins, white legends, red only as accent
// (PlayStation symbols, thin edge ring, stick ticks, pressed fill).
// Black dominant, red not bleeding everywhere, never a red pad.
private val SkinApex = PadSkin(Color(0xE61E1E24), ApexWhite)
private val ApexEdge = Color(0xFF6E1A22)

// Menu button tokens: navy disc, blue glyph, matching the blue
// rail menu it opens. Controller skin stays black/red.
private val MenuButtonFill = Color(0xE6122A44)
private val MenuButtonLabel = Color(0xFF8FBEFF)
private val EditSelectedFill = Color(0xFF2E7CD6)
private val SkinGrey = PadSkin(Color(0xE63A3A42), ApexWhite)

private fun consoleSkin(
    controllerId: TouchControllerID,
    label: String,
): PadSkin =
    when (controllerId) {
        TouchControllerID.PSX,
        TouchControllerID.PSX_DUALSHOCK,
        TouchControllerID.PS2_DUALSHOCK,
        TouchControllerID.PSP,
        ->
            when (label) {
                // Classic symbol colors on a near-black body.
                "△" -> PadSkin(Color(0xE6161E1A), Color(0xFF4CC38A))
                "○" -> PadSkin(Color(0xE61E1618), Color(0xFFE5484D))
                "×" -> PadSkin(Color(0xE6161826), Color(0xFF8B9CF9))
                "□" -> PadSkin(Color(0xE6261620), Color(0xFFF28BB4))
                else -> SkinDark
            }
        TouchControllerID.SNES ->
            when (label) {
                "A" -> PadSkin(Color(0xE6D63A31), ApexWhite)
                "B" -> PadSkin(Color(0xE6E9B93C), Color(0xFF1B1B20))
                "X" -> PadSkin(Color(0xE62E6FDB), ApexWhite)
                "Y" -> PadSkin(Color(0xE63FAE6A), ApexWhite)
                else -> SkinGrey
            }
        TouchControllerID.GB ->
            if (label == "A" || label == "B") {
                PadSkin(Color(0xE6A4133C), ApexWhite)
            } else {
                SkinGrey
            }
        TouchControllerID.GBA ->
            if (label == "A" || label == "B") {
                PadSkin(Color(0xE65B4B8A), ApexWhite)
            } else {
                SkinGrey
            }
        TouchControllerID.NES ->
            if (label == "A" || label == "B") {
                PadSkin(Color(0xE6D92632), ApexWhite)
            } else {
                SkinGrey
            }
        TouchControllerID.DESMUME,
        TouchControllerID.MELONDS,
        TouchControllerID.NINTENDO_3DS,
        ->
            when (label) {
                "A" -> PadSkin(Color(0xE62A2A30), Color(0xFFE5484D))
                "B" -> PadSkin(Color(0xE62A2A30), Color(0xFFE9B93C))
                "X" -> PadSkin(Color(0xE62A2A30), Color(0xFF5B8DEF))
                "Y" -> PadSkin(Color(0xE62A2A30), Color(0xFF4CC38A))
                else -> SkinGrey
            }
        TouchControllerID.N64 ->
            when (label) {
                "A" -> PadSkin(Color(0xE62E5FDB), ApexWhite)
                "B" -> PadSkin(Color(0xE63FAE6A), ApexWhite)
                "START" -> PadSkin(Color(0xE6D92632), ApexWhite)
                "Z" -> SkinGrey
                else -> SkinDark
            }
        TouchControllerID.GAMECUBE ->
            when (label) {
                "A" -> PadSkin(Color(0xE63FAE6A), ApexWhite)
                "B" -> PadSkin(Color(0xE6D63A31), ApexWhite)
                "Z" -> PadSkin(Color(0xE66C4AB0), ApexWhite)
                "X", "Y" -> SkinGrey
                else -> SkinDark
            }
        TouchControllerID.DREAMCAST ->
            when (label) {
                "A" -> PadSkin(Color(0xE6D63A31), ApexWhite)
                "B" -> PadSkin(Color(0xE62E6FDB), ApexWhite)
                "X" -> PadSkin(Color(0xE6E9B93C), Color(0xFF1B1B20))
                "Y" -> PadSkin(Color(0xE63FAE6A), ApexWhite)
                else -> SkinDark
            }
        TouchControllerID.GENESIS_3,
        TouchControllerID.GENESIS_6,
        ->
            when (label) {
                "A", "B", "C" -> PadSkin(Color(0xE6232328), Color(0xFFE5484D))
                "X", "Y", "Z" -> PadSkin(Color(0xE63A3A42), ApexWhite)
                else -> SkinDark
            }
        TouchControllerID.ARCADE_4,
        TouchControllerID.ARCADE_6,
        ->
            when (label) {
                "1" -> PadSkin(Color(0xE6D63A31), ApexWhite)
                "2" -> PadSkin(Color(0xE6E9B93C), Color(0xFF1B1B20))
                "3" -> PadSkin(Color(0xE63FAE6A), ApexWhite)
                "4" -> PadSkin(Color(0xE62E6FDB), ApexWhite)
                "5" -> PadSkin(Color(0xE66C4AB0), ApexWhite)
                "6" -> PadSkin(Color(0xE6E07B2A), ApexWhite)
                else -> SkinDark
            }
        TouchControllerID.SMS,
        TouchControllerID.GG,
        ->
            if (label == "1" || label == "2") {
                PadSkin(Color(0xE62E5FDB), ApexWhite)
            } else {
                SkinDark
            }
        TouchControllerID.ATARI2600,
        TouchControllerID.ATARI7800,
        ->
            when (label) {
                "FIRE", "1" -> PadSkin(Color(0xE6D63A31), ApexWhite)
                "2" -> PadSkin(Color(0xE6E07B2A), ApexWhite)
                else -> SkinDark
            }
        TouchControllerID.PCE ->
            if (label == "I" || label == "II") {
                PadSkin(Color(0xE6E07B2A), ApexWhite)
            } else {
                SkinDark
            }
        TouchControllerID.LYNX,
        TouchControllerID.NGP,
        TouchControllerID.WS_LANDSCAPE,
        TouchControllerID.WS_PORTRAIT,
        ->
            when (label) {
                "A" -> PadSkin(Color(0xE6E07B2A), ApexWhite)
                "B" -> PadSkin(Color(0xE6D63A31), ApexWhite)
                else -> SkinDark
            }
        TouchControllerID.DOS ->
            when (label) {
                "A" -> PadSkin(Color(0xE63FAE6A), ApexWhite)
                "B" -> PadSkin(Color(0xE6D63A31), ApexWhite)
                "X" -> PadSkin(Color(0xE62E6FDB), ApexWhite)
                "Y" -> PadSkin(Color(0xE6E9B93C), Color(0xFF1B1B20))
                else -> SkinDark
            }
    }

private fun buttonSkin(
    controllerId: TouchControllerID,
    control: ApexControl,
    skinMode: String,
): PadSkin =
    when {
        skinMode == TouchControllerSettingsManager.SKIN_GHOST ->
            // Reference material: translucent mid-grey everywhere
            // (readable over a black game, like the video), classic
            // symbol colors kept on PlayStation legends.
            PadSkin(
                GhostFill,
                if (control.label in PlayStationSymbols) {
                    consoleSkin(controllerId, control.label).label
                } else {
                    ApexWhite
                },
            )
        control.isMenu -> PadSkin(MenuButtonFill, MenuButtonLabel)
        skinMode == TouchControllerSettingsManager.SKIN_APEX ->
            if (control.label in PlayStationSymbols) {
                SkinApex.copy(label = ApexRed)
            } else {
                SkinApex
            }
        else -> consoleSkin(controllerId, control.label)
    }

private val GhostFill = Color(0xFF7A7F87)
private val GhostKnob = Color(0xFFA8ADB5)
private val GhostAccent = Color(0xFF2E9BFF)
private val PlayStationSymbols = setOf("△", "○", "×", "□")

/** Stick knob color per system (C-stick yellow, Circle Pad light...). */
private fun knobColor(
    controllerId: TouchControllerID,
    control: ApexControl,
    skinMode: String,
): Color =
    when {
        skinMode == TouchControllerSettingsManager.SKIN_GHOST -> GhostKnob
        skinMode == TouchControllerSettingsManager.SKIN_APEX -> Color(0xFF2A2A32)
        controllerId == TouchControllerID.GAMECUBE && control.label == "C-stick" ->
            Color(0xFFE9B93C)
        controllerId == TouchControllerID.NINTENDO_3DS && control.label == "Circle Pad" ->
            Color(0xFFC9CCD1)
        controllerId == TouchControllerID.N64 -> Color(0xFF8A8F98)
        controllerId == TouchControllerID.PSP -> Color(0xFF2A2A30)
        else -> Color(0xFF17171C)
    }

/**
 * Controls that render at all. Hidden controls render nothing in play AND
 * edit (no ghost, outline or placeholder); unhide via the edit menu list
 * or Show all. Menu always renders.
 */
fun apexVisibleControls(
    controls: List<ApexControl>,
    settings: TouchControllerSettingsManager.Settings,
): List<ApexControl> = controls.filter { !settings.apexHidden(it) }

private fun isFloatingStick(
    control: ApexControl,
    settings: TouchControllerSettingsManager.Settings,
): Boolean =
    when (control.motionSource) {
        ApexMotionSource.LEFT_STICK -> settings.floatingLeftStick
        ApexMotionSource.RIGHT_STICK -> settings.floatingRightStick
        else -> false
    }

/**
 * Apex Controller Engine renderer + touch handling for every system.
 * Individual black/red controls, no cluster discs. Play and edit use the
 * exact same geometry; edit mode drags controls instead of sending input.
 * Touches that miss every control are not consumed, so DS/3DS touchscreen
 * areas stay reachable.
 */
@Composable
fun ApexController(
    controllerId: TouchControllerID,
    settings: TouchControllerSettingsManager.Settings,
    editMode: Boolean,
    // True while the rail menu panel is open: the overlay must not
    // send game input, select edit controls, or keep a pressed visual
    // (Mike's Z stayed blue through menu frames because the pointer-up
    // landed on the panel and this canvas never saw it; the stale
    // pointer then also fought menu scroll drags).
    inputBlocked: Boolean = false,
    selectedControlId: String?,
    onSelectControl: (String?) -> Unit,
    onMoveControl: (ApexControl, Float, Float) -> Unit,
    onDragActiveChange: (Boolean) -> Unit,
    onEvents: (List<ApexEvent>) -> Unit,
    pressHaptics: Boolean,
    showSnapGrid: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val controls = remember(controllerId) { ApexSpecs.controls(controllerId) }
    val engine = remember(controllerId) { ApexInputEngine(controls) }
    engine.mirrorStickToDpad = settings.mirrorStickToDpad
    engine.allowDiagonals = settings.allowDiagonals
    engine.floatingLeftStick = settings.floatingLeftStick
    engine.floatingRightStick = settings.floatingRightStick
    engine.deadzone = settings.stickDeadzone
    engine.sensitivity = settings.stickSensitivity

    var tick by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val currentSettings by rememberUpdatedState(settings)
    val currentOnEvents by rememberUpdatedState(onEvents)
    val currentOnMove by rememberUpdatedState(onMoveControl)
    val currentOnSelect by rememberUpdatedState(onSelectControl)
    val currentOnDrag by rememberUpdatedState(onDragActiveChange)
    val currentHaptics by rememberUpdatedState(pressHaptics)

    // Entering edit mode, opening the menu panel, or leaving the
    // screen must never leave input stuck.
    LaunchedEffect(editMode, inputBlocked, controllerId) {
        val events = engine.releaseAll()
        if (events.isNotEmpty()) currentOnEvents(events)
        tick++
    }
    DisposableEffect(controllerId) {
        onDispose {
            val events = engine.releaseAll()
            if (events.isNotEmpty()) currentOnEvents(events)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val densityValue = density.density
        val widthDp = widthPx / densityValue
        val heightDp = heightPx / densityValue

        fun geometryFor(control: ApexControl): ApexGeometry {
            // Each side reads its own pad scale, so the Size slider on
            // Both/Left/Right resizes exactly those controls, live.
            // Center controls (select/start/menu) follow the left pad,
            // which Both also writes. All bounds math (fit-to-screen,
            // portrait anchor remap, pill extents, edge margin) lives
            // in ApexLayoutMath and is unit-tested at phone sizes.
            val sideScale =
                when {
                    control.anchorX < 0.35f ->
                        currentSettings.pad(TouchControllerSettingsManager.Side.LEFT).scale
                    control.anchorX > 0.65f ->
                        currentSettings.pad(TouchControllerSettingsManager.Side.RIGHT).scale
                    else -> currentSettings.scale
                }
            val offset = currentSettings.apexOffset(control)
            val bounds =
                ApexLayoutMath.bounds(
                    control = control,
                    widthDp = widthDp,
                    heightDp = heightDp,
                    padScale = sideScale,
                    controlScale = currentSettings.scaleFor(control.id),
                    offsetX = offset.first,
                    offsetY = offset.second,
                    style = ApexButtonStyle.fromSetting(currentSettings.buttonStyle),
                )
            return ApexGeometry(
                control = control,
                centerX = bounds.centerXDp * densityValue,
                centerY = bounds.centerYDp * densityValue,
                radiusPx = bounds.radiusDp * densityValue,
                halfWidthPx = bounds.halfWidthDp * densityValue,
                halfHeightPx = bounds.halfHeightDp * densityValue,
            )
        }

        // Cached: recomputing every control's bounds on each parent
        // recomposition (e.g. a rail tab tap) put overlay math +
        // full-canvas redraw between the tap and the tab paint.
        val geometries =
            remember(controls, widthDp, heightDp, settings) {
                controls.map { geometryFor(it) }
            }
        val currentGeometries by rememberUpdatedState(geometries)
        val hiddenIds =
            remember(controls, settings) {
                controls.filter { settings.apexHidden(it) }.map { it.id }.toSet()
            }
        val currentHidden by rememberUpdatedState(hiddenIds)

        // Rotation: a pointer-up can be lost across the resize, so
        // clear every pressed state when orientation flips -- no
        // stuck blue button after turning the phone.
        val isLandscapeNow = widthDp > heightDp
        LaunchedEffect(isLandscapeNow) {
            val events = engine.releaseAll()
            if (events.isNotEmpty()) currentOnEvents(events)
            tick++
        }

        // Label layouts measured once per label/size, not per frame:
        // measuring ~20 labels on every pointer tick was render-path
        // work between a press and its visual/input response.
        val labelCache = remember { mutableMapOf<String, TextLayoutResult>() }
        Canvas(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(controllerId, editMode, inputBlocked) {
                        if (inputBlocked) {
                            // Panel open: swallow nothing, send nothing.
                            // Menu touches belong to the menu alone.
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Main)
                                }
                            }
                        }
                        awaitPointerEventScope {
                            var editPointerId: Long? = null
                            var editControlId: String? = null
                            var editDownX = 0f
                            var editDownY = 0f
                            var editDragging = false
                            var lastX = 0f
                            var lastY = 0f
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                for (change in event.changes) {
                                    val pointerId = change.id.value
                                    val x = change.position.x
                                    val y = change.position.y
                                    if (editMode) {
                                        when {
                                            change.pressed && !change.previousPressed -> {
                                                // Hit the drawn shape: pill
                                                // extents for pills, disc
                                                // for the rest, nearest
                                                // normalized distance wins
                                                // where controls are close.
                                                val hit =
                                                    currentGeometries
                                                        .filter { it.control.id !in currentHidden }
                                                        .map { geometry ->
                                                            val nx =
                                                                (x - geometry.centerX) /
                                                                    (geometry.halfWidthPx * 1.25f)
                                                            val ny =
                                                                (y - geometry.centerY) /
                                                                    (geometry.halfHeightPx * 1.45f)
                                                            geometry to (nx * nx + ny * ny)
                                                        }.filter { it.second <= 1f }
                                                        .minByOrNull { it.second }
                                                        ?.first
                                                if (hit != null) {
                                                    editPointerId = pointerId
                                                    editControlId = hit.control.id
                                                    editDownX = x
                                                    editDownY = y
                                                    editDragging = false
                                                    lastX = x
                                                    lastY = y
                                                    // Select on tap; the
                                                    // menu/toolbar only
                                                    // hides once a real
                                                    // drag starts, so a
                                                    // tap to select does
                                                    // not blank the edit UI.
                                                    currentOnSelect(hit.control.id)
                                                    change.consume()
                                                }
                                            }
                                            change.pressed && change.positionChanged() -> {
                                                if (pointerId == editPointerId && editControlId != null) {
                                                    if (!editDragging &&
                                                        hypot(x - editDownX, y - editDownY) >
                                                        10f * densityValue
                                                    ) {
                                                        editDragging = true
                                                        currentOnDrag(true)
                                                    }
                                                    if (editDragging) {
                                                        val dx = (x - lastX) / widthPx
                                                        val dy = (y - lastY) / heightPx
                                                        if (dx != 0f || dy != 0f) {
                                                            currentOnMove(
                                                                controls.first {
                                                                    it.id == editControlId
                                                                },
                                                                dx,
                                                                dy,
                                                            )
                                                        }
                                                    }
                                                    lastX = x
                                                    lastY = y
                                                    change.consume()
                                                }
                                            }
                                            change.changedToUp() -> {
                                                if (pointerId == editPointerId) {
                                                    editPointerId = null
                                                    editControlId = null
                                                    if (editDragging) {
                                                        editDragging = false
                                                        currentOnDrag(false)
                                                    }
                                                    change.consume()
                                                }
                                            }
                                        }
                                    } else {
                                        val events =
                                            when {
                                                change.pressed && !change.previousPressed ->
                                                    engine.onDown(
                                                        pointerId,
                                                        x,
                                                        y,
                                                        currentGeometries,
                                                        currentHidden,
                                                        change.uptimeMillis,
                                                    )
                                                change.pressed && change.positionChanged() ->
                                                    engine.onMove(
                                                        pointerId,
                                                        x,
                                                        y,
                                                        currentGeometries,
                                                        currentHidden,
                                                    )
                                                change.changedToUp() ->
                                                    engine.onUp(pointerId, x, y, change.uptimeMillis)
                                                else -> emptyList()
                                            }
                                        if (events.isNotEmpty()) {
                                            if (currentHaptics &&
                                                events.any { it is ApexEvent.Button && it.pressed }
                                            ) {
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.LongPress,
                                                )
                                            }
                                            currentOnEvents(events)
                                            change.consume()
                                        } else if (engine.ownsPointer(pointerId) && change.pressed) {
                                            // Holding a control: keep its moves.
                                            // A second finger that missed every
                                            // control stays unconsumed so DS/3DS
                                            // touchscreen taps still land.
                                            change.consume()
                                        }
                                        tick++
                                    }
                                }
                            }
                        }
                    },
        ) {
            // Read tick so press/stick visuals redraw on every pointer event.
            @Suppress("UNUSED_EXPRESSION")
            tick
            // Snap-to-grid must show the grid it snaps to.
            if (editMode && showSnapGrid) {
                // Lines match the real snap step (0.025 of screen).
                val gridColor = Color.White.copy(alpha = 0.10f)
                var gridX = size.width * 0.025f
                while (gridX < size.width) {
                    drawLine(gridColor, Offset(gridX, 0f), Offset(gridX, size.height), 1f)
                    gridX += size.width * 0.025f
                }
                var gridY = size.height * 0.025f
                while (gridY < size.height) {
                    drawLine(gridColor, Offset(0f, gridY), Offset(size.width, gridY), 1f)
                    gridY += size.height * 0.025f
                }
            }
            val opacity = settings.opacity.coerceIn(0.25f, 1f)
            val buttonStyle = ApexButtonStyle.fromSetting(settings.buttonStyle)
            val pressed = engine.pressedControlIds()
            // Wells/crosses under buttons: a stick well drawn after
            // the face buttons painted over their lower edge and
            // read as cut off. Menu disc last, always on top.
            val drawOrder =
                geometries.sortedBy { geometry ->
                    when {
                        geometry.control.isMenu -> 3
                        geometry.control.kind == ApexControlKind.BUTTON -> 2
                        geometry.control.kind == ApexControlKind.DPAD -> 1
                        else -> 0
                    }
                }
            for (geometry in drawOrder) {
                val control = geometry.control
                if (settings.apexHidden(control)) continue
                if (editMode && control.id == selectedControlId) {
                    // Name tag above the selected control: the dragging
                    // finger covers the button itself, never its tag.
                    val tagY =
                        (geometry.centerY - geometry.halfHeightPx - 18f * densityValue)
                            .coerceAtLeast(14f * densityValue)
                    drawCircle(
                        color = EditSelectedFill.copy(alpha = 0.95f),
                        radius = geometry.radiusPx * 1.18f,
                        center = Offset(geometry.centerX, geometry.centerY),
                        alpha = 0.25f,
                    )
                    drawLabel(
                        labelCache,
                        textMeasurer = textMeasurer,
                        label = if (control.isMenu) "Menu" else control.label,
                        center = Offset(geometry.centerX, tagY),
                        radius = 22f * densityValue,
                        alpha = 1f,
                        color = EditSelectedFill,
                    )
                }
                val alpha = opacity
                val center = Offset(geometry.centerX, geometry.centerY)
                val radius = geometry.radiusPx * if (editMode && control.id == selectedControlId) 1.08f else 1f
                val isPressed = control.id in pressed
                val selected = editMode && control.id == selectedControlId
                val skinMode = settings.skin
                val ghost = skinMode == TouchControllerSettingsManager.SKIN_GHOST
                // Ghost body sits at ~0.52-0.58 alpha even if a saved
                // opacity is low; labels stay full alpha. Dark-on-black
                // near-invisible controls are the bug this fixes.
                val bodyAlpha =
                    when {
                        ghost -> maxOf(alpha, 0.9f) * 0.58f
                        // Mobile style floats translucent over the game;
                        // labels stay at full saved opacity below.
                        buttonStyle == ApexButtonStyle.MOBILE -> alpha * 0.82f
                        else -> alpha
                    }
                val labelAlpha = if (ghost) 1f else alpha
                val apexSkin = skinMode == TouchControllerSettingsManager.SKIN_APEX
                val edgeColor = if (apexSkin) ApexEdge else Color(0xFF050506)
                when (control.kind) {
                    ApexControlKind.BUTTON -> {
                        val skin = buttonSkin(controllerId, control, skinMode)
                        val fill =
                            when {
                                selected -> EditSelectedFill
                                isPressed -> if (ghost) GhostAccent else ApexRed
                                else -> skin.fill
                            }
                        if (ApexLayoutMath.isPill(control)) {
                            // Shoulder / system pill, wider than tall.
                            // Extents come from ApexLayoutMath so the
                            // drawn pill is exactly the tested bounds.
                            val selectedScale =
                                if (editMode && control.id == selectedControlId) 1.08f else 1f
                            val pillWidth = geometry.halfWidthPx * 2f * selectedScale
                            val pillHeight = geometry.halfHeightPx * 2f * selectedScale
                            // Shoulder/system pill form per style:
                            // retro chunky, arcade full-round,
                            // mobile soft, console current.
                            val pillCorner =
                                CornerRadius(
                                    pillHeight *
                                        when (buttonStyle) {
                                            ApexButtonStyle.RETRO -> 0.28f
                                            ApexButtonStyle.ARCADE -> 0.5f
                                            ApexButtonStyle.MOBILE -> 0.38f
                                            ApexButtonStyle.CONSOLE -> 0.5f
                                        },
                                )
                            drawRoundRect(
                                color =
                                    if (ghost) {
                                        fill.copy(alpha = bodyAlpha)
                                    } else {
                                        edgeColor.copy(alpha = bodyAlpha * 0.85f)
                                    },
                                topLeft =
                                    Offset(
                                        center.x - pillWidth / 2f,
                                        center.y - pillHeight / 2f,
                                    ),
                                size = Size(pillWidth, pillHeight),
                                cornerRadius = pillCorner,
                            )
                            drawRoundRect(
                                color = fill.copy(alpha = bodyAlpha),
                                topLeft =
                                    Offset(
                                        center.x - pillWidth / 2f + radius * 0.06f,
                                        center.y - pillHeight / 2f + radius * 0.06f,
                                    ),
                                size =
                                    Size(
                                        pillWidth - radius * 0.12f,
                                        pillHeight - radius * 0.12f,
                                    ),
                                cornerRadius = pillCorner,
                            )
                            if (buttonStyle == ApexButtonStyle.ARCADE && !isPressed) {
                                drawRoundRect(
                                    color = ApexWhite.copy(alpha = alpha * 0.20f),
                                    topLeft =
                                        Offset(
                                            center.x - pillWidth * 0.36f,
                                            center.y - pillHeight * 0.34f,
                                        ),
                                    size = Size(pillWidth * 0.72f, pillHeight * 0.26f),
                                    cornerRadius = CornerRadius(pillHeight * 0.13f),
                                )
                            }
                            drawLabel(
                                labelCache,
                                textMeasurer = textMeasurer,
                                label = control.label,
                                center = center,
                                radius =
                                    radius *
                                        when (buttonStyle) {
                                            ApexButtonStyle.RETRO -> 0.58f
                                            ApexButtonStyle.MOBILE -> 0.48f
                                            else -> 0.52f
                                        },
                                alpha = labelAlpha,
                                color = if (isPressed || selected) ApexWhite else skin.label,
                                maxWidthPx = pillWidth - 8f * densityValue,
                            )
                        } else {
                            // Face button form per style. Filled
                            // shapes only, so hiding leaves nothing
                            // behind; pressed/selected fill and the
                            // legend stay identical in every style.
                            val bezel =
                                if (ghost) {
                                    fill.copy(alpha = bodyAlpha)
                                } else {
                                    edgeColor.copy(alpha = bodyAlpha * 0.85f)
                                }
                            when (buttonStyle) {
                                ApexButtonStyle.MOBILE -> {
                                    // Soft rounded-square floating button.
                                    drawRoundRect(
                                        color = bezel,
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = Size(radius * 2f, radius * 2f),
                                        cornerRadius = CornerRadius(radius * 0.34f),
                                    )
                                    drawRoundRect(
                                        color = fill.copy(alpha = bodyAlpha),
                                        topLeft =
                                            Offset(
                                                center.x - radius * 0.90f,
                                                center.y - radius * 0.90f,
                                            ),
                                        size = Size(radius * 1.80f, radius * 1.80f),
                                        cornerRadius = CornerRadius(radius * 0.30f),
                                    )
                                }
                                ApexButtonStyle.RETRO -> {
                                    // Concave classic button: bezel, body,
                                    // darker dished center the legend sits in.
                                    drawCircle(color = bezel, radius = radius, center = center)
                                    drawCircle(
                                        color = fill.copy(alpha = bodyAlpha),
                                        radius = radius * 0.88f,
                                        center = center,
                                    )
                                    drawCircle(
                                        color =
                                            Color(0xFF050506)
                                                .copy(alpha = bodyAlpha * 0.38f),
                                        radius = radius * 0.64f,
                                        center = center,
                                    )
                                    drawCircle(
                                        color = fill.copy(alpha = bodyAlpha * 0.55f),
                                        radius = radius * 0.58f,
                                        center = center,
                                    )
                                }
                                ApexButtonStyle.ARCADE -> {
                                    // Convex arcade button: shade crescent
                                    // below, glossy highlight above.
                                    drawCircle(color = bezel, radius = radius, center = center)
                                    drawCircle(
                                        color =
                                            Color(0xFF050506)
                                                .copy(alpha = bodyAlpha * 0.45f),
                                        radius = radius * 0.90f,
                                        center = Offset(center.x, center.y + radius * 0.08f),
                                    )
                                    drawCircle(
                                        color = fill.copy(alpha = bodyAlpha),
                                        radius = radius * 0.90f,
                                        center = Offset(center.x, center.y - radius * 0.05f),
                                    )
                                    drawOval(
                                        color =
                                            ApexWhite.copy(
                                                alpha = alpha * if (ghost) 0.38f else 0.30f,
                                            ),
                                        topLeft =
                                            Offset(
                                                center.x - radius * 0.48f,
                                                center.y - radius * 0.72f,
                                            ),
                                        size = Size(radius * 0.96f, radius * 0.48f),
                                    )
                                }
                                ApexButtonStyle.CONSOLE -> {
                                    // Layered disc: dark bezel, body,
                                    // soft top highlight.
                                    drawCircle(color = bezel, radius = radius, center = center)
                                    drawCircle(
                                        color = fill.copy(alpha = bodyAlpha),
                                        radius = radius * 0.88f,
                                        center = center,
                                    )
                                    drawOval(
                                        color =
                                            ApexWhite.copy(
                                                alpha = alpha * if (ghost) 0.30f else 0.16f,
                                            ),
                                        topLeft =
                                            Offset(
                                                center.x - radius * 0.42f,
                                                center.y - radius * 0.62f,
                                            ),
                                        size = Size(radius * 0.84f, radius * 0.42f),
                                    )
                                }
                            }
                            drawLabel(
                                labelCache,
                                textMeasurer = textMeasurer,
                                label = if (control.isMenu) "≡" else control.label,
                                center = center,
                                radius = radius,
                                alpha = labelAlpha,
                                color = if (isPressed || selected) ApexWhite else skin.label,
                                maxWidthPx = radius * 1.55f,
                            )
                        }
                    }
                    ApexControlKind.DPAD -> {
                        // Four SEPARATED direction arms/buttons with
                        // clear gaps and a visible center deadzone,
                        // in every style. The old connected plus
                        // cross crowded the arrows at the center;
                        // Mike kept hitting two directions at once.
                        // Hit logic is unchanged angle-sector +
                        // hysteresis (ApexStickMath), so a diagonal
                        // still needs a deliberate corner press/slide.
                        val direction = engine.dpadDirection(control.id)
                        val isCButtons = control.label == "C buttons"
                        val armFill =
                            when {
                                selected -> EditSelectedFill
                                ghost -> GhostFill
                                isCButtons &&
                                    skinMode == TouchControllerSettingsManager.SKIN_CONSOLE ->
                                    Color(0xE6B8912A)
                                apexSkin -> Color(0xE62C2C34)
                                else -> Color(0xE61B1B20)
                            }
                        val activeFill = if (ghost) GhostAccent else ApexRed
                        val dpadGeometry =
                            ApexLayoutMath.dpadGeometry(radius / densityValue, buttonStyle)
                        val armDistance = dpadGeometry.armCenterDistanceDp * densityValue
                        val armHalfWidth = dpadGeometry.armWidthDp / 2f * densityValue
                        val armHalfLength = dpadGeometry.armLengthDp / 2f * densityValue
                        // Visible center deadzone: touches inside it
                        // are neutral (0.22 of radius in the engine).
                        drawCircle(
                            color = Color(0xFF050506).copy(alpha = bodyAlpha * 0.35f),
                            radius = dpadGeometry.deadzoneRadiusDp * densityValue,
                            center = center,
                        )
                        val arrows =
                            listOf(
                                Triple("▲", 0f, -1f),
                                Triple("▼", 0f, 1f),
                                Triple("◀", -1f, 0f),
                                Triple("▶", 1f, 0f),
                            )
                        for ((arrow, dx, dy) in arrows) {
                            val active =
                                (dx != 0f && direction.first == dx) ||
                                    (dy != 0f && direction.second == dy)
                            val armCenter =
                                Offset(
                                    center.x + dx * armDistance,
                                    center.y + dy * armDistance,
                                )
                            val fill = if (active) activeFill else armFill
                            when (buttonStyle) {
                                ApexButtonStyle.ARCADE -> {
                                    // Separate round arrow buttons in a
                                    // diamond, wide gaps, convex gloss.
                                    drawCircle(
                                        color =
                                            if (ghost) {
                                                fill.copy(alpha = bodyAlpha)
                                            } else {
                                                edgeColor.copy(alpha = bodyAlpha * 0.85f)
                                            },
                                        radius = armHalfWidth,
                                        center = armCenter,
                                    )
                                    drawCircle(
                                        color = fill.copy(alpha = bodyAlpha),
                                        radius = armHalfWidth * 0.88f,
                                        center = armCenter,
                                    )
                                    if (!active) {
                                        drawOval(
                                            color =
                                                ApexWhite.copy(
                                                    alpha = alpha * if (ghost) 0.38f else 0.26f,
                                                ),
                                            topLeft =
                                                Offset(
                                                    armCenter.x - armHalfWidth * 0.48f,
                                                    armCenter.y - armHalfWidth * 0.72f,
                                                ),
                                            size =
                                                Size(
                                                    armHalfWidth * 0.96f,
                                                    armHalfWidth * 0.48f,
                                                ),
                                        )
                                    }
                                }
                                else -> {
                                    // Separated arm: retro chunky,
                                    // console rounded, mobile soft
                                    // chevron segment. Vertical arms
                                    // are tall, horizontal arms wide;
                                    // corners never touch the neighbor.
                                    val vertical = dx == 0f
                                    val armWidth =
                                        if (vertical) armHalfWidth * 2f else armHalfLength * 2f
                                    val armHeight =
                                        if (vertical) armHalfLength * 2f else armHalfWidth * 2f
                                    val corner =
                                        CornerRadius(
                                            armHalfWidth *
                                                when (buttonStyle) {
                                                    ApexButtonStyle.RETRO -> 0.35f
                                                    ApexButtonStyle.MOBILE -> 0.95f
                                                    else -> 0.55f
                                                },
                                        )
                                    drawRoundRect(
                                        color =
                                            if (ghost) {
                                                fill.copy(alpha = bodyAlpha)
                                            } else {
                                                edgeColor.copy(alpha = bodyAlpha * 0.85f)
                                            },
                                        topLeft =
                                            Offset(
                                                armCenter.x - armWidth / 2f,
                                                armCenter.y - armHeight / 2f,
                                            ),
                                        size = Size(armWidth, armHeight),
                                        cornerRadius = corner,
                                    )
                                    val inset = radius * 0.045f
                                    drawRoundRect(
                                        color = fill.copy(alpha = bodyAlpha),
                                        topLeft =
                                            Offset(
                                                armCenter.x - armWidth / 2f + inset,
                                                armCenter.y - armHeight / 2f + inset,
                                            ),
                                        size =
                                            Size(
                                                armWidth - inset * 2f,
                                                armHeight - inset * 2f,
                                            ),
                                        cornerRadius = corner,
                                    )
                                    if (buttonStyle == ApexButtonStyle.RETRO && !active) {
                                        // Dished retro arm center.
                                        drawCircle(
                                            color =
                                                Color(0xFF050506)
                                                    .copy(alpha = bodyAlpha * 0.30f),
                                            radius = armHalfWidth * 0.62f,
                                            center = armCenter,
                                        )
                                    }
                                }
                            }
                            drawLabel(
                                labelCache,
                                textMeasurer = textMeasurer,
                                label = arrow,
                                center = armCenter,
                                radius = armHalfWidth * 1.45f,
                                alpha = labelAlpha,
                                color =
                                    when {
                                        active -> ApexWhite
                                        isCButtons &&
                                            skinMode ==
                                            TouchControllerSettingsManager.SKIN_CONSOLE ->
                                            Color(0xFF1B1B20)
                                        else -> ApexWhite
                                    },
                            )
                        }
                    }
                    ApexControlKind.STICK -> {
                        // Floating pop-up style: stick appears where the
                        // thumb touches, invisible until then. Edit mode
                        // always shows it so it can be moved/hidden.
                        if (isFloatingStick(control, settings) && !editMode && !isPressed) continue
                        val base = engine.stickBase(control.id)
                        val baseCenter =
                            if (base != null && isFloatingStick(control, settings)) {
                                Offset(base.first, base.second)
                            } else {
                                center
                            }
                        val vector = engine.stickVector(control.id) ?: (0f to 0f)
                        // Stick well: layered filled discs + cardinal
                        // ticks, textured knob with grip dots.
                        drawCircle(
                            color =
                                (if (ghost) GhostFill else ApexBlack)
                                    .copy(alpha = bodyAlpha * if (ghost) 0.75f else 0.55f),
                            radius = radius,
                            center = baseCenter,
                        )
                        drawCircle(
                            color =
                                (if (ghost) GhostFill else Color(0xFF1C1C22))
                                    .copy(alpha = bodyAlpha * 0.85f),
                            radius = radius * 0.78f,
                            center = baseCenter,
                        )
                        for (tickIndex in 0 until if (buttonStyle == ApexButtonStyle.MOBILE) 0 else 4) {
                            val angle = tickIndex * (Math.PI / 2).toFloat()
                            drawCircle(
                                color =
                                    if (apexSkin) {
                                        ApexRed.copy(alpha = alpha * 0.65f)
                                    } else {
                                        ApexWhite.copy(
                                            alpha = if (ghost) 0.55f else alpha * 0.35f,
                                        )
                                    },
                                radius = radius * 0.045f,
                                center =
                                    Offset(
                                        baseCenter.x + cos(angle) * radius * 0.88f,
                                        baseCenter.y + sin(angle) * radius * 0.88f,
                                    ),
                            )
                        }
                        val knob =
                            Offset(
                                baseCenter.x + vector.first * radius * 0.55f,
                                baseCenter.y + vector.second * radius * 0.55f,
                            )
                        // Knob form per style: arcade ball-top on a
                        // shaft, retro chunky grip knob, mobile
                        // small clean knob, console current.
                        val knobRadius =
                            radius *
                                when (buttonStyle) {
                                    ApexButtonStyle.ARCADE -> 0.52f
                                    ApexButtonStyle.RETRO -> 0.47f
                                    ApexButtonStyle.MOBILE -> 0.40f
                                    ApexButtonStyle.CONSOLE -> 0.43f
                                }
                        if (buttonStyle == ApexButtonStyle.ARCADE) {
                            drawLine(
                                color = Color(0xFF8A8F98).copy(alpha = bodyAlpha),
                                start = baseCenter,
                                end = knob,
                                strokeWidth = radius * 0.14f,
                            )
                        }
                        val knobFill =
                            if (selected) {
                                EditSelectedFill
                            } else if (isPressed) {
                                if (ghost) GhostAccent else ApexRed
                            } else {
                                knobColor(controllerId, control, skinMode)
                            }
                        drawCircle(
                            color =
                                (if (ghost) knobFill else edgeColor)
                                    .copy(alpha = bodyAlpha * 0.9f),
                            radius = knobRadius * 1.12f,
                            center = knob,
                        )
                        drawCircle(
                            color = knobFill.copy(alpha = bodyAlpha),
                            radius = knobRadius,
                            center = knob,
                        )
                        // Grip dots: retro/console texture only;
                        // arcade ball and mobile knob stay smooth.
                        for (
                        dotIndex in
                        0 until
                            if (
                                buttonStyle == ApexButtonStyle.ARCADE ||
                                buttonStyle == ApexButtonStyle.MOBILE
                            ) {
                                0
                            } else {
                                8
                            }
                        ) {
                            val angle = dotIndex * (Math.PI / 4).toFloat()
                            drawCircle(
                                color = ApexWhite.copy(alpha = if (ghost) 0.40f else alpha * 0.22f),
                                radius = radius * 0.04f,
                                center =
                                    Offset(
                                        knob.x + cos(angle) * knobRadius * 0.79f,
                                        knob.y + sin(angle) * knobRadius * 0.79f,
                                    ),
                            )
                        }
                        drawOval(
                            color =
                                ApexWhite.copy(
                                    alpha =
                                        alpha *
                                            when {
                                                ghost -> 0.30f
                                                buttonStyle == ApexButtonStyle.ARCADE -> 0.34f
                                                buttonStyle == ApexButtonStyle.MOBILE -> 0.12f
                                                else -> 0.18f
                                            },
                                ),
                            topLeft =
                                Offset(
                                    knob.x - knobRadius * 0.56f,
                                    knob.y - knobRadius * 0.79f,
                                ),
                            size = Size(knobRadius * 1.12f, knobRadius * 0.60f),
                        )
                        if (!isPressed &&
                            skinMode == TouchControllerSettingsManager.SKIN_CONSOLE &&
                            (
                                controllerId == TouchControllerID.PSX_DUALSHOCK ||
                                    controllerId == TouchControllerID.PS2_DUALSHOCK
                            )
                        ) {
                            // Restrained red center dot on DualShock knobs.
                            drawCircle(
                                color = ApexRed.copy(alpha = alpha * 0.9f),
                                radius = radius * 0.07f,
                                center = knob,
                            )
                        }
                        // Short knob label inside the stick (C / L / R):
                        // below-stick labels clipped at the screen foot
                        // and read as the wrong button.
                        val knobLabel =
                            when {
                                "C-stick" in control.label -> "C"
                                control.label.startsWith("Left") -> "L"
                                control.label.startsWith("Right") -> "R"
                                else -> ""
                            }
                        if (knobLabel.isNotEmpty()) {
                            drawLabel(
                                labelCache,
                                textMeasurer = textMeasurer,
                                label = knobLabel,
                                center = knob,
                                radius = radius * 0.34f,
                                alpha = labelAlpha,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabel(
    cache: MutableMap<String, TextLayoutResult>,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    label: String,
    center: Offset,
    radius: Float,
    alpha: Float,
    color: Color = ApexWhite,
    maxWidthPx: Float = Float.MAX_VALUE,
) {
    if (label.isBlank()) return
    // Shrink long legends (SELECT, L soft, OPTION) to fit their pill
    // instead of spilling past its edges at enlarged font scales.
    val byWidth =
        if (maxWidthPx.isFinite()) {
            (maxWidthPx / density) / (label.length * 0.60f)
        } else {
            Float.MAX_VALUE
        }
    val fontSize = minOf(radius * 0.62f / density, byWidth).coerceIn(7f, 26f)
    val layout =
        cache.getOrPut("$label|$fontSize") {
            textMeasurer.measure(
                text = label,
                style =
                    TextStyle(
                        fontSize = fontSize.sp,
                        fontWeight = FontWeight.Bold,
                    ),
            )
        }
    drawText(
        textLayoutResult = layout,
        color = color.copy(alpha = alpha),
        topLeft =
            Offset(
                center.x - layout.size.width / 2f,
                center.y - layout.size.height / 2f,
            ),
    )
}
