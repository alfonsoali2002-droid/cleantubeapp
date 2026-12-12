package com.example.data.preferences

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

private val Context.cleanTubeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cleantube_settings"
)

enum class InterfaceMode(val url: String) {
    TV_LEANBACK("https://www.youtube.com/tv"),
    MOBILE_CLEAN("https://m.youtube.com")
}

/**
 * Quality options capped at 1080p Full HD (resolutions above 1080p such as 1440p/4K are excluded).
 * AUTO keeps standard adaptive playback without forcing 1080p by default.
 */
enum class QualityCap(
    val maxHeight: Int,
    val allow60FpsHighRes: Boolean,
    val forceHeight: Int?,
    val ytQualityToken: String?
) {
    AUTO(1080, true, null, null),
    HD_1080P(1080, true, 1080, "hd1080"),
    HD_720P(720, true, 720, "hd720"),
    SD_480P(480, false, 480, "large"),
    SD_360P(360, false, 360, "medium");

    companion object {
        fun fromStored(raw: String?): QualityCap {
            return when (raw) {
                "AUTO", "AUTO_SAFE_1080P", "ULTRA_4K_60FPS" -> AUTO
                "HD_1080P" -> HD_1080P
                "HD_720P", "SMOOTH_720P" -> HD_720P
                "SD_480P" -> SD_480P
                "SD_360P" -> SD_360P
                else -> AUTO
            }
        }
    }
}

enum class VideoAspectRatio(val label: String, val cssMode: String) {
    FIT("Fit (Original)", "fit"),
    FILL_STRETCH("Fill / Stretch", "fill"),
    ZOOM_CROP("Zoom (Crop)", "zoom"),
    RATIO_16_9("16:9", "16_9"),
    RATIO_4_3("4:3", "4_3");

    fun next(): VideoAspectRatio {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class SidebarMenuItem(val key: String, val label: String) {
    HOME("home", "Home"),
    SHORTS("shorts", "Shorts"),
    SUBSCRIPTIONS("subscriptions", "Subscriptions"),
    HISTORY("history", "History"),
    PLAYLISTS("playlists", "Playlists"),
    WATCH_LATER("watch_later", "Watch Later"),
    LIKED_VIDEOS("liked_videos", "Liked Videos"),
    EXPLORE("explore", "Explore")
}

data class CleanTubeSettings(
    val adBlockEnabled: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val interfaceMode: InterfaceMode = InterfaceMode.TV_LEANBACK,
    val qualityCap: QualityCap = defaultQualityCap(),
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.FIT,
    val rememberAspectRatio: Boolean = true,
    val showEndScreenCards: Boolean = true,
    val hiddenSidebarItems: Set<SidebarMenuItem> = emptySet(),
    val audioSyncOffsetMs: Int = 0,
    val lockLiveQuality: Boolean = true,
    val forceSdr: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O,
    val matchRefreshRate: Boolean = true,
    val phoneRemoteEnabled: Boolean = true,
    val adsBlockedTotal: Int = 0,
    val sponsorsSkippedTotal: Int = 0
) {
    fun isSidebarItemVisible(item: SidebarMenuItem): Boolean = item !in hiddenSidebarItems

    companion object {
        const val AUDIO_SYNC_MIN_MS = -500
        const val AUDIO_SYNC_MAX_MS = 500
        const val AUDIO_SYNC_STEP_MS = 25

        fun clampAndSnapAudioSyncMs(rawMs: Int): Int {
            val clamped = rawMs.coerceIn(AUDIO_SYNC_MIN_MS, AUDIO_SYNC_MAX_MS)
            return ((clamped.toFloat() / AUDIO_SYNC_STEP_MS).roundToInt() * AUDIO_SYNC_STEP_MS)
                .coerceIn(AUDIO_SYNC_MIN_MS, AUDIO_SYNC_MAX_MS)
        }

        fun defaultQualityCap(): QualityCap = QualityCap.AUTO
    }
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        val SPONSOR_BLOCK = booleanPreferencesKey("sponsor_block_enabled")
        val INTERFACE_MODE = stringPreferencesKey("interface_mode")
        val QUALITY_CAP = stringPreferencesKey("quality_cap")
        val ASPECT_RATIO = stringPreferencesKey("video_aspect_ratio")
        val REMEMBER_ASPECT_RATIO = booleanPreferencesKey("remember_aspect_ratio")
        val SHOW_END_SCREEN_CARDS = booleanPreferencesKey("show_end_screen_cards")
        val HIDDEN_SIDEBAR_ITEMS = stringSetPreferencesKey("hidden_sidebar_items")
        val AUDIO_SYNC_OFFSET_MS = intPreferencesKey("audio_sync_offset_ms")
        val LOCK_LIVE_QUALITY = booleanPreferencesKey("lock_live_quality")
        val FORCE_SDR = booleanPreferencesKey("force_sdr")
        val MATCH_REFRESH_RATE = booleanPreferencesKey("match_refresh_rate")
        val PHONE_REMOTE = booleanPreferencesKey("phone_remote_enabled")
        val ADS_BLOCKED_TOTAL = intPreferencesKey("ads_blocked_total")
        val SPONSORS_SKIPPED_TOTAL = intPreferencesKey("sponsors_skipped_total")
    }

    val settingsFlow: Flow<CleanTubeSettings> = context.cleanTubeDataStore.data.map { prefs ->
        val hiddenSet = (prefs[Keys.HIDDEN_SIDEBAR_ITEMS] ?: emptySet())
            .mapNotNull { key -> SidebarMenuItem.entries.firstOrNull { it.key == key || it.name == key } }
            .toSet()

        val rememberAspect = prefs[Keys.REMEMBER_ASPECT_RATIO] ?: true
        val storedRatio = prefs[Keys.ASPECT_RATIO]?.let {
            runCatching { VideoAspectRatio.valueOf(it) }.getOrNull()
        } ?: VideoAspectRatio.FIT

        CleanTubeSettings(
            adBlockEnabled = prefs[Keys.AD_BLOCK] ?: true,
            sponsorBlockEnabled = prefs[Keys.SPONSOR_BLOCK] ?: true,
            interfaceMode = prefs[Keys.INTERFACE_MODE]?.let {
                runCatching { InterfaceMode.valueOf(it) }.getOrNull()
            } ?: InterfaceMode.TV_LEANBACK,
            qualityCap = QualityCap.fromStored(prefs[Keys.QUALITY_CAP]),
            aspectRatio = storedRatio,
            rememberAspectRatio = rememberAspect,
            showEndScreenCards = prefs[Keys.SHOW_END_SCREEN_CARDS] ?: true,
            hiddenSidebarItems = hiddenSet,
            audioSyncOffsetMs = CleanTubeSettings.clampAndSnapAudioSyncMs(
                prefs[Keys.AUDIO_SYNC_OFFSET_MS] ?: 0
            ),
            lockLiveQuality = prefs[Keys.LOCK_LIVE_QUALITY] ?: true,
            forceSdr = prefs[Keys.FORCE_SDR] ?: (Build.VERSION.SDK_INT < Build.VERSION_CODES.O),
            matchRefreshRate = prefs[Keys.MATCH_REFRESH_RATE] ?: true,
            phoneRemoteEnabled = prefs[Keys.PHONE_REMOTE] ?: true,
            adsBlockedTotal = prefs[Keys.ADS_BLOCKED_TOTAL] ?: 0,
            sponsorsSkippedTotal = prefs[Keys.SPONSORS_SKIPPED_TOTAL] ?: 0
        )
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.AD_BLOCK] = enabled }
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.SPONSOR_BLOCK] = enabled }
    }

    suspend fun setInterfaceMode(mode: InterfaceMode) {
        context.cleanTubeDataStore.edit { it[Keys.INTERFACE_MODE] = mode.name }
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

    suspend fun setSidebarItemVisible(item: SidebarMenuItem, visible: Boolean) {
        context.cleanTubeDataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_SIDEBAR_ITEMS] ?: emptySet()).toMutableSet()
            if (visible) {
                current.remove(item.key)
                current.remove(item.name)
            } else {
                current.add(item.key)
            }
            prefs[Keys.HIDDEN_SIDEBAR_ITEMS] = current
        }
    }

    suspend fun setAudioSyncOffsetMs(offsetMs: Int) {
        val snapped = CleanTubeSettings.clampAndSnapAudioSyncMs(offsetMs)
        context.cleanTubeDataStore.edit { it[Keys.AUDIO_SYNC_OFFSET_MS] = snapped }
    }

    suspend fun setLockLiveQuality(enabled: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.LOCK_LIVE_QUALITY] = enabled }
    }

    suspend fun setForceSdr(enabled: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.FORCE_SDR] = enabled }
    }

    suspend fun setMatchRefreshRate(enabled: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.MATCH_REFRESH_RATE] = enabled }
    }

    suspend fun setPhoneRemoteEnabled(enabled: Boolean) {
        context.cleanTubeDataStore.edit { it[Keys.PHONE_REMOTE] = enabled }
    }

    suspend fun incrementAdsBlocked(count: Int = 1) {
        context.cleanTubeDataStore.edit { prefs ->
            prefs[Keys.ADS_BLOCKED_TOTAL] = (prefs[Keys.ADS_BLOCKED_TOTAL] ?: 0) + count
        }
    }

    suspend fun incrementSponsorsSkipped(count: Int = 1) {
        context.cleanTubeDataStore.edit { prefs ->
            prefs[Keys.SPONSORS_SKIPPED_TOTAL] = (prefs[Keys.SPONSORS_SKIPPED_TOTAL] ?: 0) + count
        }
    }
}
