package com.pheremsicario.apexrgs.lib.core

import android.content.SharedPreferences
import com.pheremsicario.apexrgs.lib.controller.ControllerTypePrefs
import com.pheremsicario.apexrgs.lib.library.CoreID
import com.pheremsicario.apexrgs.lib.library.SystemCoreConfig
import com.pheremsicario.apexrgs.lib.library.SystemID
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CoreVariablesManager(
    private val sharedPreferences: Lazy<SharedPreferences>,
) {
    suspend fun getOptionsForCore(
        systemID: SystemID,
        systemCoreConfig: SystemCoreConfig,
        gameKey: String? = null,
    ): List<CoreVariable> {
        val defaultMap = convertCoreVariablesToMap(systemCoreConfig.defaultSettings)
        val custom = convertCoreVariablesToMap(retrieveCustomCoreVariables(systemID, systemCoreConfig))
        // PPSSPP uses the same number for a fixed skip and the automatic limit. A saved
        // choice in either field must not accidentally enable fixed skipping from the preset.
        val defaults =
            if (systemCoreConfig.coreID == CoreID.PPSSPP &&
                PSP_AUTO in defaultMap &&
                PSP_SKIP in defaultMap &&
                (PSP_AUTO in custom || PSP_SKIP in custom)
            ) {
                defaultMap + mapOf(PSP_AUTO to "disabled", PSP_SKIP to "disabled")
            } else {
                defaultMap
            }
        val merged =
            if (systemCoreConfig.coreID == CoreID.FLYCAST) {
                defaults + FlycastOptions.migrateKeys(custom)
            } else {
                defaults + custom
            }
        // Play! exposes exactly three variables. Saved cv_ps2_* keys
        // from older builds/menus can carry unknown keys or values
        // the core never advertised (booleans stored as
        // enabled/disabled); handing those to the native core at
        // load, during GS boot, is unforced risk. Whitelist keys
        // and values, fall back to defaults for anything invalid.
        val options =
            when (systemCoreConfig.coreID) {
                CoreID.PLAY -> sanitizePlayVariables(merged)
                // Validate known PCSX keys/values; unknown extra keys
                // pass through so menu changes survive relaunch. A
                // saved explicit DRC=disabled is valid and respected:
                // it is indistinguishable from a default persisted by
                // the old options screen, so it is never silently
                // flipped -- the DRC row is first in the menu with
                // help text instead. No saved value = new enabled
                // default from GameSystem.
                CoreID.PCSX_REARMED ->
                    PcsxRearmedOptions.withPadType(
                        PcsxRearmedOptions.sanitize(merged, defaultMap),
                        resolveSelectedPadName(systemID, systemCoreConfig, gameKey),
                    )
                CoreID.FLYCAST -> FlycastOptions.sanitize(merged, defaultMap)
                else -> merged
            }
        if (systemCoreConfig.coreID == CoreID.DOLPHIN) {
            val raw = options[DOLPHIN_SCALE].orEmpty().trim()
            val scale = raw.removePrefix("x").takeWhile { it.isDigit() }.toIntOrNull()
            // Migrate old display-label values and reject invalid or excessively large render targets.
            return convertMapToCoreVariables(options + (DOLPHIN_SCALE to (scale?.coerceIn(1, 3) ?: 1).toString()))
        }
        return convertMapToCoreVariables(options)
    }

    /**
     * Port-1 pad selected for this game (per-game choice, then
     * legacy system choice, then the system default), resolved
     * with the identical preference keys the Controller tab
     * writes. PCSX ReARMed's pad1type/pad2type core options win
     * over the frontend device selection, so the selected pad is
     * injected into the load/resume variables by withPadType,
     * overriding any saved system-scoped cv_psx_*pad1type. It is
     * never persisted back: a cv_ value would leak one game's
     * pad into every PS1 game.
     */
    private suspend fun resolveSelectedPadName(
        systemID: SystemID,
        systemCoreConfig: SystemCoreConfig,
        gameKey: String?,
    ): String? =
        withContext(Dispatchers.IO) {
            val offered =
                systemCoreConfig.controllerConfigs[0].orEmpty().map { it.name }
            if (offered.isEmpty()) {
                null
            } else {
                val prefs = sharedPreferences.get()
                val perGameName =
                    gameKey?.let {
                        prefs.getString(
                            ControllerTypePrefs.gameSharedPreferencesId(
                                systemID.dbname,
                                systemCoreConfig.coreID.coreName,
                                0,
                                it,
                            ),
                            null,
                        )
                    }
                val legacyName =
                    prefs.getString(
                        ControllerTypePrefs.sharedPreferencesId(
                            systemID.dbname,
                            systemCoreConfig.coreID.coreName,
                            0,
                        ),
                        null,
                    )
                ControllerTypePrefs.pickName(offered, perGameName, legacyName)
            }
        }

    private fun convertMapToCoreVariables(variablesMap: Map<String, String>): List<CoreVariable> =
        variablesMap.entries.map {
            CoreVariable(it.key, it.value)
        }

    private fun convertCoreVariablesToMap(coreVariables: List<CoreVariable>): Map<String, String> =
        coreVariables.associate {
            it.key to it.value
        }

    private suspend fun retrieveCustomCoreVariables(
        systemID: SystemID,
        systemCoreConfig: SystemCoreConfig,
    ): List<CoreVariable> =
        withContext(Dispatchers.IO) {
            // Any option saved for this system reloads, not just the
            // whitelisted exposed settings: the rail menu surfaces
            // every option the core exposes, and a change there must
            // survive relaunch. Keys are system-scoped by prefix.
            val prefix = computeSharedPreferencesPrefix(systemID.dbname)
            sharedPreferences
                .get()
                .all
                .filter { it.key.startsWith(prefix) }
                .mapNotNull { (key, value) ->
                    val result =
                        when (value) {
                            is Boolean -> if (value) "enabled" else "disabled"
                            is String -> value
                            else -> return@mapNotNull null
                        }
                    CoreVariable(computeOriginalKey(key, systemID.dbname), result)
                }
        }

    companion object {
        /** Valid Play! libretro variables and values, per upstream core. */
        internal fun sanitizePlayVariables(variables: Map<String, String>): Map<String, String> {
            val clean = linkedMapOf<String, String>()
            variables["play_res_multi"]
                ?.takeIf { it in setOf("1x", "2x", "4x", "8x") }
                ?.let { clean["play_res_multi"] = it }
            variables["play_presentation_mode"]
                ?.takeIf { it in setOf("Fit Screen", "Fill Screen", "Original Size") }
                ?.let { clean["play_presentation_mode"] = it }
            when (variables["play_bilinear_filtering"]) {
                "true", "enabled" -> clean["play_bilinear_filtering"] = "true"
                "false", "disabled" -> clean["play_bilinear_filtering"] = "false"
            }
            return clean
        }

        private const val DOLPHIN_SCALE = "dolphin_efb_scale"
        private const val PSP_AUTO = "ppsspp_auto_frameskip"
        private const val PSP_SKIP = "ppsspp_frameskip"
        private const val RETRO_OPTION_PREFIX = "cv"

        fun computeSharedPreferenceKey(
            retroVariableName: String,
            systemID: String,
        ): String = "${computeSharedPreferencesPrefix(systemID)}$retroVariableName"

        fun computeOriginalKey(
            sharedPreferencesKey: String,
            systemID: String,
        ): String = sharedPreferencesKey.replace(computeSharedPreferencesPrefix(systemID), "")

        private fun computeSharedPreferencesPrefix(systemID: String): String = "${RETRO_OPTION_PREFIX}_${systemID}_"
    }
}
