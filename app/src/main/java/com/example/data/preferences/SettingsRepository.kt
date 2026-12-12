package com.example.data.preferences

import android.app.ActivityManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.yourTubeDataStore: DataStore<Preferences> by preferencesDataStore(name = "yourtube_tv_prefs")

enum class TvQualityCap(val label: String, val maxHeight: Int) {
    AUTO("Auto (Up to 1080p)", 1080),
    FHD_1080("1080p Full HD", 1080),
    HD_720("720p HD", 720),
    SD_480("480p SD", 480),
    SD_360("360p", 360)
}

enum class TvAspectRatio(val label: String) {
    FIT("Fit Screen"),
    FILL("Fill (Crop)"),
    ZOOM("Zoom 16:9")
}

data class YourTubeTvSettings(
    val adFilterEnabled: Boolean = true,
    val qualityCap: TvQualityCap = TvQualityCap.AUTO,
    val aspectRatio: TvAspectRatio = TvAspectRatio.FIT,
    val rememberAspectRatio: Boolean = true,
    val showEndScreenCards: Boolean = true,
    val safeHardwareDecoder: Boolean = true
) {
    companion object {
        const val YOUTUBE_TV_URL = "https://www.youtube.com/tv"
        const val GOOGLE_DEVICE_URL = "https://www.google.com/device"
    }
}

class SettingsRepository(private val context: Context) {

    private val isLowRamDefault: Boolean by lazy {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am == null || am.isLowRamDevice || am.memoryClass <= 128
    }

    private object Keys {
        val AD_FILTER = booleanPreferencesKey("ad_filter_enabled")
        val QUALITY_CAP = stringPreferencesKey("quality_cap")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val REMEMBER_ASPECT = booleanPreferencesKey("remember_aspect_ratio")
        val END_SCREEN_CARDS = booleanPreferencesKey("show_end_screen_cards")
        val SAFE_DECODER = booleanPreferencesKey("safe_hw_decoder")
    }

    val settings: Flow<YourTubeTvSettings> = context.yourTubeDataStore.data.map { prefs ->
        YourTubeTvSettings(
            adFilterEnabled = prefs[Keys.AD_FILTER] ?: true,
            qualityCap = prefs[Keys.QUALITY_CAP]
                ?.let { runCatching { TvQualityCap.valueOf(it) }.getOrNull() }
                ?: if (isLowRamDefault) TvQualityCap.HD_720 else TvQualityCap.AUTO,
            aspectRatio = prefs[Keys.ASPECT_RATIO]
                ?.let { runCatching { TvAspectRatio.valueOf(it) }.getOrNull() }
                ?: TvAspectRatio.FIT,
            rememberAspectRatio = prefs[Keys.REMEMBER_ASPECT] ?: true,
            showEndScreenCards = prefs[Keys.END_SCREEN_CARDS] ?: true,
            safeHardwareDecoder = prefs[Keys.SAFE_DECODER] ?: true
        )
    }

    suspend fun setAdFilterEnabled(enabled: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.AD_FILTER] = enabled }
    }

    suspend fun setQualityCap(cap: TvQualityCap) {
        context.yourTubeDataStore.edit { it[Keys.QUALITY_CAP] = cap.name }
    }

    suspend fun setAspectRatio(ratio: TvAspectRatio) {
        context.yourTubeDataStore.edit { it[Keys.ASPECT_RATIO] = ratio.name }
    }

    suspend fun setRememberAspectRatio(remember: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.REMEMBER_ASPECT] = remember }
    }

    suspend fun setShowEndScreenCards(show: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.END_SCREEN_CARDS] = show }
    }

    suspend fun setSafeHardwareDecoder(safe: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.SAFE_DECODER] = safe }
    }
}
