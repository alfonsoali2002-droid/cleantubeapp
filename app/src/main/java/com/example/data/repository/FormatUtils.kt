package com.example.data.repository

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object FormatUtils {

    /**
     * Parses ISO-8601 durations returned by YouTube Data API v3 (e.g., "PT1H04M22S", "PT4M13S", "PT58S")
     * into total seconds. Returns 0L for "P0D" (live streams) or malformed values.
     */
    fun parseIsoDurationToSeconds(iso: String): Long {
        if (iso.isBlank() || iso == "P0D") return 0L
        var hours = 0L
        var minutes = 0L
        var seconds = 0L
        var days = 0L

        val regex = Regex("""P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?""")
        val match = regex.matchEntire(iso.trim()) ?: return 0L
        days = match.groupValues[1].toLongOrNull() ?: 0L
        hours = match.groupValues[2].toLongOrNull() ?: 0L
        minutes = match.groupValues[3].toLongOrNull() ?: 0L
        seconds = match.groupValues[4].toLongOrNull() ?: 0L
        return days * 86400L + hours * 3600L + minutes * 60L + seconds
    }

    fun formatDurationSeconds(totalSeconds: Long): String {
        if (totalSeconds <= 0L) return ""
        val h = totalSeconds / 3600L
        val m = (totalSeconds % 3600L) / 60L
        val s = totalSeconds % 60L
        return if (h > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    fun formatDurationMs(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000L
        return formatDurationSeconds(totalSec).ifEmpty { "0:00" }
    }

    fun formatViewCount(rawCount: String): String {
        val count = rawCount.toLongOrNull() ?: return ""
        return when {
            count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB views", count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(Locale.US, "%.1fM views", count / 1_000_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK views", count / 1_000.0)
            else -> "$count views"
        }
    }

    fun formatSubscribers(rawCount: String): String {
        val count = rawCount.toLongOrNull() ?: return ""
        return when {
            count >= 1_000_000L -> String.format(Locale.US, "%.2fM subscribers", count / 1_000_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK subscribers", count / 1_000.0)
            else -> "$count subscribers"
        }
    }

    fun formatRelativeDate(isoTimestamp: String): String {
        if (isoTimestamp.isBlank()) return ""
        val millis = runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.parse(isoTimestamp)?.time
        }.getOrNull() ?: return ""

        val diffSec = abs(System.currentTimeMillis() - millis) / 1000L
        return when {
            diffSec < 3600L -> "${(diffSec / 60L).coerceAtLeast(1L)}m ago"
            diffSec < 86400L -> "${diffSec / 3600L}h ago"
            diffSec < 2_592_000L -> "${diffSec / 86400L}d ago"
            diffSec < 31_536_000L -> "${diffSec / 2_592_000L}mo ago"
            else -> "${diffSec / 31_536_000L}y ago"
        }
    }
}
