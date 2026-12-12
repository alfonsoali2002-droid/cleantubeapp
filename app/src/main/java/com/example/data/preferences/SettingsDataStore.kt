package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cleanTubeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cleantube_tv_settings"
)

/**
 * Video quality options capped at 1080p Full HD max.
 * AUTO lets YouTube adapt normally up to 1080p when supported by the device.
 */
enum class QualityCap(
    val maxHeight: Int,
    val forceHeight: Int?,
    val ytQualityToken: String?
) {
    AUTO(1080, null, null),
    HD_1080P(1080, 1080, "hd1080"),
    HD_720P(720, 720, "hd720"),
    SD_480P(480, 480, "large"),
    SD_360P(360, 360, "medium");

    companion object {
        fun fromStored(raw: String?): QualityCap = when (raw) {
            "HD_1080P" -> HD_1080P
            "HD_720P", "SMOOTH_720P" -> HD_720P
            "SD_480P" -> SD_480P
            "SD_360P" -> SD_360P
            else -> AUTO
        }
    }
}

enum class VideoAspectRatio(val label: String, val cssMode: String) {
    FIT("Fit (Original)", "fit"),
    FILL_STRETCH("Fill / Stretch", "fill"),
    ZOOM_CROP("Zoom (Crop)", "zoom"),
    RATIO_16_9("16:9", "16_9"),
    RATIO_4_3("4:3", "4_3");

    fun next(): VideoAspectRatio = entries[(ordinal + 1) % entries.size]
}

data class CleanTubeSettings(
    val adBlockEnabled: Boolean = true,
    val qualityCap: QualityCap = QualityCap.AUTO,
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.FIT,
    val rememberAspectRatio: Boolean = true,
    val showEndScreenCards: Boolean = true,
    val safeVideoDecoder: Boolean = true
) {
    companion object {
        const val YOUTUBE_TV_URL = "https://www.youtube.com/tv"
        const val GOOGLE_DEVICE_URL = "https://www.google.com/device"
    }
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        val QUALITY_CAP = stringPreferencesKey("quality_cap")
        val ASPECT_RATIO = stringPreferencesKey("video_aspect_ratio")
        val REMEMBER_ASPECT_RATIO = booleanPreferencesKey("remember_aspect_ratio")
        val SHOW_END_SCREEN_CARDS = booleanPreferencesKey("show_end_screen_cards")
        val SAFE_VIDEO_DECODER = booleanPreferencesKey("safe_video_decoder")
    }

    val settingsFlow: Flow<CleanTubeSettings> = context.cleanTubeDataStore.data.map { prefs ->
        val storedRatio = prefs[Keys.ASPECT_RATIO]?.let {
            runCatching { VideoAspectRatio.valueOf(it) }.getOrNull()
        } ?: VideoAspectRatio.FIT

        CleanTubeSettings(
            adBlockEnabled = prefs[Keys.AD_BLOCK] ?: true,
            qualityCap = QualityCap.fromStored(prefs[Keys.QUALITY_CAP]),
            aspectRatio = storedRatio,
            rememberAspectRatio = prefs[Keys.REMEMBER_ASPECT_RATIO] ?: true,
            showEndScreenCards = prefs[Keys.SHOW_END_SCREEN_CARDS] ?: true,
            safeVideoDecoder = prefs[Keys.SAFE_VIDEO_DECODER] ?: true
        )
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.AD_BLOCK] = enabled }
    }

    suspend fun setQualityCap(cap: QualityCap) {
        context.cleanTubeDataStore.edit { it[Keys.QUALITY_CAP] = cap.name }
    }

    suspend fun setAspectRatio(ratio: VideoAspectRatio) {
        context.cleanTubeDataStore.edit { it[Keys.ASPECT_RATIO] = ratio.name }
    }

    suspend fun setRememberAspectRatio(remember: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.REMEMBER_ASPECT_RATIO] = remember }
    }

    suspend fun setShowEndScreenCards(show: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.SHOW_END_SCREEN_CARDS] = show }
    }

    suspend fun setSafeVideoDecoder(enabled: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.SAFE_VIDEO_DECODER] = enabled }
    }
}
