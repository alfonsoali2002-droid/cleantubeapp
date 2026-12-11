package com.example.data.preferences

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cleanTubeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cleantube_settings"
)

enum class InterfaceMode(val url: String) {
    TV_LEANBACK("https://www.youtube.com/tv"),
    MOBILE_CLEAN("https://m.youtube.com")
}

enum class QualityCap(val maxHeight: Int, val allow60FpsHighRes: Boolean) {
    AUTO_SAFE_1080P(1080, false),
    SMOOTH_720P(720, false),
    ULTRA_4K_60FPS(2160, true)
}

data class CleanTubeSettings(
    val adBlockEnabled: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val interfaceMode: InterfaceMode = InterfaceMode.TV_LEANBACK,
    val qualityCap: QualityCap = defaultQualityCap(),
    val forceSdr: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O,
    val matchRefreshRate: Boolean = true,
    val phoneRemoteEnabled: Boolean = true,
    val adsBlockedTotal: Int = 0,
    val sponsorsSkippedTotal: Int = 0
) {
    companion object {
        fun defaultQualityCap(): QualityCap {
            return if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                QualityCap.SMOOTH_720P
            } else {
                QualityCap.AUTO_SAFE_1080P
            }
        }
    }
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        val SPONSOR_BLOCK = booleanPreferencesKey("sponsor_block_enabled")
        val INTERFACE_MODE = stringPreferencesKey("interface_mode")
        val QUALITY_CAP = stringPreferencesKey("quality_cap")
        val FORCE_SDR = booleanPreferencesKey("force_sdr")
        val MATCH_REFRESH_RATE = booleanPreferencesKey("match_refresh_rate")
        val PHONE_REMOTE = booleanPreferencesKey("phone_remote_enabled")
        val ADS_BLOCKED_TOTAL = intPreferencesKey("ads_blocked_total")
        val SPONSORS_SKIPPED_TOTAL = intPreferencesKey("sponsors_skipped_total")
    }

    val settingsFlow: Flow<CleanTubeSettings> = context.cleanTubeDataStore.data.map { prefs ->
        CleanTubeSettings(
            adBlockEnabled = prefs[Keys.AD_BLOCK] ?: true,
            sponsorBlockEnabled = prefs[Keys.SPONSOR_BLOCK] ?: true,
            interfaceMode = prefs[Keys.INTERFACE_MODE]?.let {
                runCatching { InterfaceMode.valueOf(it) }.getOrNull()
            } ?: InterfaceMode.TV_LEANBACK,
            qualityCap = prefs[Keys.QUALITY_CAP]?.let {
                runCatching { QualityCap.valueOf(it) }.getOrNull()
            } ?: CleanTubeSettings.defaultQualityCap(),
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
