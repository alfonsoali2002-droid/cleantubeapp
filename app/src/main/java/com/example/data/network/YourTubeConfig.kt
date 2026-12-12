package com.example.data.network

import com.example.BuildConfig

object YourTubeConfig {
    private const val PLACEHOLDER_API_KEY = "YOUR_YOUTUBE_API_KEY"
    private const val PLACEHOLDER_CLIENT_ID = "YOUR_GOOGLE_OAUTH_CLIENT_ID"
    private const val PLACEHOLDER_CLIENT_SECRET = "YOUR_GOOGLE_OAUTH_CLIENT_SECRET"

    val youtubeApiKey: String
        get() = BuildConfig.YOUTUBE_API_KEY
            .trim()
            .takeIf { it.isNotEmpty() && it != PLACEHOLDER_API_KEY }
            .orEmpty()

    val googleOAuthClientId: String
        get() = BuildConfig.GOOGLE_OAUTH_CLIENT_ID
            .trim()
            .takeIf { it.isNotEmpty() && it != PLACEHOLDER_CLIENT_ID }
            .orEmpty()

    val googleOAuthClientSecret: String
        get() = BuildConfig.GOOGLE_OAUTH_CLIENT_SECRET
            .trim()
            .takeIf { it.isNotEmpty() && it != PLACEHOLDER_CLIENT_SECRET }
            .orEmpty()

    val isYouTubeApiConfigured: Boolean
        get() = youtubeApiKey.isNotEmpty()

    val isOAuthConfigured: Boolean
        get() = googleOAuthClientId.isNotEmpty()
}
