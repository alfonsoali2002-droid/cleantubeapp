package com.example

import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.QualityCap
import com.example.data.preferences.VideoAspectRatio
import com.example.engine.AdBlockFilter
import com.example.engine.CleanTubeScripts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanTubeUnitTest {

    @Test
    fun `qualityCap defaults to Auto and caps all options at 1080p`() {
        assertEquals(QualityCap.AUTO, CleanTubeSettings().qualityCap)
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
    fun `adBlockFilter blocks ads while allowing google device sign-in and tv playback`() {
        assertTrue(
            AdBlockFilter.shouldBlockUrl(
                "googleads.g.doubleclick.net",
                "/pagead/id",
                "https://googleads.g.doubleclick.net/pagead/id"
            )
        )
        assertTrue(
            AdBlockFilter.shouldBlockUrl(
                "www.youtube.com",
                "/api/stats/ads",
                "https://www.youtube.com/api/stats/ads?v=123"
            )
        )
        assertTrue(
            AdBlockFilter.shouldBlockUrl(
                "www.youtube.com",
                "/get_midroll_info",
                "https://www.youtube.com/get_midroll_info?v=123"
            )
        )
        assertFalse(
            AdBlockFilter.shouldBlockUrl(
                "www.youtube.com",
                "/tv",
                "https://www.youtube.com/tv#/watch?v=dQw4w9WgXcQ"
            )
        )
        assertFalse(
            AdBlockFilter.shouldBlockUrl(
                "www.google.com",
                "/device",
                "https://www.google.com/device"
            )
        )
        assertFalse(
            AdBlockFilter.shouldBlockUrl(
                "accounts.google.com",
                "/v3/signin/identifier",
                "https://accounts.google.com/v3/signin/identifier"
            )
        )
    }

    @Test
    fun `bootstrapScript is strictly ES5 safe and configures XHR fetch ad stripping 1080p cap safe decoder and endscreen hiding`() {
        val defaults = CleanTubeSettings()
        assertTrue(defaults.rememberAspectRatio)
        assertFalse(defaults.showEndScreenCards)
        assertTrue(defaults.safeVideoDecoder)

        val script = CleanTubeScripts.buildBootstrapScript(
            CleanTubeSettings(
                adBlockEnabled = true,
                qualityCap = QualityCap.HD_1080P,
                aspectRatio = VideoAspectRatio.RATIO_16_9,
                rememberAspectRatio = true,
                showEndScreenCards = false,
                safeVideoDecoder = true
            )
        )
        assertTrue(script.contains("maxHeight: 1080"))
        assertTrue(script.contains("ytQualityToken: 'hd1080'"))
        assertTrue(script.contains("aspectRatio: '16_9'"))
        assertTrue(script.contains("showEndScreenCards: false"))
        assertTrue(script.contains("safeDecoder: true"))
        assertTrue(script.contains("snapEven"))
        assertTrue(script.contains("XMLHttpRequest.prototype.open"))
        assertTrue(script.contains("window.fetch"))
        assertTrue(script.contains("adPlacements"))
        assertTrue(script.contains("playerAds"))
        assertTrue(script.contains("adSlots"))
        assertTrue(script.contains("adSlotRenderer"))
        assertTrue(script.contains("applyEndScreenVisibility"))
        assertTrue(script.contains("cleantube-endscreen-css"))
        assertTrue(script.contains(".ytp-ce-element"))
        assertTrue(script.contains("ytlr-endscreen-renderer"))
        assertTrue(script.contains("background: transparent !important"))
        assertTrue(script.contains("transition-duration: 0.001ms !important"))

        // Strict ES5 checks for Android 6.0 (API 23) WebView compatibility
        assertFalse(script.contains("=>"))
        assertFalse(script.contains("const "))
        assertFalse(script.contains("let "))
        assertFalse(script.contains("?."))
        assertFalse(script.contains("Object.assign"))
        assertFalse(script.contains(".endsWith("))

        val pauseScript = CleanTubeScripts.pauseAndExitPlaybackScript()
        val blurScript = CleanTubeScripts.blurSidebarAndFocusContentScript()
        assertTrue(pauseScript.contains("v.pause()"))
        assertFalse(pauseScript.contains("=>"))
        assertTrue(blurScript.contains("ytlr-browse-renderer"))
        assertFalse(blurScript.contains("=>"))
    }
}
