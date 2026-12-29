package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentPreset
import com.example.data.model.AnimationIntensity
import com.example.data.model.ClockColorMode
import com.example.data.model.ClockFontFamily
import com.example.data.model.ClockStylePreset
import com.example.data.model.DateFormatOption
import com.example.data.model.GestureSensitivity
import com.example.data.model.LockScreenConfig
import com.example.data.model.SegmentationMode
import com.example.data.model.StatusBarStyle
import com.example.data.model.UnlockLightStyle
import com.example.data.model.UnlockMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.lockScreenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pd_lock_screen_prefs"
)

class LockScreenPreferencesRepository(private val context: Context) {

    private object Keys {
        val WALLPAPER_ID = stringPreferencesKey("wallpaper_id")
        val DEPTH_ENABLED = booleanPreferencesKey("depth_enabled")
        val SEG_MODE = stringPreferencesKey("seg_mode")
        val MASK_THRESHOLD = floatPreferencesKey("mask_threshold")
        val EDGE_FEATHER = floatPreferencesKey("edge_feather")
        val SUBJECT_SCALE = floatPreferencesKey("subject_scale")
        val SUBJECT_OFFSET_X = floatPreferencesKey("subject_offset_x")
        val SUBJECT_OFFSET_Y = floatPreferencesKey("subject_offset_y")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val CLOCK_FONT = stringPreferencesKey("clock_font")
        val CLOCK_SIZE = floatPreferencesKey("clock_size")
        val CLOCK_WEIGHT = intPreferencesKey("clock_weight")
        val CLOCK_OFFSET_Y = floatPreferencesKey("clock_offset_y")
        val CLOCK_OPACITY = floatPreferencesKey("clock_opacity")
        val CLOCK_COLOR_MODE = stringPreferencesKey("clock_color_mode")
        val USE_24H = booleanPreferencesKey("use_24h")
        val SHOW_DATE = booleanPreferencesKey("show_date")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val EDGE_DECONTAMINATION = booleanPreferencesKey("edge_decontamination")
        val SHOW_STATUS_BAR = booleanPreferencesKey("show_status_bar")
        val SHOW_STATUS_CARRIER = booleanPreferencesKey("show_status_carrier")
        val SHOW_STATUS_NETWORK = booleanPreferencesKey("show_status_network")
        val SHOW_STATUS_BAT_PCT = booleanPreferencesKey("show_status_bat_pct")
        val SHOW_STATUS_BAT_ICON = booleanPreferencesKey("show_status_bat_icon")
        val SHOW_STATUS_TIME = booleanPreferencesKey("show_status_time")
        val STATUS_BAR_STYLE = stringPreferencesKey("status_bar_style")
        val SHOW_SHORTCUTS = booleanPreferencesKey("show_shortcuts")
        val SHOW_CAPTION = booleanPreferencesKey("show_caption")
        val CAPTION_TEXT = stringPreferencesKey("caption_text")
        val ACCENT = stringPreferencesKey("accent_preset")
        val BG_BLUR = floatPreferencesKey("bg_blur")
        val BG_DIM = floatPreferencesKey("bg_dim")
        val SURFACE_ALPHA = floatPreferencesKey("surface_alpha")
        val ANIM_INTENSITY = stringPreferencesKey("anim_intensity")
        val UNLOCK_LIGHT_STYLE = stringPreferencesKey("unlock_light_style")
        val UNLOCK_METHOD = stringPreferencesKey("unlock_method")
        val PIN_LENGTH = intPreferencesKey("pin_length")
        val GESTURE_SENSITIVITY = stringPreferencesKey("gesture_sensitivity")
        val HAPTICS = booleanPreferencesKey("haptics")
        val COMPANION_ENABLED = booleanPreferencesKey("companion_enabled")
        val MAX_PROCESSING_SIZE = intPreferencesKey("max_processing_size")
        val CUSTOM_WALLPAPERS_JSON = stringPreferencesKey("custom_wallpapers_json")
    }

    val configFlow: Flow<LockScreenConfig> = context.lockScreenDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs -> mapToConfig(prefs) }

    val customWallpapersJsonFlow: Flow<String> = context.lockScreenDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { it[Keys.CUSTOM_WALLPAPERS_JSON] ?: "[]" }

    suspend fun saveCustomWallpapersJson(json: String) {
        context.lockScreenDataStore.edit { it[Keys.CUSTOM_WALLPAPERS_JSON] = json }
    }

    suspend fun updateConfig(transform: (LockScreenConfig) -> LockScreenConfig) {
        context.lockScreenDataStore.edit { prefs ->
            val current = mapToConfig(prefs)
            val updated = transform(current)
            prefs[Keys.WALLPAPER_ID] = updated.selectedWallpaperId
            prefs[Keys.DEPTH_ENABLED] = updated.depthEffectEnabled
            prefs[Keys.SEG_MODE] = updated.segmentationMode.name
            prefs[Keys.MASK_THRESHOLD] = updated.maskThreshold.coerceIn(0.15f, 0.85f)
            prefs[Keys.EDGE_FEATHER] = updated.edgeFeatherPx.coerceIn(0f, 10f)
            prefs[Keys.SUBJECT_SCALE] = updated.subjectScale.coerceIn(0.8f, 1.5f)
            prefs[Keys.SUBJECT_OFFSET_X] = updated.subjectOffsetX.coerceIn(-0.4f, 0.4f)
            prefs[Keys.SUBJECT_OFFSET_Y] = updated.subjectOffsetY.coerceIn(-0.35f, 0.35f)
            prefs[Keys.CLOCK_STYLE] = updated.clockStyle.name
            prefs[Keys.CLOCK_FONT] = updated.clockFont.name
            prefs[Keys.CLOCK_SIZE] = updated.clockSizeSp.coerceIn(68f, 148f)
            prefs[Keys.CLOCK_WEIGHT] = updated.clockWeightValue.coerceIn(300, 900)
            prefs[Keys.CLOCK_OFFSET_Y] = updated.clockOffsetY.coerceIn(-0.18f, 0.25f)
            prefs[Keys.CLOCK_OPACITY] = updated.clockOpacity.coerceIn(0.45f, 1.0f)
            prefs[Keys.CLOCK_COLOR_MODE] = updated.clockColorMode.name
            prefs[Keys.USE_24H] = updated.use24HourFormat
            prefs[Keys.SHOW_DATE] = updated.showDate
            prefs[Keys.DATE_FORMAT] = updated.dateFormat.name
            prefs[Keys.EDGE_DECONTAMINATION] = updated.edgeDecontamination
            prefs[Keys.SHOW_STATUS_BAR] = updated.showCustomStatusBar
            prefs[Keys.SHOW_STATUS_CARRIER] = updated.showStatusCarrier
            prefs[Keys.SHOW_STATUS_NETWORK] = updated.showStatusNetwork
            prefs[Keys.SHOW_STATUS_BAT_PCT] = updated.showStatusBatteryPercent
            prefs[Keys.SHOW_STATUS_BAT_ICON] = updated.showStatusBatteryIcon
            prefs[Keys.SHOW_STATUS_TIME] = updated.showStatusTime
            prefs[Keys.STATUS_BAR_STYLE] = updated.statusBarStyle.name
            prefs[Keys.SHOW_SHORTCUTS] = updated.showShortcuts
            prefs[Keys.SHOW_CAPTION] = updated.showCaptionTag
            prefs[Keys.CAPTION_TEXT] = updated.captionText.take(40)
            prefs[Keys.ACCENT] = updated.accentPreset.name
            prefs[Keys.BG_BLUR] = updated.backgroundBlurRadius.coerceIn(0f, 20f)
            prefs[Keys.BG_DIM] = updated.backgroundDimAlpha.coerceIn(0f, 0.6f)
            prefs[Keys.SURFACE_ALPHA] = updated.surfaceTransparency.coerceIn(0.35f, 0.95f)
            prefs[Keys.ANIM_INTENSITY] = updated.animationIntensity.name
            prefs[Keys.UNLOCK_LIGHT_STYLE] = updated.unlockLightStyle.name
            prefs[Keys.UNLOCK_METHOD] = updated.unlockMethod.name
            prefs[Keys.PIN_LENGTH] = if (updated.pinLength == 6) 6 else 4
            prefs[Keys.GESTURE_SENSITIVITY] = updated.gestureSensitivity.name
            prefs[Keys.HAPTICS] = updated.hapticFeedbackEnabled
            prefs[Keys.COMPANION_ENABLED] = updated.activeCompanionEnabled
            prefs[Keys.MAX_PROCESSING_SIZE] = updated.maxProcessingSizePx.coerceIn(720, 1440)
        }
    }

    suspend fun resetCustomizationsKeepWallpaperAndAuth() {
        context.lockScreenDataStore.edit { prefs ->
            val currentWallpaper = prefs[Keys.WALLPAPER_ID]
            val currentCustomJson = prefs[Keys.CUSTOM_WALLPAPERS_JSON]
            val currentMethod = prefs[Keys.UNLOCK_METHOD]
            val currentPinLen = prefs[Keys.PIN_LENGTH]
            prefs.clear()
            if (currentWallpaper != null) prefs[Keys.WALLPAPER_ID] = currentWallpaper
            if (currentCustomJson != null) prefs[Keys.CUSTOM_WALLPAPERS_JSON] = currentCustomJson
            if (currentMethod != null) prefs[Keys.UNLOCK_METHOD] = currentMethod
            if (currentPinLen != null) prefs[Keys.PIN_LENGTH] = currentPinLen
        }
    }

    private fun mapToConfig(prefs: Preferences): LockScreenConfig {
        return LockScreenConfig(
            selectedWallpaperId = prefs[Keys.WALLPAPER_ID] ?: "builtin_woman",
            depthEffectEnabled = prefs[Keys.DEPTH_ENABLED] ?: true,
            segmentationMode = safeEnum(prefs[Keys.SEG_MODE], SegmentationMode.AUTO),
            maskThreshold = prefs[Keys.MASK_THRESHOLD] ?: 0.48f,
            edgeFeatherPx = prefs[Keys.EDGE_FEATHER] ?: 3.0f,
            edgeDecontamination = prefs[Keys.EDGE_DECONTAMINATION] ?: true,
            subjectScale = prefs[Keys.SUBJECT_SCALE] ?: 1.0f,
            subjectOffsetX = prefs[Keys.SUBJECT_OFFSET_X] ?: 0f,
            subjectOffsetY = prefs[Keys.SUBJECT_OFFSET_Y] ?: 0f,
            clockStyle = safeEnum(prefs[Keys.CLOCK_STYLE], ClockStylePreset.CLASSIC_DEPTH),
            clockFont = safeEnum(prefs[Keys.CLOCK_FONT], ClockFontFamily.OUTFIT),
            clockSizeSp = prefs[Keys.CLOCK_SIZE] ?: 116f,
            clockWeightValue = prefs[Keys.CLOCK_WEIGHT] ?: 700,
            clockOffsetY = prefs[Keys.CLOCK_OFFSET_Y] ?: -0.02f,
            clockOpacity = prefs[Keys.CLOCK_OPACITY] ?: 0.96f,
            clockColorMode = safeEnum(prefs[Keys.CLOCK_COLOR_MODE], ClockColorMode.AUTO_CONTRAST),
            use24HourFormat = prefs[Keys.USE_24H] ?: true,
            showDate = prefs[Keys.SHOW_DATE] ?: true,
            dateFormat = safeEnum(prefs[Keys.DATE_FORMAT], DateFormatOption.SHORT_DAY),
            showCustomStatusBar = prefs[Keys.SHOW_STATUS_BAR] ?: true,
            showStatusCarrier = prefs[Keys.SHOW_STATUS_CARRIER] ?: true,
            showStatusNetwork = prefs[Keys.SHOW_STATUS_NETWORK] ?: true,
            showStatusBatteryPercent = prefs[Keys.SHOW_STATUS_BAT_PCT] ?: true,
            showStatusBatteryIcon = prefs[Keys.SHOW_STATUS_BAT_ICON] ?: true,
            showStatusTime = prefs[Keys.SHOW_STATUS_TIME] ?: false,
            statusBarStyle = safeEnum(prefs[Keys.STATUS_BAR_STYLE], StatusBarStyle.MINIMAL),
            showShortcuts = prefs[Keys.SHOW_SHORTCUTS] ?: true,
            showCaptionTag = prefs[Keys.SHOW_CAPTION] ?: true,
            captionText = prefs[Keys.CAPTION_TEXT] ?: "",
            accentPreset = safeEnum(prefs[Keys.ACCENT], AccentPreset.ELECTRIC_BLUE),
            backgroundBlurRadius = prefs[Keys.BG_BLUR] ?: 0f,
            backgroundDimAlpha = prefs[Keys.BG_DIM] ?: 0.08f,
            surfaceTransparency = prefs[Keys.SURFACE_ALPHA] ?: 0.72f,
            animationIntensity = safeEnum(prefs[Keys.ANIM_INTENSITY], AnimationIntensity.SUBTLE),
            unlockLightStyle = safeEnum(prefs[Keys.UNLOCK_LIGHT_STYLE], UnlockLightStyle.AURORA_WAVE),
            unlockMethod = safeEnum(prefs[Keys.UNLOCK_METHOD], UnlockMethod.SWIPE_ONLY),
            pinLength = if (prefs[Keys.PIN_LENGTH] == 6) 6 else 4,
            gestureSensitivity = safeEnum(prefs[Keys.GESTURE_SENSITIVITY], GestureSensitivity.LIGHT),
            hapticFeedbackEnabled = prefs[Keys.HAPTICS] ?: true,
            activeCompanionEnabled = prefs[Keys.COMPANION_ENABLED] ?: false,
            maxProcessingSizePx = prefs[Keys.MAX_PROCESSING_SIZE] ?: 1080,
        )
    }

    private inline fun <reified T : Enum<T>> safeEnum(name: String?, default: T): T {
        if (name == null) return default
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }
}
