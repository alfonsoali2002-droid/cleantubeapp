package com.example

import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.QualityCap
import com.example.data.preferences.SidebarMenuItem
import com.example.data.preferences.VideoAspectRatio
import com.example.engine.CleanTubeScripts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanTubeUnitTest {

    @Test
    fun `qualityCap defaults to Auto and caps all options at 1080p`() {
        assertEquals(QualityCap.AUTO, CleanTubeSettings.defaultQualityCap())
        assertNull(QualityCap.AUTO.forceHeight)
        assertNull(QualityCap.AUTO.ytQualityToken)
        assertTrue(QualityCap.entries.all { it.maxHeight <= 1080 })
        assertFalse(QualityCap.entries.any { it.maxHeight > 1080 })
        assertEquals(QualityCap.HD_1080P, QualityCap.entries.first { it.forceHeight == 1080 })
        assertEquals(QualityCap.AUTO, QualityCap.fromStored("ULTRA_4K_60FPS"))
    }

    @Test
    fun `aspectRatio cycles through Fit Fill Zoom 16_9 and 4_3`() {
        val fit = VideoAspectRatio.FIT
        val fill = fit.next()
        val zoom = fill.next()
        val r169 = zoom.next()
        val r43 = r169.next()
        assertEquals(VideoAspectRatio.FILL_STRETCH, fill)
        assertEquals(VideoAspectRatio.ZOOM_CROP, zoom)
        assertEquals(VideoAspectRatio.RATIO_16_9, r169)
        assertEquals(VideoAspectRatio.RATIO_4_3, r43)
        assertEquals(VideoAspectRatio.FIT, r43.next())
    }

    @Test
    fun `sidebarMenuItem visibility toggles cleanly on CleanTubeSettings`() {
        val defaultSettings = CleanTubeSettings()
        assertTrue(SidebarMenuItem.entries.all { defaultSettings.isSidebarItemVisible(it) })

        val custom = defaultSettings.copy(
            hiddenSidebarItems = setOf(SidebarMenuItem.SHORTS, SidebarMenuItem.PLAYLISTS)
        )
        assertTrue(custom.isSidebarItemVisible(SidebarMenuItem.HOME))
        assertFalse(custom.isSidebarItemVisible(SidebarMenuItem.SHORTS))
        assertFalse(custom.isSidebarItemVisible(SidebarMenuItem.PLAYLISTS))
        assertTrue(custom.isSidebarItemVisible(SidebarMenuItem.WATCH_LATER))
    }

    @Test
    fun `bootstrapScript configures transparent titles aspectRatio 1080p cap and sidebar hiding`() {
        val script = CleanTubeScripts.buildBootstrapScript(
            CleanTubeSettings(
                adBlockEnabled = true,
                forceSdr = true,
                qualityCap = QualityCap.AUTO,
                aspectRatio = VideoAspectRatio.RATIO_16_9,
                hiddenSidebarItems = setOf(SidebarMenuItem.SHORTS, SidebarMenuItem.WATCH_LATER)
            )
        )
        assertTrue(script.contains("maxHeight: 1080"))
        assertTrue(script.contains("forceHeight: null"))
        assertTrue(script.contains("aspectRatio: '16_9'"))
        assertTrue(script.contains("background: transparent !important"))
        assertTrue(script.contains("'shorts'"))
        assertTrue(script.contains("'watch_later'"))
        assertTrue(CleanTubeScripts.pauseAndExitPlaybackScript().contains("v.pause()"))
        assertTrue(CleanTubeScripts.blurSidebarAndFocusContentScript().contains("ytlr-browse-renderer"))
    }
}
