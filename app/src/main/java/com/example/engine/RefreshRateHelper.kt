package com.example.engine

import android.app.Activity
import android.os.Build
import android.view.Display
import kotlin.math.abs

object RefreshRateHelper {
    @Suppress("DEPRECATION")
    fun applyPreferredRefreshRate(activity: Activity?, targetFps: Float, enabled: Boolean) {
        if (activity == null) return
        val window = activity.window ?: return
        val params = window.attributes

        if (!enabled || targetFps <= 0f) {
            var changed = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && params.preferredDisplayModeId != 0) {
                params.preferredDisplayModeId = 0
                changed = true
            }
            if (params.preferredRefreshRate != 0f) {
                params.preferredRefreshRate = 0f
                changed = true
            }
            if (changed) {
                window.attributes = params
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                activity.windowManager?.defaultDisplay
            }
            val currentMode = display?.mode
            val modes = display?.supportedModes
            if (currentMode != null && modes != null && modes.isNotEmpty()) {
                val sameResolutionModes = modes.filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                val candidates = if (sameResolutionModes.isNotEmpty()) sameResolutionModes else modes.toList()
                val bestMode = candidates.minByOrNull { mode ->
                    val diff = abs(mode.refreshRate - targetFps)
                    val isMultiple = abs(mode.refreshRate - targetFps * 2f) < 0.2f
                    if (isMultiple) diff * 0.25f else diff
                }
                if (bestMode != null) {
                    if (params.preferredDisplayModeId != bestMode.modeId) {
                        params.preferredDisplayModeId = bestMode.modeId
                        window.attributes = params
                    }
                    return
                }
            }
        }

        // Android 5.0 - 5.1 (API 21-22) fallback
        if (params.preferredRefreshRate != targetFps) {
            params.preferredRefreshRate = targetFps
            window.attributes = params
        }
    }
}
