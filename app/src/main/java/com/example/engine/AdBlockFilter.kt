package com.example.engine

import android.net.Uri

object AdBlockFilter {
    private val ALLOWED_AUTH_HOSTS = setOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "oauth2.googleapis.com"
    )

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
        "google-analytics.com",
        "googletagmanager.com",
        "www.googletagmanager.com"
    )

    private val BLOCKED_PATH_MARKERS = listOf(
        "/pagead/",
        "/ptracking",
        "/api/stats/ads",
        "/get_midroll_info",
        "/youtubei/v1/player/ad_break",
        "&adformat=",
        "&ad_type=",
        "adunit="
    )

    fun shouldBlock(uri: Uri?): Boolean {
        if (uri == null) return false
        return shouldBlockUrl(
            host = uri.host,
            encodedPath = uri.encodedPath,
            fullUrl = uri.toString()
        )
    }

    fun shouldBlockUrl(host: String?, encodedPath: String?, fullUrl: String): Boolean {
        val normalizedHost = host?.lowercase() ?: return false
        if (ALLOWED_AUTH_HOSTS.any { normalizedHost == it || normalizedHost.endsWith(".$it") }) {
            return false
        }
        val path = encodedPath?.lowercase().orEmpty()
        if (normalizedHost.endsWith("google.com") && path.startsWith("/device")) {
            return false
        }
        if (BLOCKED_HOSTS.any { normalizedHost == it || normalizedHost.endsWith(".$it") }) {
            return true
        }
        val full = fullUrl.lowercase()
        return BLOCKED_PATH_MARKERS.any { full.contains(it) }
    }
}
