package com.example.engine

import androidx.core.net.toUri
import com.example.data.preferences.InterfaceMode
import java.net.URLEncoder

object YouTubeUrlParser {
    private val VIDEO_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")

    fun extractVideoId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        if (VIDEO_ID_REGEX.matches(trimmed)) return trimmed

        val normalized = if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://") &&
            (trimmed.contains("youtube.com") || trimmed.contains("youtu.be"))
        ) {
            "https://$trimmed"
        } else {
            trimmed
        }

        val uri = runCatching { normalized.toUri() }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null

        if (host.contains("youtu.be")) {
            val id = uri.pathSegments.firstOrNull()
            return id?.takeIf { VIDEO_ID_REGEX.matches(it) }
        }

        if (host.contains("youtube.com") || host.contains("youtube-nocookie.com")) {
            uri.getQueryParameter("v")?.takeIf { VIDEO_ID_REGEX.matches(it) }?.let { return it }

            val fragment = uri.fragment
            if (!fragment.isNullOrBlank()) {
                val fragUri = runCatching { "https://dummy.local/$fragment".toUri() }.getOrNull()
                fragUri?.getQueryParameter("v")?.takeIf { VIDEO_ID_REGEX.matches(it) }?.let {
                    return it
                }
            }

            val segments = uri.pathSegments
            if (segments.size >= 2 && segments[0] in listOf("shorts", "live", "embed", "v")) {
                val candidate = segments[1]
                if (VIDEO_ID_REGEX.matches(candidate)) return candidate
            }
        }
        return null
    }

    fun buildWatchUrl(
        videoId: String,
        mode: InterfaceMode,
        resumeSeconds: Long = 0L
    ): String {
        val timeParam = if (resumeSeconds > 5L) "&t=${resumeSeconds}s" else ""
        return when (mode) {
            InterfaceMode.TV_LEANBACK -> "https://www.youtube.com/tv#/watch?v=$videoId$timeParam"
            InterfaceMode.MOBILE_CLEAN -> "https://m.youtube.com/watch?v=$videoId$timeParam"
        }
    }

    fun buildSearchUrl(query: String, mode: InterfaceMode): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return when (mode) {
            InterfaceMode.TV_LEANBACK -> "https://www.youtube.com/tv#/results?search_query=$encoded"
            InterfaceMode.MOBILE_CLEAN -> "https://m.youtube.com/results?search_query=$encoded"
        }
    }
}
