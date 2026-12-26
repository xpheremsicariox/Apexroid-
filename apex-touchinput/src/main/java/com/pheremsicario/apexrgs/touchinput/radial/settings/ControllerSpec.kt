package com.pheremsicario.apexrgs.touchinput.radial.settings

/**
 * Canonical gameplay controls each touch layout must expose, named after the
 * real console control (not the RetroPad key it is sent as). The app menu
 * button is not a console control and is not listed. Guarded by
 * ControllerSpecTest so a layout cannot silently lose a control again.
 */
object ControllerSpec {
    val controls: Map<TouchControllerID, Set<String>> =
        mapOf(
            TouchControllerID.GB to setOf("D-pad", "A", "B", "Select", "Start"),
            TouchControllerID.NES to setOf("D-pad", "A", "B", "Select", "Start"),
            TouchControllerID.DESMUME to
                setOf("D-pad", "A", "B", "X", "Y", "L", "R", "Select", "Start", "Microphone", "Close lid"),
            TouchControllerID.MELONDS to
                setOf("D-pad", "A", "B", "X", "Y", "L", "R", "Select", "Start", "Microphone", "Close lid"),
            TouchControllerID.PSX to
                setOf(
                    "D-pad",
                    "Triangle",
                    "Circle",
                    "Cross",
                    "Square",
                    "L1",
                    "L2",
                    "R1",
                    "R2",
                    "Select",
                    "Start",
                ),
            TouchControllerID.PSX_DUALSHOCK to
                setOf(
                    "D-pad",
                    "Left stick",
                    "Right stick",
                    "L3",
                    "R3",
                    "Triangle",
                    "Circle",
                    "Cross",
                    "Square",
                    "L1",
                    "L2",
                    "R1",
                    "R2",
                    "Select",
                    "Start",
                ),
            TouchControllerID.PS2_DUALSHOCK to
                setOf(
                    "D-pad",
                    "Left stick",
                    "Right stick",
                    "L3",
                    "R3",
                    "Triangle",
                    "Circle",
                    "Cross",
                    "Square",
                    "L1",
                    "L2",
                    "R1",
                    "R2",
                    "Select",
                    "Start",
                ),
            TouchControllerID.N64 to
                setOf(
                    "D-pad",
                    "Analog stick",
                    "A",
                    "B",
                    "C buttons",
                    "L",
                    "R",
                    "Z",
                    "Start",
                ),
            TouchControllerID.PSP to
                setOf(
                    "D-pad",
                    "Analog nub",
                    "Triangle",
                    "Circle",
                    "Cross",
                    "Square",
                    "L",
                    "R",
                    "Select",
                    "Start",
                ),
            TouchControllerID.SNES to
                setOf("D-pad", "A", "B", "X", "Y", "L", "R", "Select", "Start"),
            TouchControllerID.GBA to setOf("D-pad", "A", "B", "L", "R", "Select", "Start"),
            TouchControllerID.GENESIS_3 to setOf("D-pad", "A", "B", "C", "Start"),
            TouchControllerID.GENESIS_6 to
                setOf("D-pad", "A", "B", "C", "X", "Y", "Z", "Mode", "Start"),
            TouchControllerID.ATARI2600 to
                setOf("Joystick", "Fire", "Game Select", "Game Reset", "Difficulty A", "Difficulty B"),
            TouchControllerID.SMS to setOf("D-pad", "1", "2", "Pause"),
            TouchControllerID.GG to setOf("D-pad", "1", "2", "Start"),
            TouchControllerID.ARCADE_4 to
                setOf("Joystick", "1", "2", "3", "4", "Coin", "Start"),
            TouchControllerID.ARCADE_6 to
                setOf("Joystick", "1", "2", "3", "4", "5", "6", "Coin", "Start"),
            TouchControllerID.LYNX to
                setOf("D-pad", "A", "B", "Option 1", "Option 2", "Pause"),
            TouchControllerID.ATARI7800 to setOf("Joystick", "1", "2", "Select", "Pause"),
            TouchControllerID.PCE to setOf("D-pad", "I", "II", "Select", "Run"),
            TouchControllerID.NGP to setOf("D-pad", "A", "B", "Option"),
            TouchControllerID.DOS to
                setOf(
                    "D-pad",
                    "Left stick",
                    "Right stick",
                    "A",
                    "B",
                    "X",
                    "Y",
                    "L1",
                    "L2",
                    "R1",
                    "R2",
                    "Select",
                    "Start",
                    "Keyboard",
                ),
            // Landscape: X pad is the D-pad, Y pad is four buttons.
            // Portrait: X pad is the D-pad plus X1-X4 buttons.
            TouchControllerID.WS_LANDSCAPE to
                setOf("X pad", "Y1", "Y2", "Y3", "Y4", "A", "B", "Start", "Rotate"),
            TouchControllerID.WS_PORTRAIT to
                setOf("X pad", "X1", "X2", "X3", "X4", "A", "B", "Start", "Rotate"),
            TouchControllerID.NINTENDO_3DS to
                setOf(
                    "D-pad",
                    "Circle Pad",
                    "C-stick",
                    "A",
                    "B",
                    "X",
                    "Y",
                    "L",
                    "R",
                    "ZL",
                    "ZR",
                    "Select",
                    "Start",
                    "Home",
                ),
            TouchControllerID.GAMECUBE to
                setOf(
                    "Control stick",
                    "C-stick",
                    "D-pad",
                    "A",
                    "B",
                    "X",
                    "Y",
                    "L",
                    "R",
                    "Z",
                    "Start",
                ),
            TouchControllerID.DREAMCAST to setOf("Analog stick", "D-pad", "A", "B", "X", "Y", "L", "R", "Start"),
        )
}
