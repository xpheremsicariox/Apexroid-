package com.pheremsicario.apexrgs.lib.game

import com.pheremsicario.apexrgs.lib.library.CoreID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLoaderFlycastRouteTest {
    @Test
    fun flycastManifestFormatsCacheRoute() {
        assertTrue(flycastRequiresCacheRoute(CoreID.FLYCAST, "game.cue"))
        assertTrue(flycastRequiresCacheRoute(CoreID.FLYCAST, "game.GDI"))
        assertTrue(flycastRequiresCacheRoute(CoreID.FLYCAST, "discs.m3u"))
    }

    @Test
    fun flycastSingleFileFormatsKeepDirectLoad() {
        assertFalse(flycastRequiresCacheRoute(CoreID.FLYCAST, "game.cdi"))
        assertFalse(flycastRequiresCacheRoute(CoreID.FLYCAST, "game.chd"))
    }

    @Test
    fun otherCoresUnaffected() {
        assertFalse(flycastRequiresCacheRoute(CoreID.PCSX_REARMED, "game.cue"))
        assertFalse(flycastRequiresCacheRoute(CoreID.PLAY, "game.cue"))
    }
}
