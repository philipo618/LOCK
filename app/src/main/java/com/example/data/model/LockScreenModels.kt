package com.example.data.model

import kotlinx.serialization.Serializable

enum class ClockFontFamily(val label: String) {
    OUTFIT("Outfit"),
    BEBAS_NEUE("Condensed"),
    PLAYFAIR("Editorial"),
    SPACE_GROTESK("Geometric"),
    JETBRAINS_MONO("Mono"),
    PLUS_JAKARTA("Clean Sans"),
}

enum class ClockStylePreset(val label: String) {
    CLASSIC_DEPTH("Classic Depth"),
    STACKED_BOLD("Stacked Bold"),
    EDITORIAL_SERIF("Editorial"),
    MINIMAL_THIN("Minimal Glass"),
    SPORT_TALL("Tall Impact"),
}

enum class DateFormatOption(val label: String, val pattern: String) {
    SHORT_DAY("Mon, Dec 29", "EEE, MMM d"),
    FULL_DAY("Monday, December 29", "EEEE, MMMM d"),
    NUMERIC("29 / 12 / 2026", "dd / MM / yyyy"),
    DAY_FIRST("29 Dec", "d MMM"),
}

enum class UnlockMethod(val label: String, val description: String) {
    SWIPE_ONLY("Swipe Only", "Smooth upward swipe directly to Android unlock"),
    PIN("PIN Code", "Circular numeric keypad with 4 or 6 digits"),
    PASSWORD("Password", "Alphanumeric entry with show/hide toggle"),
    PATTERN("Pattern", "Fluid 9-dot pattern connection grid"),
}

enum class AccentPreset(val label: String, val colorHex: Long) {
    ELECTRIC_BLUE("Electric Blue", 0xFF2E7DFF),
    SKY_CYAN("Sky Cyan", 0xFF38BDF8),
    CRIMSON_RED("PD Red", 0xFFEF3E4A),
    ROYAL_INDIGO("Royal Indigo", 0xFF6366F1),
    PURE_WHITE("Pure White", 0xFFFFFFFF),
}

enum class SegmentationMode(val label: String, val description: String) {
    AUTO("Smart Auto", "Uses ML Kit for people, saliency fallback for objects"),
    PORTRAIT_ML("Portrait ML", "On-device ML Kit Selfie Segmentation"),
    OBJECT_SALIENCY("Object / Scene", "Color & contrast extraction for flowers, trees, pets"),
}

enum class GestureSensitivity(val label: String, val distanceDp: Float, val minVelocityPx: Float) {
    LIGHT("Light (Quick)", 52f, 520f),
    BALANCED("Balanced", 76f, 750f),
    FIRM("Firm", 112f, 1050f),
}

enum class AnimationIntensity(val label: String, val parallaxMaxDp: Float, val durationScale: Float) {
    REDUCED("Battery Saver", 0f, 0.7f),
    SUBTLE("Subtle", 8f, 1.0f),
    EXPRESSIVE("Expressive", 16f, 1.15f),
}

enum class UnlockLightStyle(val label: String) {
    AURORA_WAVE("Aurora Wave"),
    HORIZON_BLOOM("Horizon Bloom"),
    MINIMAL_FADE("Minimal Fade"),
}

enum class ClockColorMode(val label: String) {
    AUTO_CONTRAST("Auto"),
    WHITE("White"),
    ACCENT("Accent"),
    ICE_BLUE("Ice Blue"),
    SOFT_GOLD("Warm Gold"),
    OBSIDIAN("Dark Ink"),
}

enum class StatusBarStyle(val label: String) {
    MINIMAL("Minimal"),
    FROSTED_PILL("Frosted Pill"),
    BOLD_OLED("Bold OLED"),
}

enum class IntegrationHealth(val label: String) {
    ENABLED_RUNNING("Enabled & Running"),
    ENABLED_STOPPED("Enabled · Service Stopped"),
    NEEDS_SETUP("Needs Permissions"),
    DISABLED("Disabled"),
}

data class IntegrationStatusSnapshot(
    val userEnabled: Boolean = false,
    val isServiceActuallyRunning: Boolean = false,
    val areNotificationsAllowed: Boolean = true,
    val isBatteryUnrestricted: Boolean = false,
    val canUseFullScreenIntent: Boolean = true,
    val isDeviceKeyguardSecure: Boolean = false,
) {
    val health: IntegrationHealth
        get() = when {
            !userEnabled -> IntegrationHealth.DISABLED
            !areNotificationsAllowed || !canUseFullScreenIntent -> IntegrationHealth.NEEDS_SETUP
            isServiceActuallyRunning -> IntegrationHealth.ENABLED_RUNNING
            else -> IntegrationHealth.ENABLED_STOPPED
        }
}

@Serializable
data class WallpaperItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isBundled: Boolean,
    val drawableName: String? = null,
    val localFilePath: String? = null,
    val sourceUriString: String? = null,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val recommendedMode: String = SegmentationMode.AUTO.name,
    val defaultClockYOffset: Float = 0.0f,
    val defaultSubjectScale: Float = 1.0f,
    val defaultClockSizeSp: Float = 112f,
)

data class LockScreenConfig(
    val selectedWallpaperId: String = "builtin_woman",
    val depthEffectEnabled: Boolean = true,
    val segmentationMode: SegmentationMode = SegmentationMode.AUTO,
    val maskThreshold: Float = 0.48f,
    val edgeFeatherPx: Float = 3.0f,
    val edgeDecontamination: Boolean = true,
    val subjectScale: Float = 1.0f,
    val subjectOffsetX: Float = 0f,
    val subjectOffsetY: Float = 0f,
    val clockStyle: ClockStylePreset = ClockStylePreset.CLASSIC_DEPTH,
    val clockFont: ClockFontFamily = ClockFontFamily.OUTFIT,
    val clockSizeSp: Float = 116f,
    val clockWeightValue: Int = 700,
    val clockOffsetY: Float = -0.02f,
    val clockOpacity: Float = 0.96f,
    val clockColorMode: ClockColorMode = ClockColorMode.AUTO_CONTRAST,
    val use24HourFormat: Boolean = true,
    val showDate: Boolean = true,
    val dateFormat: DateFormatOption = DateFormatOption.SHORT_DAY,
    val showCustomStatusBar: Boolean = true,
    val showStatusCarrier: Boolean = true,
    val showStatusNetwork: Boolean = true,
    val showStatusBatteryPercent: Boolean = true,
    val showStatusBatteryIcon: Boolean = true,
    val showStatusTime: Boolean = false,
    val statusBarStyle: StatusBarStyle = StatusBarStyle.MINIMAL,
    val showShortcuts: Boolean = true,
    val showCaptionTag: Boolean = true,
    val captionText: String = "",
    val accentPreset: AccentPreset = AccentPreset.ELECTRIC_BLUE,
    val backgroundBlurRadius: Float = 0f,
    val backgroundDimAlpha: Float = 0.08f,
    val surfaceTransparency: Float = 0.72f,
    val animationIntensity: AnimationIntensity = AnimationIntensity.SUBTLE,
    val unlockLightStyle: UnlockLightStyle = UnlockLightStyle.AURORA_WAVE,
    val unlockMethod: UnlockMethod = UnlockMethod.SWIPE_ONLY,
    val pinLength: Int = 4,
    val gestureSensitivity: GestureSensitivity = GestureSensitivity.LIGHT,
    val hapticFeedbackEnabled: Boolean = true,
    val activeCompanionEnabled: Boolean = false,
    val maxProcessingSizePx: Int = 1080,
)

sealed interface DepthProcessingState {
    data object Idle : DepthProcessingState
    data class Processing(val stageLabel: String) : DepthProcessingState
    data class Ready(
        val wallpaperId: String,
        val foregroundMaskPath: String?,
        val engineUsed: String,
        val coveragePercent: Int,
        val autoClockDark: Boolean,
        val hasManualEdits: Boolean,
        val processingTimeMs: Long = 0L,
        val fromCache: Boolean = false,
    ) : DepthProcessingState
    data class Fallback(val reason: String, val autoClockDark: Boolean) : DepthProcessingState
    data class Error(val message: String) : DepthProcessingState
}

data class SystemStatusSnapshot(
    val carrierLabel: String = "No SIM",
    val isWifiConnected: Boolean = false,
    val isCellularConnected: Boolean = false,
    val signalLevel: Int = 0, // 0..4
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val nextAlarmLabel: String? = null,
    val hasFlashlight: Boolean = false,
    val isFlashlightOn: Boolean = false,
    val isKeyguardSecure: Boolean = false,
)

sealed interface AuthVerificationResult {
    data object Success : AuthVerificationResult
    data class Failed(val remainingAttempts: Int) : AuthVerificationResult
    data class LockedOut(val secondsRemaining: Long) : AuthVerificationResult
    data object NotConfigured : AuthVerificationResult
}
