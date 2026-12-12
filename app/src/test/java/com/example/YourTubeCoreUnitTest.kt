package com.example

import com.example.data.model.SponsorCategory
import com.example.data.model.SponsorSegment
import com.example.data.repository.FormatUtils
import com.example.player.SponsorBlockEvaluator
import com.example.player.SponsorEvalResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YourTubeCoreUnitTest {

    @Test
    fun `parse ISO 8601 durations accurately`() {
        assertEquals(3862L, FormatUtils.parseIsoDurationToSeconds("PT1H4M22S"))
        assertEquals(253L, FormatUtils.parseIsoDurationToSeconds("PT4M13S"))
        assertEquals(58L, FormatUtils.parseIsoDurationToSeconds("PT58S"))
        assertEquals(0L, FormatUtils.parseIsoDurationToSeconds("P0D"))
    }

    @Test
    fun `format duration and view counts cleanly`() {
        assertEquals("1:04:22", FormatUtils.formatDurationSeconds(3862L))
        assertEquals("4:13", FormatUtils.formatDurationSeconds(253L))
        assertEquals("1.5M views", FormatUtils.formatViewCount("1500000"))
        assertEquals("42.0K views", FormatUtils.formatViewCount("42000"))
    }

    @Test
    fun `sponsorblock evaluator triggers auto skip once and manual skip for prompt categories`() {
        val evaluator = SponsorBlockEvaluator()
        val segments = listOf(
            SponsorSegment(
                uuid = "seg-sponsor",
                category = SponsorCategory.SPONSOR,
                startSec = 10f,
                endSec = 25f
            ),
            SponsorSegment(
                uuid = "seg-interaction",
                category = SponsorCategory.INTERACTION,
                startSec = 40f,
                endSec = 50f
            )
        )

        val autoCats = setOf(SponsorCategory.SPONSOR)
        val manualCats = setOf(SponsorCategory.INTERACTION)

        val firstEval = evaluator.evaluate(12_000L, segments, true, autoCats, manualCats)
        assertTrue(firstEval is SponsorEvalResult.AutoSkip)
        assertEquals(25_100L, (firstEval as SponsorEvalResult.AutoSkip).targetMs)

        // If user rewinds back into the same segment, it should prompt manual skip instead of auto-skip loop
        val secondEval = evaluator.evaluate(12_000L, segments, true, autoCats, manualCats)
        assertTrue(secondEval is SponsorEvalResult.PromptManualSkip)

        // Manual category prompts manual skip
        val interactionEval = evaluator.evaluate(42_000L, segments, true, autoCats, manualCats)
        assertTrue(interactionEval is SponsorEvalResult.PromptManualSkip)

        // Disabled SponsorBlock returns None
        val disabledEval = evaluator.evaluate(42_000L, segments, false, autoCats, manualCats)
        assertTrue(disabledEval is SponsorEvalResult.None)
    }
}
