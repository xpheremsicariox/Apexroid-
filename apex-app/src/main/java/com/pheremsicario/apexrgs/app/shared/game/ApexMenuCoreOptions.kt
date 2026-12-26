package com.pheremsicario.apexrgs.app.shared.game

import com.pheremsicario.apexrgs.lib.core.FlycastOptions
import com.pheremsicario.apexrgs.lib.core.PcsxRearmedOptions

/** One real libretro core option surfaced inline in the rail menu. */
data class ApexMenuCoreOption(
    val key: String,
    val title: String,
    /** value -> display label, in the core's own order. */
    val values: List<Pair<String, String>>,
    val current: String,
    val advanced: Boolean = false,
    /** Core default for the changed-from-default marker, if known. */
    val defaultValue: String? = null,
    val helpText: String? = null,
    /** Non-null renders a disabled row with this reason; never tappable. */
    val disabledReason: String? = null,
) {
    val isBoolean: Boolean
        get() = values.map { it.first }.toSet() == setOf("enabled", "disabled")
}

/** Fixes submenu groups, mirroring the reference menu structure. */
enum class ApexFixGroup {
    DISPLAY,
    UPSCALING,
    HARDWARE,
    SOFTWARE,
    GAMEDB,
    RECOMPILER,
    MEMORY,
    PINE,
}

/**
 * Controller tab sections in the one-scroll order Mike asked for:
 * everything controller-related in one place, logical top-to-bottom,
 * no hunting through subpages. The UI iterates these entries.
 */
enum class ApexControllerSection {
    ON_SCREEN,
    EDIT_LAYOUT,
    BUTTON_STYLE_SKIN,
    ANALOG,
    HOTKEYS_MACROS,
    MAPPING,
    RUMBLE,
    PRESETS_RESET,
}

/**
 * Pure grouping heuristics for core options. Display/Performance tabs
 * take their primary group; every option also lands in exactly one
 * Fixes submenu so nothing a core exposes is hidden. Uncategorized
 * options go to GameDB Fixes rather than being dropped.
 */
object ApexMenuCoreOptions {
    private val displayWords =
        listOf(
            "resolution",
            "renderer",
            "video",
            "aspect",
            "filter",
            "shader",
            "texture",
            "anisotrop",
            "anti_alias",
            "antialias",
            "efb",
            "pixel",
            "overscan",
            "crop",
            "screen",
            "display",
            "widescreen",
            "bilinear",
            "deinterlac",
            "mipmap",
            "gamma",
            "brightness",
            "palette",
            "color",
            "colour",
            "scaling",
            "scale",
            "upscal",
            "hd_",
            "_hd",
            "dithering",
            "scanline",
            "blending",
            "transparency",
            "lighting",
            "shadow",
        )
    private val performanceWords =
        listOf(
            "cpu",
            "clock",
            "thread",
            "sync",
            "frameskip",
            "frame_skip",
            "speed",
            "overclock",
            "jit",
            "recompiler",
            "dynarec",
            "cached",
            "dual",
            "mtvu",
            "clamp",
            "round",
            "compiler",
            "dsp",
            "latency",
            "skip",
            "accuracy",
            "timing",
            "wait",
            "loop",
            "hle",
            "lle",
        )
    private val recompilerWords =
        listOf(
            "jit",
            "recompiler",
            "dynarec",
            "clamp",
            "round",
            "mtvu",
            "compiler",
            "ee_",
            "_ee",
            "iop",
            "vu0",
            "vu1",
            "cpu_core",
            "cpu_clock",
            "overclock",
        )
    private val upscalingWords =
        listOf(
            "resolution",
            "scale",
            "upscal",
            "efb",
            "texture",
            "anisotrop",
            "anti_alias",
            "antialias",
            "internal",
            "render_size",
            "screensize",
        )
    private val hardwareWords =
        listOf(
            "thread",
            "sync",
            "dsp",
            "audio",
            "hle",
            "lle",
            "bios",
            "memory",
            "cache",
            "dma",
            "interrupt",
            "hardware",
            "device",
            "port",
            "controller",
            "input",
            "rumble",
            "mic",
            "camera",
            "sensor",
        )
    private val softwareWords =
        listOf("software", "renderer", "pixel", "blending", "dithering", "scanline")
    private val memoryWords =
        listOf("memory_card", "memcard", "sram", "save_ram", "eeprom", "flash_ram")
    private val gamedbWords =
        listOf("hack", "fix", "compat", "game", "per_game", "database")
    private val controllerWords =
        listOf(
            "analog",
            "axis",
            "stick",
            "controller",
            "deadzone",
            "sensitivity",
            "rumble",
            "vibration",
            "touch_screen",
            "touchscreen",
            "gyro",
            "motion_sensor",
        )

    /**
     * Options that must never be pushed into a running core: changing
     * the render target size live crashed PPSSPP to the library when
     * Mike tapped Resolution 960x544 (exit reason 5 / status 6).
     * These persist and apply on next game start; the row says so
     * before the tap. Evidence-based keys: PPSSPP internal resolution
     * and texture scaling level, Dolphin EFB scale (its internal
     * resolution), plus generic resolution/render-scale/backend keys
     * other cores expose under the same names.
     */
    private val restartRequiredKeys =
        setOf(
            "ppsspp_internal_resolution",
            "ppsspp_texture_scaling_level",
            "dolphin_efb_scale",
        )
    private val restartRequiredWords =
        listOf(
            "resolution",
            "efb_scale",
            "texture_scaling",
            "render_scale",
            "upscale_factor",
            "internal_scale",
            "video_driver",
            "renderer_backend",
            "graphics_backend",
            "rendering_backend",
        )

    /** More values than this render as a compact select row, not a chip wall. */
    const val SELECT_THRESHOLD = 6

    fun usesSelectRow(valueCount: Int): Boolean = valueCount > SELECT_THRESHOLD

    fun isRestartRequired(option: ApexMenuCoreOption): Boolean =
        PcsxRearmedOptions.isRestartRequired(option.key) ||
            FlycastOptions.isRestartRequired(option.key) ||
            option.key in restartRequiredKeys ||
            matches(option, restartRequiredWords)

    fun isController(option: ApexMenuCoreOption): Boolean =
        PcsxRearmedOptions.isPadTypeKey(option.key) ||
            FlycastOptions.isControllerKey(option.key) ||
            matches(option, controllerWords)

    private fun haystack(option: ApexMenuCoreOption): String = (option.key + " " + option.title).lowercase()

    private fun matches(
        option: ApexMenuCoreOption,
        words: List<String>,
    ): Boolean {
        val text = haystack(option)
        return words.any { it in text }
    }

    fun isDisplay(option: ApexMenuCoreOption): Boolean =
        option.key in
            setOf(
                PcsxRearmedOptions.ENHANCEMENT,
                PcsxRearmedOptions.ENHANCEMENT_NO_MAIN,
                PcsxRearmedOptions.INTERLACE,
                PcsxRearmedOptions.INTERLACE_V2,
                PcsxRearmedOptions.DITHERING,
                PcsxRearmedOptions.BOOTLOGO,
            ) ||
            (matches(option, displayWords) && !isController(option))

    fun isPerformance(option: ApexMenuCoreOption): Boolean =
        option.key == PcsxRearmedOptions.DRC ||
            option.key == PcsxRearmedOptions.PSXCLOCK ||
            PcsxRearmedOptions.isFrameskipKey(option.key) ||
            option.key == PcsxRearmedOptions.ASYNC_CD ||
            (matches(option, performanceWords) && !isDisplay(option) && !isController(option))

    fun fixGroup(option: ApexMenuCoreOption): ApexFixGroup =
        when {
            // Curated PSX keys land in their real groups regardless
            // of title wording (DRC title has no recompiler word,
            // BIOS/region are hardware, memcard is memory).
            option.key == PcsxRearmedOptions.DRC ||
                option.key == PcsxRearmedOptions.PSXCLOCK -> ApexFixGroup.RECOMPILER
            option.key == PcsxRearmedOptions.BIOS ||
                option.key == PcsxRearmedOptions.REGION ||
                option.key == PcsxRearmedOptions.ASYNC_CD ||
                PcsxRearmedOptions.isMultitapKey(option.key) -> ApexFixGroup.HARDWARE
            option.key == PcsxRearmedOptions.MEMCARD1 ||
                option.key == PcsxRearmedOptions.MEMCARD2 -> ApexFixGroup.MEMORY
            option.key == PcsxRearmedOptions.ENHANCEMENT ||
                option.key == PcsxRearmedOptions.ENHANCEMENT_NO_MAIN -> ApexFixGroup.UPSCALING
            option.key == PcsxRearmedOptions.DITHERING ||
                option.key == PcsxRearmedOptions.INTERLACE ||
                option.key == PcsxRearmedOptions.INTERLACE_V2 ||
                option.key == PcsxRearmedOptions.BOOTLOGO -> ApexFixGroup.DISPLAY
            PcsxRearmedOptions.isFrameskipKey(option.key) -> ApexFixGroup.SOFTWARE
            // Curated Flycast keys land in their real groups.
            option.key == FlycastOptions.HLE_BIOS ||
                option.key == FlycastOptions.REGION ||
                option.key == FlycastOptions.LANGUAGE ||
                option.key == FlycastOptions.CABLE_TYPE ||
                option.key == FlycastOptions.BROADCAST -> ApexFixGroup.HARDWARE
            option.key == FlycastOptions.PER_CONTENT_VMUS -> ApexFixGroup.MEMORY
            option.key == FlycastOptions.INTERNAL_RESOLUTION ||
                option.key == FlycastOptions.ANISOTROPIC -> ApexFixGroup.UPSCALING
            option.key == FlycastOptions.ALPHA_SORTING ||
                option.key == FlycastOptions.WIDESCREEN_HACK ||
                option.key == FlycastOptions.WIDESCREEN_CHEATS -> ApexFixGroup.DISPLAY
            option.key == FlycastOptions.THREADED_RENDERING ||
                option.key == FlycastOptions.ENABLE_DSP ||
                option.key == FlycastOptions.SKIP_FRAME ||
                option.key == FlycastOptions.FRAME_SKIPPING ||
                option.key == FlycastOptions.GDROM_FAST_LOADING -> ApexFixGroup.SOFTWARE
            // Analog axis / stick / rumble options belong with the
            // controller, never under Display just because their key
            // contains "scale" (PPSSPP Analog Axis Scale did).
            isController(option) -> ApexFixGroup.HARDWARE
            matches(option, recompilerWords) -> ApexFixGroup.RECOMPILER
            matches(option, upscalingWords) -> ApexFixGroup.UPSCALING
            matches(option, softwareWords) -> ApexFixGroup.SOFTWARE
            matches(option, displayWords) -> ApexFixGroup.DISPLAY
            matches(option, memoryWords) -> ApexFixGroup.MEMORY
            matches(option, hardwareWords) -> ApexFixGroup.HARDWARE
            matches(option, gamedbWords) -> ApexFixGroup.GAMEDB
            else -> ApexFixGroup.GAMEDB
        }

    /**
     * Options relevant to the running system. Dolphin exposes Wiimote
     * IR options for GameCube games too; Mike saw "Wiimote IR
     * Deadzone" in a GameCube Controller tab. Wiimote options only
     * show when the system is actually Wii.
     *
     * PCSX pad1/pad2 type rows are hidden everywhere: they are
     * synced from the Controller tab pad chips (the single
     * control), and a second conflicting row buried in
     * Fixes > GameDB is how DualShock ended up whole-pad-dead.
     * Pad3-8 keys stay visible (multitap honesty).
     */
    fun visibleOptions(
        options: List<ApexMenuCoreOption>,
        systemLabel: String,
    ): List<ApexMenuCoreOption> {
        val withoutPadTypes = options.filter { !PcsxRearmedOptions.isPadTypeKey(it.key) }
        if ("wii" in systemLabel.lowercase()) return withoutPadTypes
        return withoutPadTypes.filter {
            "wiimote" !in haystack(it) && "wii_remote" !in haystack(it)
        }
    }

    fun displayOptions(options: List<ApexMenuCoreOption>): List<ApexMenuCoreOption> = options.filter { isDisplay(it) }

    fun performanceOptions(options: List<ApexMenuCoreOption>): List<ApexMenuCoreOption> =
        options.filter { isPerformance(it) }

    /** Core controller options, shown in the Controller tab Analog section. */
    fun controllerOptions(options: List<ApexMenuCoreOption>): List<ApexMenuCoreOption> =
        options.filter { isController(it) }

    fun fixOptions(
        options: List<ApexMenuCoreOption>,
        group: ApexFixGroup,
    ): List<ApexMenuCoreOption> = options.filter { fixGroup(it) == group }

    /** Options changed away from the core default, for the header dot. */
    fun changedCount(
        options: List<ApexMenuCoreOption>,
        defaults: Map<String, String>,
    ): Int =
        options.count { option ->
            val default = defaults[option.key]
            default != null && default != option.current
        }
}
