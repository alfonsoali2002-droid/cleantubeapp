package com.example.data.preferences

import android.app.ActivityManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AspectRatioMode
import com.example.data.model.SponsorCategory
import com.example.data.model.VideoQualityCap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.yourTubeDataStore: DataStore<Preferences> by preferencesDataStore(name = "yourtube_settings")

enum class UiScaleMode(val label: String) {
    AUTO("Auto (Detect TV)"),
    HD_720("720p Compact"),
    FHD_1080("1080p Standard"),
    UHD_4K("4K High-DPI")
}

data class YourTubeSettings(
    val maxQualityCap: VideoQualityCap = VideoQualityCap.FHD_1080,
    val aspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val rememberAspectRatio: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val autoSkipCategories: Set<SponsorCategory> = setOf(
        SponsorCategory.SPONSOR,
        SponsorCategory.INTRO,
        SponsorCategory.OUTRO,
        SponsorCategory.SELF_PROMO
    ),
    val manualSkipCategories: Set<SponsorCategory> = setOf(
        SponsorCategory.INTERACTION,
        SponsorCategory.PREVIEW,
        SponsorCategory.FILLER,
        SponsorCategory.MUSIC_OFFTOPIC
    ),
    val isYouTubePremiumDeclared: Boolean = false,
    val safeHardwareDecoder: Boolean = true,
    val lowRamMode: Boolean = false,
    val resumePlaybackEnabled: Boolean = true,
    val uiScaleMode: UiScaleMode = UiScaleMode.AUTO,
    val authorizedStreamCatalogUrl: String = ""
)

class SettingsRepository(private val context: Context) {

    private val defaultLowRam: Boolean by lazy {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am == null || am.isLowRamDevice || am.memoryClass <= 128
    }

    private object Keys {
        val MAX_QUALITY = stringPreferencesKey("max_quality")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val REMEMBER_ASPECT = booleanPreferencesKey("remember_aspect")
        val SB_ENABLED = booleanPreferencesKey("sb_enabled")
        val SB_AUTO_CATEGORIES = stringSetPreferencesKey("sb_auto_categories")
        val SB_MANUAL_CATEGORIES = stringSetPreferencesKey("sb_manual_categories")
        val YT_PREMIUM = booleanPreferencesKey("yt_premium_declared")
        val SAFE_DECODER = booleanPreferencesKey("safe_hw_decoder")
        val LOW_RAM_MODE = booleanPreferencesKey("low_ram_mode")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
        val UI_SCALE_MODE = stringPreferencesKey("ui_scale_mode")
        val STREAM_CATALOG_URL = stringPreferencesKey("authorized_stream_catalog_url")
    }

    val settings: Flow<YourTubeSettings> = context.yourTubeDataStore.data.map { prefs ->
        val autoSet = prefs[Keys.SB_AUTO_CATEGORIES]
            ?.mapNotNull { SponsorCategory.fromApiKey(it) }
            ?.toSet()
            ?: setOf(
                SponsorCategory.SPONSOR,
                SponsorCategory.INTRO,
                SponsorCategory.OUTRO,
                SponsorCategory.SELF_PROMO
            )

        val manualSet = prefs[Keys.SB_MANUAL_CATEGORIES]
            ?.mapNotNull { SponsorCategory.fromApiKey(it) }
            ?.toSet()
            ?: setOf(
                SponsorCategory.INTERACTION,
                SponsorCategory.PREVIEW,
                SponsorCategory.FILLER,
                SponsorCategory.MUSIC_OFFTOPIC
            )

        YourTubeSettings(
            maxQualityCap = prefs[Keys.MAX_QUALITY]
                ?.let { runCatching { VideoQualityCap.valueOf(it) }.getOrNull() }
                ?: if (defaultLowRam) VideoQualityCap.HD_720 else VideoQualityCap.FHD_1080,
            aspectRatio = prefs[Keys.ASPECT_RATIO]
                ?.let { runCatching { AspectRatioMode.valueOf(it) }.getOrNull() }
                ?: AspectRatioMode.FIT,
            rememberAspectRatio = prefs[Keys.REMEMBER_ASPECT] ?: true,
            sponsorBlockEnabled = prefs[Keys.SB_ENABLED] ?: true,
            autoSkipCategories = autoSet,
            manualSkipCategories = manualSet,
            isYouTubePremiumDeclared = prefs[Keys.YT_PREMIUM] ?: false,
            safeHardwareDecoder = prefs[Keys.SAFE_DECODER] ?: true,
            lowRamMode = prefs[Keys.LOW_RAM_MODE] ?: defaultLowRam,
            resumePlaybackEnabled = prefs[Keys.RESUME_PLAYBACK] ?: true,
            uiScaleMode = prefs[Keys.UI_SCALE_MODE]
                ?.let { runCatching { UiScaleMode.valueOf(it) }.getOrNull() }
                ?: UiScaleMode.AUTO,
            authorizedStreamCatalogUrl = prefs[Keys.STREAM_CATALOG_URL] ?: ""
        )
    }

    suspend fun setMaxQuality(cap: VideoQualityCap) {
        context.yourTubeDataStore.edit { it[Keys.MAX_QUALITY] = cap.name }
    }

    suspend fun setAspectRatio(mode: AspectRatioMode) {
        context.yourTubeDataStore.edit { it[Keys.ASPECT_RATIO] = mode.name }
    }

    suspend fun setRememberAspectRatio(enabled: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.REMEMBER_ASPECT] = enabled }
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.SB_ENABLED] = enabled }
    }

    suspend fun cycleSponsorCategoryBehavior(category: SponsorCategory) {
        context.yourTubeDataStore.edit { prefs ->
            val currentAuto = (prefs[Keys.SB_AUTO_CATEGORIES] ?: setOf(
                SponsorCategory.SPONSOR.apiKey,
                SponsorCategory.INTRO.apiKey,
                SponsorCategory.OUTRO.apiKey,
                SponsorCategory.SELF_PROMO.apiKey
            )).toMutableSet()
            val currentManual = (prefs[Keys.SB_MANUAL_CATEGORIES] ?: setOf(
                SponsorCategory.INTERACTION.apiKey,
                SponsorCategory.PREVIEW.apiKey,
                SponsorCategory.FILLER.apiKey,
                SponsorCategory.MUSIC_OFFTOPIC.apiKey
            )).toMutableSet()

            val key = category.apiKey
            when {
                currentAuto.contains(key) -> {
                    currentAuto.remove(key)
                    currentManual.add(key)
                }
                currentManual.contains(key) -> {
                    currentManual.remove(key)
                }
                else -> {
                    currentAuto.add(key)
                }
            }
            prefs[Keys.SB_AUTO_CATEGORIES] = currentAuto
            prefs[Keys.SB_MANUAL_CATEGORIES] = currentManual
        }
    }

    suspend fun setYouTubePremiumDeclared(declared: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.YT_PREMIUM] = declared }
    }

    suspend fun setSafeHardwareDecoder(enabled: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.SAFE_DECODER] = enabled }
    }

    suspend fun setLowRamMode(enabled: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.LOW_RAM_MODE] = enabled }
    }

    suspend fun setResumePlayback(enabled: Boolean) {
        context.yourTubeDataStore.edit { it[Keys.RESUME_PLAYBACK] = enabled }
    }

    suspend fun setUiScaleMode(mode: UiScaleMode) {
        context.yourTubeDataStore.edit { it[Keys.UI_SCALE_MODE] = mode.name }
    }

    suspend fun setAuthorizedStreamCatalogUrl(url: String) {
        context.yourTubeDataStore.edit { it[Keys.STREAM_CATALOG_URL] = url.trim() }
    }
}
