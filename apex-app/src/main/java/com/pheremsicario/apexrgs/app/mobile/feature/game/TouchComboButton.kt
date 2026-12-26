package com.pheremsicario.apexrgs.app.mobile.feature.game

import android.view.KeyEvent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.pheremsicario.apexrgs.app.shared.game.BaseGameScreenViewModel
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerID
import com.pheremsicario.apexrgs.touchinput.radial.settings.TouchControllerSettingsManager.Settings

internal fun touchComboButtons(id: TouchControllerID): Map<Int, String> {
    val a = KeyEvent.KEYCODE_BUTTON_A
    val b = KeyEvent.KEYCODE_BUTTON_B
    val x = KeyEvent.KEYCODE_BUTTON_X
    val y = KeyEvent.KEYCODE_BUTTON_Y
    val l = KeyEvent.KEYCODE_BUTTON_L1
    val r = KeyEvent.KEYCODE_BUTTON_R1
    val l2 = KeyEvent.KEYCODE_BUTTON_L2
    val r2 = KeyEvent.KEYCODE_BUTTON_R2
    val start = KeyEvent.KEYCODE_BUTTON_START
    val select = KeyEvent.KEYCODE_BUTTON_SELECT
    val two = mapOf(a to "A", b to "B", start to "Start", select to "Select")
    val four = two + mapOf(x to "X", y to "Y", l to "L", r to "R")
    val playStation = mapOf(a to "○", b to "×", x to "△", y to "□", start to "Start", select to "Select")
    val dualShock = playStation + mapOf(l to "L1", r to "R1", l2 to "L2", r2 to "R2")
    val stickButtons = mapOf(KeyEvent.KEYCODE_BUTTON_THUMBL to "L3", KeyEvent.KEYCODE_BUTTON_THUMBR to "R3")
    val cubeTriggers = mapOf(l2 to "L", r2 to "R", r to "Z")
    val cubeAnalog = mapOf(KeyEvent.KEYCODE_BUTTON_THUMBL to "L half", KeyEvent.KEYCODE_BUTTON_THUMBR to "R half")
    val cube = mapOf(a to "A", b to "B", x to "X", y to "Y", start to "Start") + cubeTriggers + cubeAnalog
    // DC diamond: bottom A (key B), right B (key A), top Y (key X), left X (key Y).
    val dreamcast = mapOf(b to "A", a to "B", x to "Y", y to "X", l2 to "L", r2 to "R", start to "Start")
    val sega = mapOf(y to "A", b to "B", a to "C", start to "Start")
    return when (id) {
        TouchControllerID.GB, TouchControllerID.NES -> two
        TouchControllerID.GBA -> two + mapOf(l to "L", r to "R")
        TouchControllerID.SNES,
        TouchControllerID.MELONDS,
        TouchControllerID.DESMUME,
        -> four
        TouchControllerID.NINTENDO_3DS ->
            four + mapOf(l2 to "ZL", r2 to "ZR", KeyEvent.KEYCODE_BUTTON_THUMBL to "Home")
        TouchControllerID.WS_LANDSCAPE ->
            mapOf(
                a to "A",
                b to "B",
                start to "Start",
                select to "Rotate",
                l to "Y4",
                r to "Y2",
                l2 to "Y3",
                r2 to "Y1",
            )
        TouchControllerID.WS_PORTRAIT ->
            mapOf(
                l to "A",
                r to "B",
                start to "Start",
                select to "Rotate",
                x to "X2",
                y to "X1",
                a to "X3",
                b to "X4",
            )
        TouchControllerID.ARCADE_4 ->
            mapOf(b to "1", a to "2", y to "3", x to "4", start to "Start", select to "Coin")
        TouchControllerID.ARCADE_6 ->
            mapOf(
                y to "1",
                x to "2",
                l to "3",
                b to "4",
                a to "5",
                r to "6",
                start to "Start",
                select to "Coin",
            )
        TouchControllerID.GENESIS_3 -> sega
        TouchControllerID.GENESIS_6 -> sega + mapOf(l to "X", x to "Y", r to "Z", select to "Mode")
        TouchControllerID.GG, TouchControllerID.SMS -> mapOf(b to "1", a to "2", start to "Start")
        TouchControllerID.N64 -> mapOf(b to "A", y to "B", l2 to "Z", l to "L", r to "R", start to "Start")
        TouchControllerID.PSX -> playStation + mapOf(l to "L1", r to "R1", l2 to "L2", r2 to "R2")
        TouchControllerID.PSX_DUALSHOCK, TouchControllerID.PS2_DUALSHOCK -> dualShock + stickButtons
        TouchControllerID.GAMECUBE -> cube
        TouchControllerID.DREAMCAST -> dreamcast
        TouchControllerID.PSP -> playStation + mapOf(l to "L", r to "R")
        else -> emptyMap()
    }
}

@Composable
internal fun TouchComboButton(
    viewModel: BaseGameScreenViewModel,
    controllerId: TouchControllerID,
    settings: Settings,
    modifier: Modifier = Modifier,
) {
    val buttons = touchComboButtons(controllerId)
    val first = settings.comboFirst ?: return
    val second = settings.comboSecond ?: return
    val firstLabel = buttons[first] ?: return
    val secondLabel = buttons[second] ?: return
    if (first == second) return
    val keys = remember(first, second) { setOf(first, second) }
    var held by remember(keys) { mutableStateOf(false) }
    Surface(
        modifier =
            modifier
                .focusProperties { canFocus = false }
                .pointerInput(keys, viewModel) {
                    detectTapGestures(
                        onPress = {
                            held = true
                            viewModel.setTouchCombo(keys, true)
                            try {
                                tryAwaitRelease()
                            } finally {
                                held = false
                                viewModel.setTouchCombo(keys, false)
                            }
                        },
                    )
                },
        shape = MaterialTheme.shapes.large,
        color = if (held) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (held) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            "$firstLabel + $secondLabel",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
