package com.example.engine

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/**
 * Lightweight host and path filter for YouTube TV WebView network requests.
 * Avoids regex allocations and Android Uri stub issues on hot WebView resource threads
 * for Android 6.0 low-RAM performance.
 */
object AdBlockFilter {

    private val blockedHostSuffixes = arrayOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "imasdk.googleapis.com",
        "ads.youtube.com"
    )

    private val blockedYouTubePathFragments = arrayOf(
        "/api/stats/ads",
        "/api/stats/atr",
        "/pagead/",
        "/ptracking",
        "/get_midroll_info",
        "/youtubei/v1/player/ad_break"
    )

    private val emptyResponseBytes = ByteArray(0)

    fun shouldBlockUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val schemeEnd = url.indexOf("://")
        if (schemeEnd <= 0) return false
        val afterScheme = schemeEnd + 3
        val pathStart = url.indexOf('/', startIndex = afterScheme)
        val queryStart = url.indexOf('?', startIndex = afterScheme)

        val authorityEnd = when {
            pathStart != -1 && queryStart != -1 -> minOf(pathStart, queryStart)
            pathStart != -1 -> pathStart
            queryStart != -1 -> queryStart
            else -> url.length
        }

        val authority = url.substring(afterScheme, authorityEnd).lowercase()
        val portSep = authority.indexOf(':')
        val host = if (portSep != -1) authority.substring(0, portSep) else authority
        if (host.isEmpty()) return false

        for (suffix in blockedHostSuffixes) {
            if (host == suffix || host.endsWith(".$suffix")) {
                return true
            }
        }

        if (host.endsWith("youtube.com") || host.endsWith("youtu.be")) {
            val pathEnd = if (queryStart != -1 && queryStart > authorityEnd) queryStart else url.length
            val path = if (pathStart != -1 && pathStart < pathEnd) {
                url.substring(pathStart, pathEnd).lowercase()
            } else {
                ""
            }
            for (fragment in blockedYouTubePathFragments) {
                if (path.contains(fragment)) {
                    return true
                }
            }
        }
        return false
    }

    fun emptyBlockedResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            204,
            "No Content",
            emptyMap(),
            ByteArrayInputStream(emptyResponseBytes)
        )
    }
}
