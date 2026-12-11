package com.example.engine

import android.net.Uri

object AdBlockFilter {
    private val BLOCKED_HOSTS = setOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "ade.googlesyndication.com",
        "s0.2mdn.net",
        "www.google-analytics.com",
        "ssl.google-analytics.com",
        "google-analytics.com"
    )

    private val BLOCKED_PATH_MARKERS = listOf(
        "/pagead/",
        "/ptracking",
        "/api/stats/ads",
        "/api/stats/atr",
        "/get_midroll_info",
        "/youtubei/v1/player/ad_break",
        "/youtubei/v1/log_event",
        "&adformat=",
        "&ad_type=",
        "adunit="
    )

    fun shouldBlock(uri: Uri?): Boolean {
        if (uri == null) return false
        val host = uri.host?.lowercase() ?: return false
        if (BLOCKED_HOSTS.any { host == it || host.endsWith(".$it") }) {
            return true
        }
        val full = uri.toString().lowercase()
        return BLOCKED_PATH_MARKERS.any { full.contains(it) }
    }
}
