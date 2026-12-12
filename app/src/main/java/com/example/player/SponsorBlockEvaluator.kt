package com.example.player

import com.example.data.model.SponsorCategory
import com.example.data.model.SponsorSegment

sealed interface SponsorEvalResult {
    data object None : SponsorEvalResult
    data class AutoSkip(val segment: SponsorSegment, val targetMs: Long) : SponsorEvalResult
    data class PromptManualSkip(val segment: SponsorSegment) : SponsorEvalResult
}

class SponsorBlockEvaluator {
    private val autoSkippedUuids = mutableSetOf<String>()

    fun reset() {
        autoSkippedUuids.clear()
    }

    fun markHandled(uuid: String) {
        autoSkippedUuids.add(uuid)
    }

    fun evaluate(
        positionMs: Long,
        segments: List<SponsorSegment>,
        sponsorBlockEnabled: Boolean,
        autoSkipCategories: Set<SponsorCategory>,
        manualSkipCategories: Set<SponsorCategory>
    ): SponsorEvalResult {
        if (!sponsorBlockEnabled || segments.isEmpty() || positionMs < 0L) {
            return SponsorEvalResult.None
        }

        val activeSegment = segments.firstOrNull { seg ->
            positionMs in seg.startMs until (seg.endMs - 300L).coerceAtLeast(seg.startMs + 100L)
        } ?: return SponsorEvalResult.None

        if (activeSegment.category in autoSkipCategories && activeSegment.uuid !in autoSkippedUuids) {
            autoSkippedUuids.add(activeSegment.uuid)
            return SponsorEvalResult.AutoSkip(
                segment = activeSegment,
                targetMs = activeSegment.endMs + 100L
            )
        }

        if (activeSegment.category in manualSkipCategories || activeSegment.category in autoSkipCategories) {
            return SponsorEvalResult.PromptManualSkip(activeSegment)
        }

        return SponsorEvalResult.None
    }
}
