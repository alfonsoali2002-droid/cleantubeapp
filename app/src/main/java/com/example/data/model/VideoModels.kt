package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class PlaybackSourceType {
    EXO_AUTHORIZED_STREAM,
    YOUTUBE_OFFICIAL_EMBED
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit Screen"),
    FILL("Fill (Crop)"),
    ZOOM("Zoom"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

enum class VideoQualityCap(val label: String, val maxHeight: Int) {
    AUTO("Auto", Int.MAX_VALUE),
    UHD_4K("2160p (4K)", 2160),
    FHD_1080("1080p HD", 1080),
    HD_720("720p HD", 720),
    SD_480("480p SD", 480),
    SD_360("360p", 360)
}

enum class SponsorCategory(
    val apiKey: String,
    val displayName: String,
    val colorHex: Long
) {
    SPONSOR("sponsor", "Sponsor", 0xFF00D400),
    INTRO("intro", "Intro / Intermission", 0xFF00FFFF),
    OUTRO("outro", "Outro / Endcards", 0xFF0202ED),
    SELF_PROMO("selfpromo", "Self-Promotion", 0xFFFFFF00),
    INTERACTION("interaction", "Subscribe Reminder", 0xFFCC00FF),
    PREVIEW("preview", "Preview / Recap", 0xFF008FD6),
    FILLER("filler", "Filler / Tangent", 0xFF7300FF),
    MUSIC_OFFTOPIC("music_offtopic", "Non-Music Section", 0xFFFF9900);

    val color: Color get() = Color(colorHex)

    companion object {
        fun fromApiKey(key: String): SponsorCategory? =
            entries.firstOrNull { it.apiKey.equals(key, ignoreCase = true) }
    }
}

data class VideoItem(
    val id: String,
    val title: String,
    val channelId: String,
    val channelTitle: String,
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String,
    val durationText: String = "",
    val durationSeconds: Long = 0L,
    val viewCountText: String = "",
    val publishedAtText: String = "",
    val description: String = "",
    val isLive: Boolean = false,
    val streamUrl: String? = null,
    val sourceType: PlaybackSourceType = if (!streamUrl.isNullOrBlank()) {
        PlaybackSourceType.EXO_AUTHORIZED_STREAM
    } else {
        PlaybackSourceType.YOUTUBE_OFFICIAL_EMBED
    },
    val resumePositionMs: Long = 0L
)

data class ChannelItem(
    val id: String,
    val title: String,
    val handle: String = "",
    val description: String = "",
    val avatarUrl: String = "",
    val bannerUrl: String = "",
    val subscriberCountText: String = "",
    val videoCountText: String = "",
    val isSubscribed: Boolean = false
)

data class PlaylistItem(
    val id: String,
    val title: String,
    val description: String = "",
    val thumbnailUrl: String = "",
    val itemCount: Int = 0,
    val channelTitle: String = "",
    val isLocalOnly: Boolean = false
)

data class SponsorSegment(
    val uuid: String,
    val category: SponsorCategory,
    val startSec: Float,
    val endSec: Float,
    val actionType: String = "skip",
    val votes: Int = 0
) {
    val startMs: Long get() = (startSec * 1000f).toLong()
    val endMs: Long get() = (endSec * 1000f).toLong()
}

data class TrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Int = 0,
    val isSelected: Boolean = false
)

data class GoogleAccountSummary(
    val accountId: String,
    val email: String,
    val displayName: String,
    val avatarUrl: String,
    val isActive: Boolean,
    val isPremiumDeclared: Boolean,
    val tokenExpiresAtMs: Long
)
