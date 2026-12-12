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
    fun `audioSyncOffset clamps to -500 to +500ms and snaps to 25ms steps`() {
        assertEquals(0, CleanTubeSettings().audioSyncOffsetMs)
        assertEquals(-500, CleanTubeSettings.clampAndSnapAudioSyncMs(-900))
        assertEquals(500, CleanTubeSettings.clampAndSnapAudioSyncMs(820))
        assertEquals(125, CleanTubeSettings.clampAndSnapAudioSyncMs(118))
        assertEquals(-75, CleanTubeSettings.clampAndSnapAudioSyncMs(-70))
        assertEquals(25, CleanTubeSettings.clampAndSnapAudioSyncMs(20))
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
    fun `bootstrapScript configures sync engine hardware codecs buffer live quality lock aspect ratio and endscreen cards`() {
        val defaultSettings = CleanTubeSettings()
        assertTrue(defaultSettings.rememberAspectRatio)
        assertTrue(defaultSettings.showEndScreenCards)

        val script = CleanTubeScripts.buildBootstrapScript(
            CleanTubeSettings(
                adBlockEnabled = true,
                forceSdr = true,
                qualityCap = QualityCap.HD_1080P,
                aspectRatio = VideoAspectRatio.RATIO_16_9,
                rememberAspectRatio = true,
                showEndScreenCards = false,
                audioSyncOffsetMs = -150,
                lockLiveQuality = true,
                hiddenSidebarItems = setOf(SidebarMenuItem.SHORTS, SidebarMenuItem.WATCH_LATER)
            )
        )
        assertTrue(script.contains("maxHeight: 1080"))
        assertTrue(script.contains("ytQualityToken: 'hd1080'"))
        assertTrue(script.contains("aspectRatio: '16_9'"))
        assertTrue(script.contains("rememberAspectRatio: true"))
        assertTrue(script.contains("showEndScreenCards: false"))
        assertTrue(script.contains("applyEndScreenVisibility"))
        assertTrue(script.contains("cleantube-endscreen-css"))
        assertTrue(script.contains(".ytp-ce-element"))
        assertTrue(script.contains("ytlr-endscreen-renderer"))
        assertTrue(script.contains("object-fit: contain"))
        assertTrue(script.contains("audioSyncOffsetMs: -150"))
        assertTrue(script.contains("lockLiveQuality: true"))
        assertTrue(script.contains("audioBufferMarginSeconds: 8"))
        assertTrue(script.contains("background: transparent !important"))
        assertTrue(script.contains("content-visibility: auto"))
        assertTrue(script.contains("backdrop-filter: none !important"))
        assertTrue(script.contains("addSourceBuffer"))
        assertTrue(script.contains("syncVideoFramesToAudioClock"))
        assertTrue(script.contains("maintainLiveBufferAndQuality"))
        assertTrue(script.contains("'shorts'"))
        assertTrue(script.contains("'watch_later'"))
        assertTrue(CleanTubeScripts.pauseAndExitPlaybackScript().contains("v.pause()"))
        assertTrue(CleanTubeScripts.blurSidebarAndFocusContentScript().contains("ytlr-browse-renderer"))
    }
}
