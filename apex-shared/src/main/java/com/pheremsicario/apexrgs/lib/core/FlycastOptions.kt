package com.pheremsicario.apexrgs.lib.core

/**
 * Curated Flycast (Dreamcast) core-option knowledge.
 *
 * Keys/values verified against the pinned ARM64 Flycast option table.
 * Consumers must render/push only variables the running core
 * actually returned; this object supplies titles, help, restart
 * classification, value validation and profile defaults.
 * NAOMI/Atomiswave and cheat-browser support are out of scope:
 * no option here enables them.
 */
object FlycastOptions {
    const val HLE_BIOS = "reicast_hle_bios"
    const val INTERNAL_RESOLUTION = "reicast_internal_resolution"
    const val THREADED_RENDERING = "reicast_threaded_rendering"
    const val WIDESCREEN_CHEATS = "reicast_widescreen_cheats"
    const val REGION = "reicast_region"
    const val LANGUAGE = "reicast_language"
    const val CABLE_TYPE = "reicast_cable_type"
    const val BROADCAST = "reicast_broadcast"
    const val PER_CONTENT_VMUS = "reicast_per_content_vmus"
    const val ALPHA_SORTING = "reicast_alpha_sorting"

    const val ANISOTROPIC = "reicast_anisotropic_filtering"
    const val ENABLE_DSP = "reicast_enable_dsp"
    const val SKIP_FRAME = "reicast_auto_skip_frame"
    const val FRAME_SKIPPING = "reicast_frame_skipping"
    const val GDROM_FAST_LOADING = "reicast_gdrom_fast_loading"
    const val WIDESCREEN_HACK = "reicast_widescreen_hack"
    const val ANALOG_DEADZONE = "reicast_analog_stick_deadzone"
    const val TRIGGER_DEADZONE = "reicast_trigger_deadzone"
    const val DIGITAL_TRIGGERS = "reicast_digital_triggers"
    const val PORT1_SLOT2 = "reicast_device_port1_slot2"

    /** VMU screen overlay keys: reicast_vmu{1..4}_screen_*. */
    fun isVmuScreenKey(key: String): Boolean = Regex("reicast_vmu[1-4]_screen_.*").matches(key)

    fun isControllerKey(key: String): Boolean =
        key in setOf(ANALOG_DEADZONE, TRIGGER_DEADZONE, DIGITAL_TRIGGERS, PORT1_SLOT2) ||
            isVmuScreenKey(key)

    /**
     * Options that must never be pushed into a running core. They
     * persist and apply on next game start; the menu row labels
     * them "Applies next start" before the tap.
     */
    private val restartRequiredKeys =
        setOf(
            HLE_BIOS,
            INTERNAL_RESOLUTION,
            THREADED_RENDERING,
            WIDESCREEN_CHEATS,
            REGION,
            LANGUAGE,
            CABLE_TYPE,
            BROADCAST,
            PER_CONTENT_VMUS,
            PORT1_SLOT2,
        )

    fun isRestartRequired(key: String): Boolean = key in restartRequiredKeys

    private val curatedTitles =
        mapOf(
            HLE_BIOS to "HLE BIOS (off = your imported BIOS)",
            INTERNAL_RESOLUTION to "Internal resolution",
            THREADED_RENDERING to "Threaded rendering",
            WIDESCREEN_CHEATS to "Widescreen cheats",
            REGION to "Region",
            LANGUAGE to "Language",
            CABLE_TYPE to "Cable type",
            BROADCAST to "Broadcast standard",
            PER_CONTENT_VMUS to "VMU per game",
            ALPHA_SORTING to "Alpha sorting",
            ANISOTROPIC to "Anisotropic filtering",
            ENABLE_DSP to "DSP audio",
            SKIP_FRAME to "Automatic frame skipping",
            FRAME_SKIPPING to "Frame skipping",
            GDROM_FAST_LOADING to "Fast GD-ROM loading",
            WIDESCREEN_HACK to "Widescreen hack",
            ANALOG_DEADZONE to "Analog stick deadzone",
            TRIGGER_DEADZONE to "Trigger deadzone",
            DIGITAL_TRIGGERS to "Digital triggers (touch L/R)",
            PORT1_SLOT2 to "Controller 1 accessory (slot 2)",
        )

    fun curatedTitle(key: String): String? =
        curatedTitles[key] ?: when {
            isVmuScreenKey(key) -> "VMU screen overlay"
            else -> null
        }

    fun helpText(key: String): String? =
        when {
            key == HLE_BIOS ->
                "On boots without a BIOS (reios HLE). Off uses a BIOS you imported " +
                    "in Settings > BIOS. ApexRGS never bundles or downloads BIOS. " +
                    "Applies next start."
            key == INTERNAL_RESOLUTION ->
                "640x480 is native and fastest on this phone. Higher is sharper " +
                    "and heavier. Applies next start."
            key == THREADED_RENDERING ->
                "On is faster; turn off only for a game that glitches with it. " +
                    "Applies next start."
            key == PER_CONTENT_VMUS ->
                "VMU A1 gives each game its own VMU save. Changing it applies " +
                    "next start and can hide existing VMU saves."
            key == ALPHA_SORTING ->
                "per-strip is fastest, per-triangle is more correct, per-pixel " +
                    "is slowest and most correct."
            key == ANISOTROPIC -> "Higher sharpens textures at an angle, small cost."
            key == ENABLE_DSP -> "On matches real audio; off is faster with simpler sound."
            key == SKIP_FRAME || key == FRAME_SKIPPING ->
                "Skips frames for speed at the cost of smoothness."
            key == GDROM_FAST_LOADING -> "Faster loading; a few games need real timing."
            key == WIDESCREEN_HACK -> "Stretches 3D to widescreen; HUDs can distort."
            key == DIGITAL_TRIGGERS ->
                "Touch L/R send full trigger pulls. Racing games cannot feather " +
                    "the triggers with touch controls yet."
            key == PORT1_SLOT2 -> "Choose Purupuru for rumble, VMU for memory or None. Applies next start."
            isVmuScreenKey(key) -> "Shows the VMU LCD on screen. Off by default."
            isRestartRequired(key) -> "Applies next start."
            else -> null
        }

    /**
     * Validate values for known keys. Unknown Flycast keys pass
     * through untouched so a menu change to an extra option
     * survives relaunch; known keys with impossible values fall
     * back to [defaults] or drop.
     */
    fun sanitize(
        variables: Map<String, String>,
        defaults: Map<String, String> = emptyMap(),
    ): Map<String, String> {
        val clean = linkedMapOf<String, String>()
        for ((key, rawValue) in variables) {
            val value = normalizeForCore(key, rawValue)
            val valid = isValidValue(key, value)
            when {
                valid -> clean[key] = value
                defaults[key]
                    ?.let { normalizeForCore(key, it) }
                    ?.takeIf { isValidValue(key, it) } != null ->
                    clean[key] = normalizeForCore(key, defaults.getValue(key))
            }
        }
        return clean
    }

    /** Explicit core keys take precedence over preferences saved by earlier Dreamcast builds. */
    internal fun migrateKeys(saved: Map<String, String>): Map<String, String> {
        val current = saved.filterKeys { !it.startsWith("flycast_") }.toMutableMap()
        for ((key, value) in saved) {
            if (!key.startsWith("flycast_")) continue
            val target =
                when (key) {
                    "flycast_anistropic_filtering" -> ANISOTROPIC
                    "flycast_skip_frame" -> SKIP_FRAME
                    "flycast_enable_purupuru" -> PORT1_SLOT2
                    "flycast_force_windows_ce_mode" -> continue
                    else -> "reicast_" + key.removePrefix("flycast_")
                }
            current.getOrPut(target) { value }
        }
        return current
    }

    /** Translate legacy display labels and switches to the core's raw option values. */
    fun normalizeForCore(
        key: String,
        value: String,
    ): String =
        when (key) {
            ALPHA_SORTING ->
                when (value) {
                    "Per-Strip" -> ALPHA_PER_STRIP
                    "Per-Triangle" -> ALPHA_PER_TRIANGLE
                    "Per-Pixel" -> ALPHA_PER_PIXEL
                    else -> value
                }
            SKIP_FRAME ->
                when (value) {
                    "enabled", "On" -> "some"
                    "Off" -> "disabled"
                    else -> value
                }
            PORT1_SLOT2 ->
                when (value) {
                    "enabled", "On" -> "Purupuru"
                    "disabled", "Off" -> "None"
                    else -> value
                }
            DIGITAL_TRIGGERS ->
                when (value) {
                    "On" -> "enabled"
                    "Off" -> "disabled"
                    else -> value
                }
            else -> value
        }

    const val ALPHA_PER_STRIP = "per-strip (fast, least accurate)"
    const val ALPHA_PER_TRIANGLE = "per-triangle (normal)"
    const val ALPHA_PER_PIXEL = "per-pixel (accurate)"

    fun isValidValue(
        key: String,
        value: String,
    ): Boolean =
        when (key) {
            HLE_BIOS, THREADED_RENDERING, WIDESCREEN_CHEATS, ENABLE_DSP,
            GDROM_FAST_LOADING, WIDESCREEN_HACK, DIGITAL_TRIGGERS,
            -> value in setOf("enabled", "disabled")
            INTERNAL_RESOLUTION ->
                Regex("\\d{3,4}x\\d{3,4}").matches(value)
            PER_CONTENT_VMUS -> value in setOf("disabled", "VMU A1", "All VMUs")
            ALPHA_SORTING -> value in setOf(ALPHA_PER_STRIP, ALPHA_PER_TRIANGLE, ALPHA_PER_PIXEL)
            ANISOTROPIC -> value in setOf("off", "2", "4", "8", "16")
            PORT1_SLOT2 -> value in setOf("VMU", "Purupuru", "None")
            SKIP_FRAME -> value in setOf("disabled", "some", "more")
            FRAME_SKIPPING -> value in setOf("disabled", "1", "2", "3", "4", "5", "6")
            else -> true
        }

    enum class Profile { SPEED, BALANCED, QUALITY }

    /**
     * Performance-profile defaults, filtered to advertised
     * variables when known. Explicit player options win later in
     * CoreVariablesManager.
     */
    fun profileDefaults(
        profile: Profile,
        advertised: Map<String, List<String>>? = null,
    ): List<CoreVariable> {
        val wanted =
            when (profile) {
                Profile.SPEED ->
                    listOf(
                        INTERNAL_RESOLUTION to "640x480",
                        ALPHA_SORTING to ALPHA_PER_STRIP,
                        ANISOTROPIC to "2",
                        ENABLE_DSP to "disabled",
                        THREADED_RENDERING to "enabled",
                        SKIP_FRAME to "some",
                    )
                Profile.BALANCED ->
                    listOf(
                        INTERNAL_RESOLUTION to "640x480",
                        ALPHA_SORTING to ALPHA_PER_TRIANGLE,
                        ANISOTROPIC to "4",
                        ENABLE_DSP to "enabled",
                        THREADED_RENDERING to "enabled",
                    )
                Profile.QUALITY ->
                    listOf(
                        INTERNAL_RESOLUTION to "1280x960",
                        ALPHA_SORTING to ALPHA_PER_TRIANGLE,
                        ANISOTROPIC to "8",
                        ENABLE_DSP to "enabled",
                        THREADED_RENDERING to "enabled",
                    )
            }
        return wanted.mapNotNull { (key, value) ->
            val values = advertised?.get(key)
            when {
                advertised == null -> CoreVariable(key, value)
                values == null -> null
                value in values -> CoreVariable(key, value)
                else -> null
            }
        }
    }
}
