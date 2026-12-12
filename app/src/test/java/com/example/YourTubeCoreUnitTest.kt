package com.example

import com.example.data.preferences.TvAspectRatio
import com.example.data.preferences.YourTubeTvSettings
import com.example.engine.AdBlockFilter
import com.example.engine.YourTubeTvScripts
import com.example.ui.player.isGoogleAuthOrDeviceUrl
import com.example.ui.player.isMainTvHomeUrl
import com.example.ui.player.isVideoWatchUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YourTubeCoreUnitTest {

    @Test
    fun `es5 scripts avoid ES6 syntax unsupported on Android 6 WebView`() {
        val scripts = listOf(
            YourTubeTvScripts.buildRuntimePatchScript(
                YourTubeTvSettings(
                    adFilterEnabled = true,
                    aspectRatio = TvAspectRatio.FILL,
                    showEndScreenCards = false
                )
            ),
            YourTubeTvScripts.buildEarlyEmeGuardScript(hasWidevineDrm = false),
            YourTubeTvScripts.pauseAndExitPlaybackScript(),
            YourTubeTvScripts.blurSidebarAndFocusContentScript()
        )
        scripts.forEach { script ->
            assertFalse(script.contains("=>"))
            assertFalse(script.contains("const "))
            assertFalse(script.contains("let "))
            assertTrue(script.contains("function()"))
        }
    }

    @Test
    fun `adblock filter blocks known ad endpoints and allows normal youtube tv urls`() {
        assertTrue(AdBlockFilter.shouldBlockUrl("https://googleads.g.doubleclick.net/pagead/id"))
        assertTrue(AdBlockFilter.shouldBlockUrl("https://www.youtube.com/api/stats/ads?foo=bar"))
        assertTrue(AdBlockFilter.shouldBlockUrl("https://www.youtube.com/pagead/viewthroughconversion/123"))
        assertFalse(AdBlockFilter.shouldBlockUrl("https://www.youtube.com/tv"))
        assertFalse(AdBlockFilter.shouldBlockUrl("https://i.ytimg.com/vi/abc123/hqdefault.jpg"))
    }

    @Test
    fun `tv navigation url classifiers support back button routing`() {
        assertTrue(isMainTvHomeUrl("https://www.youtube.com/tv"))
        assertTrue(isVideoWatchUrl("https://www.youtube.com/tv#/watch?v=dQw4w9WgXcQ"))
        assertFalse(isMainTvHomeUrl("https://www.youtube.com/tv#/watch?v=dQw4w9WgXcQ"))
        assertTrue(isGoogleAuthOrDeviceUrl("https://www.google.com/device"))
        assertTrue(isGoogleAuthOrDeviceUrl("https://accounts.google.com/o/oauth2/device/usercode"))
        assertFalse(isGoogleAuthOrDeviceUrl("https://www.youtube.com/tv"))
    }
}
