package com.pheremsicario.apexrgs.lib.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlycastOptionsTest {
    @Test
    fun restartKeysNeverLivePushed() {
        assertTrue(FlycastOptions.isRestartRequired(FlycastOptions.HLE_BIOS))
        assertTrue(FlycastOptions.isRestartRequired(FlycastOptions.INTERNAL_RESOLUTION))
        assertTrue(FlycastOptions.isRestartRequired(FlycastOptions.PER_CONTENT_VMUS))
        assertTrue(FlycastOptions.isRestartRequired(FlycastOptions.THREADED_RENDERING))
        assertFalse(FlycastOptions.isRestartRequired(FlycastOptions.ALPHA_SORTING))
        assertFalse(FlycastOptions.isRestartRequired(FlycastOptions.ENABLE_DSP))
        assertFalse(FlycastOptions.isRestartRequired(FlycastOptions.DIGITAL_TRIGGERS))
    }

    @Test
    fun sanitizeDropsImpossibleKnownValuesKeepsUnknown() {
        val clean =
            FlycastOptions.sanitize(
                mapOf(
                    FlycastOptions.HLE_BIOS to "yes",
                    FlycastOptions.INTERNAL_RESOLUTION to "huge",
                    FlycastOptions.PER_CONTENT_VMUS to "VMU A1",
                    FlycastOptions.ALPHA_SORTING to "Per-Triangle",
                    FlycastOptions.DIGITAL_TRIGGERS to "On",
                    FlycastOptions.PORT1_SLOT2 to "Off",
                    "reicast_future_option" to "whatever",
                ),
                defaults = mapOf(FlycastOptions.HLE_BIOS to "enabled"),
            )
        assertEquals("enabled", clean[FlycastOptions.HLE_BIOS])
        assertEquals(
            FlycastOptions.ALPHA_PER_TRIANGLE,
            clean[FlycastOptions.ALPHA_SORTING],
        )
        assertEquals("enabled", clean[FlycastOptions.DIGITAL_TRIGGERS])
        assertEquals("None", clean[FlycastOptions.PORT1_SLOT2])
        assertFalse(FlycastOptions.INTERNAL_RESOLUTION in clean)
        assertEquals("VMU A1", clean[FlycastOptions.PER_CONTENT_VMUS])
        assertEquals("whatever", clean["reicast_future_option"])
    }

    @Test
    fun migrateSavedOptionsBeforeMergingWithProfileDefaults() {
        val saved =
            mapOf(
                "reicast_hle_bios" to "disabled",
                "flycast_hle_bios" to "enabled",
                "flycast_alpha_sorting" to "Per-Pixel",
                "flycast_anistropic_filtering" to "off",
                "flycast_skip_frame" to "enabled",
                "flycast_enable_purupuru" to "disabled",
                "flycast_force_windows_ce_mode" to "enabled",
            )
        val defaults = mapOf("reicast_anisotropic_filtering" to "4", "reicast_hle_bios" to "enabled")
        val clean = FlycastOptions.sanitize(defaults + FlycastOptions.migrateKeys(saved), defaults)
        assertEquals(
            mapOf(
                "reicast_hle_bios" to "disabled",
                "reicast_alpha_sorting" to "per-pixel (accurate)",
                "reicast_anisotropic_filtering" to "off",
                "reicast_auto_skip_frame" to "some",
                "reicast_device_port1_slot2" to "None",
            ),
            clean,
        )
    }

    @Test
    fun profilesFilterToAdvertisedVariables() {
        val advertised =
            mapOf(
                FlycastOptions.INTERNAL_RESOLUTION to listOf("640x480", "1280x960"),
                FlycastOptions.ALPHA_SORTING to
                    listOf(
                        FlycastOptions.ALPHA_PER_STRIP,
                        FlycastOptions.ALPHA_PER_TRIANGLE,
                    ),
            )
        val speed = FlycastOptions.profileDefaults(FlycastOptions.Profile.SPEED, advertised)
        assertEquals(
            listOf("640x480", FlycastOptions.ALPHA_PER_STRIP),
            speed.map { it.value },
        )
        val quality = FlycastOptions.profileDefaults(FlycastOptions.Profile.QUALITY, advertised)
        assertEquals("1280x960", quality.first().value)
    }

    @Test
    fun normalizeMapsLegacyAndMenuValuesToCoreStrings() {
        assertEquals(
            FlycastOptions.ALPHA_PER_STRIP,
            FlycastOptions.normalizeForCore(FlycastOptions.ALPHA_SORTING, "Per-Strip"),
        )
        assertEquals(
            FlycastOptions.ALPHA_PER_PIXEL,
            FlycastOptions.normalizeForCore(FlycastOptions.ALPHA_SORTING, "Per-Pixel"),
        )
        assertEquals(
            FlycastOptions.ALPHA_PER_TRIANGLE,
            FlycastOptions.normalizeForCore(
                FlycastOptions.ALPHA_SORTING,
                FlycastOptions.ALPHA_PER_TRIANGLE,
            ),
        )
        assertEquals(
            "enabled",
            FlycastOptions.normalizeForCore(FlycastOptions.DIGITAL_TRIGGERS, "On"),
        )
        assertEquals(
            "None",
            FlycastOptions.normalizeForCore(FlycastOptions.PORT1_SLOT2, "Off"),
        )
        assertEquals(
            "enabled",
            FlycastOptions.normalizeForCore(FlycastOptions.DIGITAL_TRIGGERS, "enabled"),
        )
    }

    @Test
    fun controllerAndVmuScreenKeysClassify() {
        assertTrue(FlycastOptions.isControllerKey(FlycastOptions.ANALOG_DEADZONE))
        assertTrue(FlycastOptions.isControllerKey("reicast_vmu1_screen_display"))
        assertTrue(FlycastOptions.isVmuScreenKey("reicast_vmu4_screen_opacity"))
        assertFalse(FlycastOptions.isVmuScreenKey("reicast_vmu5_screen_display"))
        assertEquals(
            "VMU screen overlay",
            FlycastOptions.curatedTitle("reicast_vmu2_screen_size_mult"),
        )
    }
}
