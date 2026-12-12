package com.example

import com.example.data.preferences.TvAspectRatio
import com.example.data.preferences.YourTubeTvSettings
import com.example.engine.AdBlockFilter
import com.example.engine.YourTubeTvScripts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YourTubeCoreUnitTest {

    @Test
    fun `es5 runtime script avoids ES6 syntax unsupported on legacy Android 6 WebView`() {
        val script = YourTubeTvScripts.buildRuntimePatchScript(
            YourTubeTvSettings(
                adFilterEnabled = true,
                aspectRatio = TvAspectRatio.FILL,
                showEndScreenCards = false
            )
        )
        assertFalse(script.contains("=>"))
        assertFalse(script.contains("const "))
        assertFalse(script.contains("let "))
        assertTrue(script.contains("function()"))
        assertTrue(script.contains("var "))

        val emeGuard = YourTubeTvScripts.buildEarlyEmeGuardScript(hasWidevineDrm = false)
        assertFalse(emeGuard.contains("=>"))
        assertFalse(emeGuard.contains("const "))
        assertFalse(emeGuard.contains("let "))
        assertTrue(emeGuard.contains("requestMediaKeySystemAccess"))
    }

    @Test
    fun `adblock filter blocks known ad endpoints and allows normal youtube tv urls`() {
        assertTrue(AdBlockFilter.shouldBlockUrl("https://googleads.g.doubleclick.net/pagead/id"))
        assertTrue(AdBlockFilter.shouldBlockUrl("https://www.youtube.com/api/stats/ads?foo=bar"))
        assertTrue(AdBlockFilter.shouldBlockUrl("https://www.youtube.com/pagead/viewthroughconversion/123"))
        assertFalse(AdBlockFilter.shouldBlockUrl("https://www.youtube.com/tv"))
        assertFalse(AdBlockFilter.shouldBlockUrl("https://i.ytimg.com/vi/abc123/hqdefault.jpg"))
    }
}
