package com.pheremsicario.apexrgs.app.shared.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApexMenuCoreOptionsTest {
    private fun option(
        key: String,
        title: String,
        current: String = "enabled",
    ) = ApexMenuCoreOption(
        key = key,
        title = title,
        values = listOf("enabled" to "Enabled", "disabled" to "Disabled"),
        current = current,
    )

    private val dolphin =
        listOf(
            option("dolphin_efb_scale", "Internal resolution", "1"),
            option("dolphin_cpu_clock_rate", "CPU clock rate", "1.00"),
            option("dolphin_shader_compilation_mode", "Shader compilation", "3"),
            option("dolphin_main_cpu_thread", "Dual core"),
            option("dolphin_sync_gpu", "Sync GPU thread", "disabled"),
        )

    @Test
    fun wiimoteOptionsHiddenUnlessWii() {
        val options =
            dolphin +
                option("dolphin_wiimote_ir_deadzone", "Wiimote IR > Wiimote IR Deadzone", "0") +
                option("dolphin_wiimote_ir_offset", "Wiimote IR Offset", "0")
        val gameCube =
            ApexMenuCoreOptions.visibleOptions(options, "Nintendo GameCube").map { it.key }
        assertTrue(gameCube.none { "wiimote" in it })
        assertEquals(dolphin.size, gameCube.size)
        val wii = ApexMenuCoreOptions.visibleOptions(options, "Nintendo Wii").map { it.key }
        assertEquals(options.size, wii.size)
    }

    @Test
    fun displayAndPerformanceSplitDolphinOptions() {
        val display = ApexMenuCoreOptions.displayOptions(dolphin).map { it.key }
        val performance = ApexMenuCoreOptions.performanceOptions(dolphin).map { it.key }
        assertTrue("dolphin_efb_scale" in display)
        assertTrue("dolphin_shader_compilation_mode" in display)
        assertTrue("dolphin_cpu_clock_rate" in performance)
        assertTrue("dolphin_main_cpu_thread" in performance)
        assertTrue("dolphin_sync_gpu" in performance)
    }

    @Test
    fun everyOptionLandsInExactlyOneFixGroup() {
        val all =
            dolphin +
                listOf(
                    option("pcsx_rearmed_psxclock", "PSX CPU clock"),
                    option("mystery_option", "Mystery"),
                    option("core_software_renderer", "Software renderer"),
                    option("game_specific_hack", "Game hack"),
                )
        val grouped =
            ApexFixGroup.entries.flatMap { ApexMenuCoreOptions.fixOptions(all, it) }
        assertEquals(all.size, grouped.size)
        assertEquals(all.map { it.key }.toSet(), grouped.map { it.key }.toSet())
        assertEquals(
            ApexFixGroup.GAMEDB,
            ApexMenuCoreOptions.fixGroup(option("mystery_option", "Mystery")),
        )
        assertEquals(
            ApexFixGroup.UPSCALING,
            ApexMenuCoreOptions.fixGroup(dolphin[0]),
        )
        assertEquals(
            ApexFixGroup.RECOMPILER,
            ApexMenuCoreOptions.fixGroup(dolphin[1]),
        )
    }

    @Test
    fun changedCountComparesAgainstDefaults() {
        val defaults =
            mapOf(
                "dolphin_efb_scale" to "1",
                "dolphin_sync_gpu" to "disabled",
                "dolphin_main_cpu_thread" to "disabled",
            )
        assertEquals(1, ApexMenuCoreOptions.changedCount(dolphin, defaults))
        assertEquals(0, ApexMenuCoreOptions.changedCount(dolphin, emptyMap()))
    }

    @Test
    fun booleanDetection() {
        assertTrue(option("x", "X").isBoolean)
        val list =
            ApexMenuCoreOption("y", "Y", listOf("1" to "1x", "2" to "2x"), "1")
        assertEquals(false, list.isBoolean)
    }

    @Test
    fun resolutionClassOptionsAreRestartRequired() {
        // The exact crash: PPSSPP Resolution tapped live.
        assertTrue(
            ApexMenuCoreOptions.isRestartRequired(
                option("ppsspp_internal_resolution", "Resolution", "480x272"),
            ),
        )
        assertTrue(
            ApexMenuCoreOptions.isRestartRequired(
                option("ppsspp_texture_scaling_level", "Texture scaling level", "disabled"),
            ),
        )
        assertTrue(
            ApexMenuCoreOptions.isRestartRequired(
                option("dolphin_efb_scale", "Internal resolution", "1"),
            ),
        )
        assertTrue(
            ApexMenuCoreOptions.isRestartRequired(
                option("beetle_psx_internal_resolution", "Internal resolution", "1x"),
            ),
        )
        // Safe live options stay live.
        assertFalse(
            ApexMenuCoreOptions.isRestartRequired(
                option("ppsspp_frameskip", "Frameskip", "disabled"),
            ),
        )
        assertFalse(
            ApexMenuCoreOptions.isRestartRequired(
                option("ppsspp_locked_cpu_speed", "Locked CPU Speed", "disabled"),
            ),
        )
        assertFalse(
            ApexMenuCoreOptions.isRestartRequired(
                option("ppsspp_analog_axis_scale", "Analog Axis Scale", "1.0"),
            ),
        )
    }

    @Test
    fun psxOptionsClassifyAndRestartCorrectly() {
        val drc = option("pcsx_rearmed_drc", "Dynamic recompiler (fast CPU)", "enabled")
        val bios = option("pcsx_rearmed_bios", "BIOS", "auto")
        val frameskipNew = option("pcsx_rearmed_frameskip_type", "Frameskip", "auto")
        val frameskipOld = option("pcsx_rearmed_frameskip", "Frameskip", "0")
        val enhancement =
            option("pcsx_rearmed_neon_enhancement_enable", "Enhanced resolution (slow)", "disabled")
        val memcard = option("pcsx_rearmed_memcard2", "Second memory card", "disabled")
        val multitap = option("pcsx_rearmed_multitap", "Multitap", "disabled")
        // Reload-only PSX options are never live-pushed.
        assertTrue(ApexMenuCoreOptions.isRestartRequired(drc))
        assertTrue(ApexMenuCoreOptions.isRestartRequired(bios))
        assertTrue(ApexMenuCoreOptions.isRestartRequired(enhancement))
        assertTrue(ApexMenuCoreOptions.isRestartRequired(memcard))
        assertTrue(ApexMenuCoreOptions.isRestartRequired(multitap))
        // Both frameskip spellings stay live + Performance.
        assertFalse(ApexMenuCoreOptions.isRestartRequired(frameskipNew))
        assertFalse(ApexMenuCoreOptions.isRestartRequired(frameskipOld))
        assertTrue(ApexMenuCoreOptions.isPerformance(drc))
        assertTrue(ApexMenuCoreOptions.isPerformance(frameskipNew))
        assertTrue(ApexMenuCoreOptions.isPerformance(frameskipOld))
        assertTrue(ApexMenuCoreOptions.isDisplay(enhancement))
        assertEquals(ApexFixGroup.RECOMPILER, ApexMenuCoreOptions.fixGroup(drc))
        assertEquals(ApexFixGroup.HARDWARE, ApexMenuCoreOptions.fixGroup(bios))
        assertEquals(ApexFixGroup.MEMORY, ApexMenuCoreOptions.fixGroup(memcard))
        assertEquals(ApexFixGroup.HARDWARE, ApexMenuCoreOptions.fixGroup(multitap))
    }

    @Test
    fun flycastOptionsClassifyAndRestartCorrectly() {
        val hle = option("reicast_hle_bios", "HLE BIOS", "enabled")
        val res = option("reicast_internal_resolution", "Internal resolution", "640x480")
        val vmu = option("reicast_per_content_vmus", "VMU per game", "VMU A1")
        val alpha = option("reicast_alpha_sorting", "Alpha sorting", "per-strip (fast, least accurate)")
        val deadzone = option("reicast_analog_stick_deadzone", "Analog stick deadzone", "15%")
        val purupuru = option("reicast_device_port1_slot2", "Controller 1 accessory", "Purupuru")
        assertTrue(ApexMenuCoreOptions.isRestartRequired(hle))
        assertTrue(ApexMenuCoreOptions.isRestartRequired(res))
        assertTrue(ApexMenuCoreOptions.isRestartRequired(vmu))
        assertFalse(ApexMenuCoreOptions.isRestartRequired(alpha))
        assertEquals(ApexFixGroup.HARDWARE, ApexMenuCoreOptions.fixGroup(hle))
        assertEquals(ApexFixGroup.MEMORY, ApexMenuCoreOptions.fixGroup(vmu))
        assertEquals(ApexFixGroup.UPSCALING, ApexMenuCoreOptions.fixGroup(res))
        assertEquals(ApexFixGroup.DISPLAY, ApexMenuCoreOptions.fixGroup(alpha))
        assertTrue(ApexMenuCoreOptions.isController(deadzone))
        assertTrue(ApexMenuCoreOptions.isController(purupuru))
        assertFalse(ApexMenuCoreOptions.isDisplay(deadzone))
    }

    @Test
    fun psxPadTypeRowsHiddenDuplicateControl() {
        // Pad1/2 type is synced from the Controller tab chips;
        // the duplicate core rows buried in Fixes > GameDB are
        // how DualShock ended up whole-pad-dead. Pad3 stays
        // visible (multitap honesty), pad keys still categorize
        // as controller options.
        val pad1 = option("pcsx_rearmed_pad1type", "Pad 1 Type", "standard")
        val pad2 = option("pcsx_rearmed_pad2type", "Pad 2 Type", "standard")
        val pad3 = option("pcsx_rearmed_pad3type", "Pad 3 Type", "none")
        val visible =
            ApexMenuCoreOptions.visibleOptions(
                listOf(pad1, pad2, pad3),
                "Sony - PlayStation",
            )
        assertEquals(listOf("pcsx_rearmed_pad3type"), visible.map { it.key })
        assertTrue(ApexMenuCoreOptions.isController(pad1))
        assertFalse(ApexMenuCoreOptions.isRestartRequired(pad1))
    }

    @Test
    fun analogOptionsCategorizeToControllerNotDisplay() {
        val analog = option("ppsspp_analog_axis_scale", "Analog Axis Scale", "1.0")
        val all = dolphin + analog
        assertTrue(analog in ApexMenuCoreOptions.controllerOptions(all))
        assertFalse(analog in ApexMenuCoreOptions.displayOptions(all))
        assertFalse(analog in ApexMenuCoreOptions.performanceOptions(all))
        assertEquals(ApexFixGroup.HARDWARE, ApexMenuCoreOptions.fixGroup(analog))
    }

    @Test
    fun manyValuesUseSelectRowNotChipWall() {
        assertFalse(ApexMenuCoreOptions.usesSelectRow(6))
        assertTrue(ApexMenuCoreOptions.usesSelectRow(7))
        assertTrue(ApexMenuCoreOptions.usesSelectRow(10)) // PPSSPP Resolution
        assertTrue(ApexMenuCoreOptions.usesSelectRow(13)) // Locked CPU Speed
    }

    @Test
    fun controllerSectionsInOneScrollOrder() {
        assertEquals(
            listOf(
                ApexControllerSection.ON_SCREEN,
                ApexControllerSection.EDIT_LAYOUT,
                ApexControllerSection.BUTTON_STYLE_SKIN,
                ApexControllerSection.ANALOG,
                ApexControllerSection.HOTKEYS_MACROS,
                ApexControllerSection.MAPPING,
                ApexControllerSection.RUMBLE,
                ApexControllerSection.PRESETS_RESET,
            ),
            ApexControllerSection.entries,
        )
    }
}
