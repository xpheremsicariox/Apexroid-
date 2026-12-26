package com.pheremsicario.apexrgs.touchinput.apex

import android.view.KeyEvent
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerID

/**
 * Apex Controller Engine spec table.
 *
 * One entry per visible touch control for every system in ApexRGS. Every
 * control carries the real input it sends (an Android gamepad key code the
 * libretro layer maps to RetroPad, or a motion source for D-pad/sticks), so
 * a visible control can never be decorative. Guarded by
 * ApexControllerEngineTest: duplicate ids, unmapped controls, and missing
 * canonical controls fail the build.
 *
 * Anchors are fractions of the screen (landscape). Portrait remaps the Y
 * anchor into the bottom half in the renderer. [offsetXDp]/[offsetYDp] are
 * fixed dp offsets from the anchor (face-button diamonds, button rows).
 * [legacyId] is the pre-Apex edit id (PR #35-#37 layouts) so saved per-game
 * offsets/hidden state migrate instead of resetting.
 */
enum class ApexControlKind {
    BUTTON,
    DPAD,
    STICK,
}

data class ApexControl(
    val id: String,
    val label: String,
    val kind: ApexControlKind,
    val keyCode: Int? = null,
    val motionSource: Int? = null,
    val anchorX: Float,
    val anchorY: Float,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val sizeDp: Float = 56f,
    val legacyId: String? = null,
    /** Key sent when a stick is tapped in its center (L3/R3), if any. */
    val stickPressKey: Int? = null,
    val isMenu: Boolean = false,
) {
    val isMapped: Boolean
        get() =
            when (kind) {
                ApexControlKind.BUTTON -> keyCode != null
                ApexControlKind.DPAD, ApexControlKind.STICK -> motionSource != null
            }
}

/** Motion sources understood by the game view model. Values match the old layouts. */
object ApexMotionSource {
    const val DPAD = 0
    const val LEFT_STICK = 1
    const val RIGHT_STICK = 2
    const val DPAD_AND_LEFT_STICK = 3
    const val RIGHT_DPAD = 4
}

sealed interface ApexEvent {
    data class Button(
        val keyCode: Int,
        val pressed: Boolean,
    ) : ApexEvent

    /** x: -1 left .. 1 right, y: -1 up .. 1 down (screen space). */
    data class Direction(
        val source: Int,
        val x: Float,
        val y: Float,
    ) : ApexEvent
}

object ApexSpecs {
    fun controls(id: TouchControllerID): List<ApexControl> =
        when (id) {
            TouchControllerID.GB -> twoButton()
            TouchControllerID.NES -> twoButton()
            TouchControllerID.GBA -> twoButton(shoulders = true)
            TouchControllerID.SNES -> diamond("A", "B", "X", "Y", shoulders = true)
            TouchControllerID.DESMUME ->
                ds(
                    micKey = KeyEvent.KEYCODE_BUTTON_THUMBL,
                    lidKey = KeyEvent.KEYCODE_BUTTON_L2,
                )
            TouchControllerID.MELONDS ->
                ds(
                    micKey = KeyEvent.KEYCODE_BUTTON_L2,
                    lidKey = KeyEvent.KEYCODE_BUTTON_THUMBL,
                )
            TouchControllerID.PSX -> playStation(dualShock = false)
            TouchControllerID.PSX_DUALSHOCK, TouchControllerID.PS2_DUALSHOCK -> playStation(dualShock = true)
            TouchControllerID.PSP -> psp()
            TouchControllerID.N64 -> n64()
            TouchControllerID.GAMECUBE -> gameCube()
            TouchControllerID.DREAMCAST -> dreamcast()
            TouchControllerID.NINTENDO_3DS -> nintendo3ds()
            TouchControllerID.GENESIS_3 -> genesis(six = false)
            TouchControllerID.GENESIS_6 -> genesis(six = true)
            TouchControllerID.SMS -> sms(startLabel = "PAUSE")
            TouchControllerID.GG -> sms(startLabel = "START")
            TouchControllerID.ATARI2600 -> atari2600()
            TouchControllerID.ATARI7800 -> atari7800()
            TouchControllerID.ARCADE_4 -> arcade(six = false)
            TouchControllerID.ARCADE_6 -> arcade(six = true)
            TouchControllerID.LYNX -> lynx()
            TouchControllerID.PCE -> pce()
            TouchControllerID.NGP -> ngp()
            TouchControllerID.DOS -> dos()
            TouchControllerID.WS_LANDSCAPE -> wonderSwanLandscape()
            TouchControllerID.WS_PORTRAIT -> wonderSwanPortrait()
        }

    /** Systems where the left stick can mirror the D-pad for older games. */
    fun supportsStickDpadMirror(id: TouchControllerID): Boolean {
        val controls = controls(id)
        return controls.any { it.kind == ApexControlKind.DPAD && it.motionSource == ApexMotionSource.DPAD } &&
            controls.any { it.kind == ApexControlKind.STICK && it.motionSource == ApexMotionSource.LEFT_STICK }
    }

    // -- builders -----------------------------------------------------------

    private fun btn(
        slug: String,
        label: String,
        keyCode: Int,
        x: Float,
        y: Float,
        size: Float = 56f,
        dx: Float = 0f,
        dy: Float = 0f,
        legacy: Boolean = true,
    ) = ApexControl(
        id = "apex:btn:$slug",
        label = label,
        kind = ApexControlKind.BUTTON,
        keyCode = keyCode,
        anchorX = x,
        anchorY = y,
        offsetXDp = dx,
        offsetYDp = dy,
        sizeDp = size,
        legacyId = if (legacy) "key:$keyCode" else null,
    )

    private fun dpad(
        x: Float = 0.11f,
        y: Float = 0.70f,
        size: Float = 128f,
        source: Int = ApexMotionSource.DPAD,
        slug: String = "dpad",
        label: String = "D-pad",
        legacyId: String? = "cross:dpad",
    ) = ApexControl(
        id = "apex:$slug",
        label = label,
        kind = ApexControlKind.DPAD,
        motionSource = source,
        anchorX = x,
        anchorY = y,
        sizeDp = size,
        legacyId = legacyId,
    )

    private fun stick(
        slug: String,
        label: String,
        source: Int,
        x: Float,
        y: Float,
        size: Float = 118f,
        pressKey: Int? = null,
    ) = ApexControl(
        id = "apex:stick:$slug",
        label = label,
        kind = ApexControlKind.STICK,
        motionSource = source,
        anchorX = x,
        anchorY = y,
        sizeDp = size,
        legacyId = if (source == ApexMotionSource.LEFT_STICK) "stick:left" else "stick:right",
        stickPressKey = pressKey,
    )

    // Small 44dp button top-right of center: out of the game title
    // in the middle, clear of the R shoulder stack (x~0.92) and the
    // ZR/R2 side-by-side pills (left edge ~0.79), the FPS OSD
    // (top-left by default), and the face diamond.
    private fun menu(
        x: Float = 0.75f,
        y: Float = 0.085f,
    ) = ApexControl(
        id = "apex:btn:menu",
        label = "Menu",
        kind = ApexControlKind.BUTTON,
        keyCode = KeyEvent.KEYCODE_BUTTON_MODE,
        anchorX = x,
        anchorY = y,
        sizeDp = 44f,
        legacyId = "key:${KeyEvent.KEYCODE_BUTTON_MODE}",
        isMenu = true,
    )

    private fun selectStart(
        selectLabel: String = "SELECT",
        startLabel: String = "START",
        selectX: Float = 0.40f,
        startX: Float = 0.60f,
    ) = listOf(
        btn("select", selectLabel, KeyEvent.KEYCODE_BUTTON_SELECT, selectX, 0.93f, size = 46f),
        btn("start", startLabel, KeyEvent.KEYCODE_BUTTON_START, startX, 0.93f, size = 46f),
    )

    private fun shoulders(
        leftLabel: String = "L",
        rightLabel: String = "R",
        leftKey: Int = KeyEvent.KEYCODE_BUTTON_L1,
        rightKey: Int = KeyEvent.KEYCODE_BUTTON_R1,
    ) = listOf(
        btn("l", leftLabel, leftKey, 0.07f, 0.13f, size = 54f),
        btn("r", rightLabel, rightKey, 0.93f, 0.13f, size = 54f),
    )

    /**
     * Face diamond. Key mapping matches the RetroPad layout every core here
     * already expects: right=A, bottom=B, left=Y, top=X; labels are the
     * console's own names for those positions.
     */
    private fun faceDiamond(
        right: String,
        bottom: String,
        top: String,
        left: String,
        centerX: Float = 0.875f,
        centerY: Float = 0.68f,
        spacingDp: Float = 60f,
        size: Float = 56f,
        slugPrefix: String = "face",
    ) = listOf(
        btn("$slugPrefix-right", right, KeyEvent.KEYCODE_BUTTON_A, centerX, centerY, size, dx = spacingDp),
        btn("$slugPrefix-bottom", bottom, KeyEvent.KEYCODE_BUTTON_B, centerX, centerY, size, dy = spacingDp),
        btn("$slugPrefix-top", top, KeyEvent.KEYCODE_BUTTON_X, centerX, centerY, size, dy = -spacingDp),
        btn("$slugPrefix-left", left, KeyEvent.KEYCODE_BUTTON_Y, centerX, centerY, size, dx = -spacingDp),
    )

    private fun twoButton(shoulders: Boolean = false): List<ApexControl> =
        buildList {
            add(dpad())
            add(btn("a", "A", KeyEvent.KEYCODE_BUTTON_A, 0.915f, 0.66f, size = 60f))
            add(btn("b", "B", KeyEvent.KEYCODE_BUTTON_B, 0.815f, 0.78f, size = 60f))
            if (shoulders) addAll(shoulders())
            addAll(selectStart())
            add(menu())
        }

    private fun diamond(
        right: String,
        bottom: String,
        top: String,
        left: String,
        shoulders: Boolean,
    ): List<ApexControl> =
        buildList {
            add(dpad())
            addAll(faceDiamond(right, bottom, top, left))
            if (shoulders) addAll(shoulders())
            addAll(selectStart())
            add(menu())
        }

    private fun ds(
        micKey: Int,
        lidKey: Int,
    ): List<ApexControl> =
        buildList {
            add(dpad())
            addAll(faceDiamond("A", "B", "X", "Y", centerY = 0.66f, spacingDp = 56f, size = 54f))
            addAll(shoulders())
            add(btn("mic", "MIC", micKey, 0.07f, 0.30f, size = 46f))
            add(btn("lid", "LID", lidKey, 0.07f, 0.44f, size = 46f))
            addAll(selectStart())
            add(menu())
        }

    /**
     * PlayStation layout matching the reference setup: stacked shoulder
     * pills (L2 above wider L1, R2 above wider R1), D-pad left-middle,
     * face diamond right-middle, sticks lower corners, L3/SELECT/START/R3
     * pills bottom-center, menu pill top-right of center. Control ids are
     * unchanged, so saved per-game offsets/hidden state still apply on
     * top of the new anchors; only the default positions moved.
     */
    private fun playStation(dualShock: Boolean): List<ApexControl> =
        buildList {
            if (dualShock) {
                add(dpad(x = 0.095f, y = 0.50f, size = 112f))
                add(
                    stick(
                        "left",
                        "Left stick",
                        ApexMotionSource.LEFT_STICK,
                        0.105f,
                        0.85f,
                        size = 108f,
                        pressKey = KeyEvent.KEYCODE_BUTTON_THUMBL,
                    ),
                )
                add(
                    stick(
                        "right",
                        "Right stick",
                        ApexMotionSource.RIGHT_STICK,
                        0.895f,
                        0.85f,
                        size = 108f,
                        pressKey = KeyEvent.KEYCODE_BUTTON_THUMBR,
                    ),
                )
                addAll(
                    faceDiamond(
                        "○",
                        "×",
                        "△",
                        "□",
                        centerX = 0.875f,
                        // 0.51, not 0.49: arcade spacing/button scale
                        // pushed the top symbol into the R1 pill.
                        centerY = 0.51f,
                        spacingDp = 56f,
                        size = 54f,
                    ),
                )
                // Visible L3/R3 pills; stick center-tap sends the same keys.
                add(
                    btn(
                        "l3",
                        "L3",
                        KeyEvent.KEYCODE_BUTTON_THUMBL,
                        0.375f,
                        0.93f,
                        size = 42f,
                        legacy = false,
                    ),
                )
                add(
                    btn(
                        "r3",
                        "R3",
                        KeyEvent.KEYCODE_BUTTON_THUMBR,
                        0.625f,
                        0.93f,
                        size = 42f,
                        legacy = false,
                    ),
                )
            } else {
                add(dpad(x = 0.09f, y = 0.62f, size = 124f))
                addAll(faceDiamond("○", "×", "△", "□", centerX = 0.875f, centerY = 0.60f, spacingDp = 56f, size = 54f))
            }
            add(btn("l2", "L2", KeyEvent.KEYCODE_BUTTON_L2, 0.07f, 0.10f, size = 50f))
            add(btn("l1", "L1", KeyEvent.KEYCODE_BUTTON_L1, 0.08f, 0.205f, size = 58f))
            add(btn("r2", "R2", KeyEvent.KEYCODE_BUTTON_R2, 0.93f, 0.10f, size = 50f))
            add(btn("r1", "R1", KeyEvent.KEYCODE_BUTTON_R1, 0.92f, 0.205f, size = 58f))
            addAll(selectStart(selectX = 0.455f, startX = 0.545f))
            add(menu())
        }

    private fun psp(): List<ApexControl> =
        buildList {
            add(dpad(y = 0.51f, size = 112f))
            add(stick("nub", "Analog nub", ApexMotionSource.LEFT_STICK, 0.11f, 0.85f, size = 108f))
            addAll(faceDiamond("○", "×", "△", "□", centerY = 0.66f, spacingDp = 56f, size = 54f))
            addAll(shoulders())
            addAll(selectStart())
            add(menu())
        }

    private fun n64(): List<ApexControl> =
        buildList {
            add(stick("analog", "Analog stick", ApexMotionSource.LEFT_STICK, 0.11f, 0.75f, size = 120f))
            add(dpad(y = 0.40f, size = 112f))
            add(
                dpad(
                    x = 0.885f,
                    y = 0.36f,
                    size = 108f,
                    source = ApexMotionSource.RIGHT_DPAD,
                    slug = "cbuttons",
                    label = "C buttons",
                    legacyId = "cross:cbuttons",
                ),
            )
            add(btn("a", "A", KeyEvent.KEYCODE_BUTTON_B, 0.915f, 0.80f, size = 62f))
            add(btn("b", "B", KeyEvent.KEYCODE_BUTTON_Y, 0.815f, 0.67f, size = 56f))
            add(btn("z-right", "Z", KeyEvent.KEYCODE_BUTTON_L2, 0.935f, 0.62f, size = 52f))
            add(btn("z-left", "Z", KeyEvent.KEYCODE_BUTTON_L2, 0.17f, 0.13f, size = 54f, legacy = false))
            addAll(shoulders())
            add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun gameCube(): List<ApexControl> =
        buildList {
            add(stick("control", "Control stick", ApexMotionSource.LEFT_STICK, 0.11f, 0.76f, size = 108f))
            add(dpad(y = 0.43f, size = 108f))
            addAll(
                faceDiamond(
                    "A",
                    "B",
                    "X",
                    "Y",
                    centerX = 0.875f,
                    centerY = 0.49f,
                    spacingDp = 50f,
                    size = 46f,
                ),
            )
            add(stick("c", "C-stick", ApexMotionSource.RIGHT_STICK, 0.875f, 0.84f, size = 104f))
            // Stacked trigger pills like the PlayStation shoulders:
            // soft (analog) pill above the full-click pill, labels fit.
            add(btn("l-half", "L soft", KeyEvent.KEYCODE_BUTTON_THUMBL, 0.07f, 0.09f, size = 50f))
            add(btn("l", "L", KeyEvent.KEYCODE_BUTTON_L2, 0.08f, 0.20f, size = 58f))
            add(btn("r-half", "R soft", KeyEvent.KEYCODE_BUTTON_THUMBR, 0.93f, 0.09f, size = 50f))
            add(btn("r", "R", KeyEvent.KEYCODE_BUTTON_R2, 0.92f, 0.20f, size = 58f))
            // Z sits left of the face diamond, clear of X (top button).
            add(btn("z", "Z", KeyEvent.KEYCODE_BUTTON_R1, 0.80f, 0.28f, size = 46f))
            add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.50f, 0.93f, size = 50f))
            add(menu())
        }

    /**
     * Dreamcast pad: analog stick top-left, separated D-pad below
     * it, A/B/X/Y diamond right (bottom A, right B, top Y, left X;
     * Flycast RetroPad mapping DC A=B, B=A, X=Y, Y=X), analog L/R
     * trigger pills top corners sending full digital pulls
     * (reicast_digital_triggers), START bottom-center. No Select,
     * no second stick, no C buttons -- the real pad has none.
     */
    private fun dreamcast(): List<ApexControl> =
        buildList {
            add(stick("analog", "Analog stick", ApexMotionSource.LEFT_STICK, 0.11f, 0.42f, size = 112f))
            add(dpad(y = 0.76f, size = 112f))
            addAll(
                faceDiamond(
                    "B",
                    "A",
                    "Y",
                    "X",
                    centerX = 0.875f,
                    centerY = 0.55f,
                    spacingDp = 58f,
                    size = 56f,
                ),
            )
            add(btn("l", "L", KeyEvent.KEYCODE_BUTTON_L2, 0.07f, 0.13f, size = 56f))
            add(btn("r", "R", KeyEvent.KEYCODE_BUTTON_R2, 0.93f, 0.13f, size = 56f))
            add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.50f, 0.93f, size = 50f))
            add(menu())
        }

    private fun nintendo3ds(): List<ApexControl> =
        buildList {
            add(stick("circle", "Circle Pad", ApexMotionSource.LEFT_STICK, 0.11f, 0.72f, size = 112f))
            add(dpad(y = 0.38f, size = 108f))
            addAll(faceDiamond("A", "B", "X", "Y", centerY = 0.52f, spacingDp = 56f, size = 54f))
            add(stick("c", "C-stick", ApexMotionSource.RIGHT_STICK, 0.885f, 0.86f, size = 88f))
            add(btn("l", "L", KeyEvent.KEYCODE_BUTTON_L1, 0.06f, 0.13f, size = 54f))
            add(btn("zl", "ZL", KeyEvent.KEYCODE_BUTTON_L2, 0.165f, 0.13f, size = 54f))
            add(btn("r", "R", KeyEvent.KEYCODE_BUTTON_R1, 0.94f, 0.13f, size = 54f))
            add(btn("zr", "ZR", KeyEvent.KEYCODE_BUTTON_R2, 0.835f, 0.13f, size = 54f))
            add(btn("home", "HOME", KeyEvent.KEYCODE_BUTTON_THUMBL, 0.50f, 0.93f, size = 46f))
            add(btn("select", "SELECT", KeyEvent.KEYCODE_BUTTON_SELECT, 0.36f, 0.93f, size = 46f))
            add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.64f, 0.93f, size = 46f))
            add(menu())
        }

    private fun genesis(six: Boolean): List<ApexControl> =
        buildList {
            add(dpad())
            if (six) {
                val cx = 0.865f
                val cy = 0.70f
                add(btn("x", "X", KeyEvent.KEYCODE_BUTTON_L1, cx, cy, 54f, dx = -62f, dy = -34f))
                add(btn("y", "Y", KeyEvent.KEYCODE_BUTTON_X, cx, cy, 54f, dy = -34f))
                add(btn("z", "Z", KeyEvent.KEYCODE_BUTTON_R1, cx, cy, 54f, dx = 62f, dy = -34f))
                add(btn("a", "A", KeyEvent.KEYCODE_BUTTON_Y, cx, cy, 54f, dx = -62f, dy = 34f))
                add(btn("b", "B", KeyEvent.KEYCODE_BUTTON_B, cx, cy, 54f, dy = 34f))
                add(btn("c", "C", KeyEvent.KEYCODE_BUTTON_A, cx, cy, 54f, dx = 62f, dy = 34f))
                add(btn("mode", "MODE", KeyEvent.KEYCODE_BUTTON_SELECT, 0.40f, 0.93f, size = 46f))
                add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            } else {
                add(btn("a", "A", KeyEvent.KEYCODE_BUTTON_Y, 0.75f, 0.81f, size = 54f))
                add(btn("b", "B", KeyEvent.KEYCODE_BUTTON_B, 0.845f, 0.72f, size = 54f))
                add(btn("c", "C", KeyEvent.KEYCODE_BUTTON_A, 0.93f, 0.63f, size = 54f))
                add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            }
            add(menu())
        }

    private fun sms(startLabel: String): List<ApexControl> =
        buildList {
            add(dpad())
            add(btn("2", "2", KeyEvent.KEYCODE_BUTTON_A, 0.915f, 0.66f, size = 60f))
            add(btn("1", "1", KeyEvent.KEYCODE_BUTTON_B, 0.815f, 0.78f, size = 60f))
            add(btn("start", startLabel, KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun atari2600(): List<ApexControl> =
        buildList {
            add(dpad(label = "Joystick"))
            add(btn("fire", "FIRE", KeyEvent.KEYCODE_BUTTON_B, 0.90f, 0.72f, size = 68f))
            add(btn("diff-a", "DIFF A", KeyEvent.KEYCODE_BUTTON_L1, 0.07f, 0.13f, size = 50f))
            add(btn("diff-b", "DIFF B", KeyEvent.KEYCODE_BUTTON_L2, 0.18f, 0.13f, size = 50f))
            add(btn("select", "SELECT", KeyEvent.KEYCODE_BUTTON_SELECT, 0.40f, 0.93f, size = 46f))
            add(btn("reset", "RESET", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun atari7800(): List<ApexControl> =
        buildList {
            add(dpad(label = "Joystick"))
            add(btn("2", "2", KeyEvent.KEYCODE_BUTTON_A, 0.915f, 0.66f, size = 60f))
            add(btn("1", "1", KeyEvent.KEYCODE_BUTTON_B, 0.815f, 0.78f, size = 60f))
            add(btn("select", "SELECT", KeyEvent.KEYCODE_BUTTON_SELECT, 0.40f, 0.93f, size = 46f))
            add(btn("pause", "PAUSE", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun arcade(six: Boolean): List<ApexControl> =
        buildList {
            add(
                dpad(
                    source = ApexMotionSource.DPAD_AND_LEFT_STICK,
                    label = "Joystick",
                ),
            )
            if (six) {
                val cx = 0.865f
                val cy = 0.70f
                add(btn("1", "1", KeyEvent.KEYCODE_BUTTON_Y, cx, cy, 54f, dx = -62f, dy = -34f))
                add(btn("2", "2", KeyEvent.KEYCODE_BUTTON_X, cx, cy, 54f, dy = -34f))
                add(btn("3", "3", KeyEvent.KEYCODE_BUTTON_L1, cx, cy, 54f, dx = 62f, dy = -34f))
                add(btn("4", "4", KeyEvent.KEYCODE_BUTTON_B, cx, cy, 54f, dx = -62f, dy = 34f))
                add(btn("5", "5", KeyEvent.KEYCODE_BUTTON_A, cx, cy, 54f, dy = 34f))
                add(btn("6", "6", KeyEvent.KEYCODE_BUTTON_R1, cx, cy, 54f, dx = 62f, dy = 34f))
            } else {
                addAll(faceDiamond("2", "1", "4", "3"))
            }
            add(btn("coin", "COIN", KeyEvent.KEYCODE_BUTTON_SELECT, 0.40f, 0.93f, size = 46f))
            add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun lynx(): List<ApexControl> =
        buildList {
            add(dpad())
            add(btn("a", "A", KeyEvent.KEYCODE_BUTTON_A, 0.915f, 0.66f, size = 60f))
            add(btn("b", "B", KeyEvent.KEYCODE_BUTTON_B, 0.815f, 0.78f, size = 60f))
            add(btn("option1", "OPT 1", KeyEvent.KEYCODE_BUTTON_L1, 0.07f, 0.13f, size = 50f))
            add(btn("option2", "OPT 2", KeyEvent.KEYCODE_BUTTON_R1, 0.93f, 0.13f, size = 50f))
            add(btn("pause", "PAUSE", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun pce(): List<ApexControl> =
        buildList {
            add(dpad())
            add(btn("ii", "II", KeyEvent.KEYCODE_BUTTON_A, 0.915f, 0.66f, size = 60f))
            add(btn("i", "I", KeyEvent.KEYCODE_BUTTON_B, 0.815f, 0.78f, size = 60f))
            add(btn("select", "SELECT", KeyEvent.KEYCODE_BUTTON_SELECT, 0.40f, 0.93f, size = 46f))
            add(btn("run", "RUN", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun ngp(): List<ApexControl> =
        buildList {
            add(dpad())
            add(btn("a", "A", KeyEvent.KEYCODE_BUTTON_B, 0.915f, 0.66f, size = 60f))
            add(btn("b", "B", KeyEvent.KEYCODE_BUTTON_A, 0.815f, 0.78f, size = 60f))
            add(btn("option", "OPTION", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun dos(): List<ApexControl> =
        buildList {
            add(dpad(y = 0.51f, size = 112f))
            add(
                stick(
                    "left",
                    "Left stick",
                    ApexMotionSource.LEFT_STICK,
                    0.11f,
                    0.85f,
                    size = 108f,
                    pressKey = KeyEvent.KEYCODE_BUTTON_THUMBL,
                ),
            )
            addAll(faceDiamond("A", "B", "X", "Y", centerY = 0.52f, spacingDp = 56f, size = 54f))
            add(
                stick(
                    "right",
                    "Right stick",
                    ApexMotionSource.RIGHT_STICK,
                    0.885f,
                    0.85f,
                    size = 108f,
                    pressKey = KeyEvent.KEYCODE_BUTTON_THUMBR,
                ),
            )
            add(btn("l1", "L1", KeyEvent.KEYCODE_BUTTON_L1, 0.06f, 0.13f, size = 54f))
            add(btn("l2", "L2", KeyEvent.KEYCODE_BUTTON_L2, 0.165f, 0.13f, size = 54f))
            add(btn("r1", "R1", KeyEvent.KEYCODE_BUTTON_R1, 0.94f, 0.13f, size = 54f))
            add(btn("r2", "R2", KeyEvent.KEYCODE_BUTTON_R2, 0.835f, 0.13f, size = 54f))
            add(btn("keyboard", "⌨", KeyEvent.KEYCODE_BUTTON_THUMBL, 0.50f, 0.08f, size = 46f, legacy = false))
            addAll(selectStart())
            add(menu())
        }

    private fun wonderSwanLandscape(): List<ApexControl> =
        buildList {
            add(dpad(label = "X pad"))
            // Y pad as four individual buttons, same keys as the old layout.
            val cx = 0.76f
            val cy = 0.70f
            add(btn("y1", "Y1", KeyEvent.KEYCODE_BUTTON_R2, cx, cy, 50f, dy = -54f))
            add(btn("y2", "Y2", KeyEvent.KEYCODE_BUTTON_R1, cx, cy, 50f, dx = 54f))
            add(btn("y3", "Y3", KeyEvent.KEYCODE_BUTTON_L2, cx, cy, 50f, dy = 54f))
            add(btn("y4", "Y4", KeyEvent.KEYCODE_BUTTON_L1, cx, cy, 50f, dx = -54f))
            add(btn("a", "A", KeyEvent.KEYCODE_BUTTON_A, 0.935f, 0.58f, size = 58f))
            add(btn("b", "B", KeyEvent.KEYCODE_BUTTON_B, 0.935f, 0.82f, size = 58f))
            add(btn("rotate", "ROTATE", KeyEvent.KEYCODE_BUTTON_SELECT, 0.40f, 0.93f, size = 46f))
            add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }

    private fun wonderSwanPortrait(): List<ApexControl> =
        buildList {
            add(dpad(label = "X pad"))
            val cx = 0.76f
            val cy = 0.70f
            add(btn("x2", "X2", KeyEvent.KEYCODE_BUTTON_X, cx, cy, 50f, dy = -54f))
            add(btn("x3", "X3", KeyEvent.KEYCODE_BUTTON_A, cx, cy, 50f, dx = 54f))
            add(btn("x4", "X4", KeyEvent.KEYCODE_BUTTON_B, cx, cy, 50f, dy = 54f))
            add(btn("x1", "X1", KeyEvent.KEYCODE_BUTTON_Y, cx, cy, 50f, dx = -54f))
            add(btn("a", "A", KeyEvent.KEYCODE_BUTTON_L1, 0.935f, 0.58f, size = 58f))
            add(btn("b", "B", KeyEvent.KEYCODE_BUTTON_R1, 0.935f, 0.82f, size = 58f))
            add(btn("rotate", "ROTATE", KeyEvent.KEYCODE_BUTTON_SELECT, 0.40f, 0.93f, size = 46f))
            add(btn("start", "START", KeyEvent.KEYCODE_BUTTON_START, 0.60f, 0.93f, size = 46f))
            add(menu())
        }
}
