package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.depth.BitmapProcessor
import com.example.data.model.ClockColorMode
import com.example.data.model.ClockStylePreset
import com.example.data.model.LockScreenConfig
import com.example.data.model.SystemStatusSnapshot
import com.example.ui.theme.DarkInkClock
import com.example.ui.theme.IceBlueClock
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldClock
import com.example.ui.theme.toComposeFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Core 3-layer iPhone-style Depth Effect renderer:
 * Layer 1: Background wallpaper (parallax + optional frosted blur + subtle dimming/unlock bloom)
 * Layer 2: Date, lock glyph, and large customizable clock
 * Layer 3: Extracted foreground subject cutout rendered directly ABOVE the clock digits
 */
@Composable
fun DepthLockCanvas(
    config: LockScreenConfig,
    backgroundBitmap: Bitmap?,
    foregroundBitmap: Bitmap?,
    autoClockDark: Boolean,
    systemStatus: SystemStatusSnapshot,
    parallaxNormalized: Offset = Offset.Zero,
    swipeProgress: Float = 0f, // 0f idle -> 1f unlocking
    extraBlurAmount: Float = 0f,
    showLockIcon: Boolean = true,
    clockScaleFactor: Float = 1f, // scales down nicely for mini studio preview cards
    modifier: Modifier = Modifier,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val delayToNextMinute = 60_000L - (nowMillis % 60_000L) + 120L
            delay(delayToNextMinute.coerceIn(1000L, 60_000L))
        }
    }

    val totalBlur = (config.backgroundBlurRadius + extraBlurAmount).coerceIn(0f, 24f)
    val blurredBg = remember(backgroundBitmap, (totalBlur / 2f).roundToInt()) {
        if (backgroundBitmap != null && totalBlur >= 1f) {
            BitmapProcessor.createFrostedBlurBitmap(backgroundBitmap, totalBlur)
        } else {
            null
        }
    }

    val bgImageBitmap = remember(backgroundBitmap, blurredBg) {
        (blurredBg ?: backgroundBitmap)?.asImageBitmap()
    }
    val fgImageBitmap = remember(foregroundBitmap) {
        foregroundBitmap?.asImageBitmap()
    }

    val parallaxMaxPx = config.animationIntensity.parallaxMaxDp
    val accentColor = Color(config.accentPreset.colorHex)

    val clockColor = remember(config.clockColorMode, autoClockDark, config.accentPreset) {
        when (config.clockColorMode) {
            ClockColorMode.AUTO_CONTRAST -> if (autoClockDark) DarkInkClock else PureWhite
            ClockColorMode.WHITE -> PureWhite
            ClockColorMode.ACCENT -> accentColor
            ClockColorMode.ICE_BLUE -> IceBlueClock
            ClockColorMode.SOFT_GOLD -> WarmGoldClock
            ClockColorMode.OBSIDIAN -> DarkInkClock
        }
    }

    val timePattern = if (config.use24HourFormat) "HH:mm" else "h:mm"
    val hourPattern = if (config.use24HourFormat) "HH" else "hh"
    val minPattern = "mm"
    val timeText = remember(nowMillis, timePattern) {
        SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(nowMillis))
    }
    val hourText = remember(nowMillis, hourPattern) {
        SimpleDateFormat(hourPattern, Locale.getDefault()).format(Date(nowMillis))
    }
    val minText = remember(nowMillis, minPattern) {
        SimpleDateFormat(minPattern, Locale.getDefault()).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis, config.dateFormat) {
        SimpleDateFormat(config.dateFormat.pattern, Locale.getDefault()).format(Date(nowMillis))
    }

    val fontFamily = config.clockFont.toComposeFontFamily()
    val fontWeight = FontWeight(config.clockWeightValue.coerceIn(300, 900))
    val scaledClockSp = (config.clockSizeSp * clockScaleFactor).sp
    val isDarkInk = clockColor == DarkInkClock
    val textShadow = remember(isDarkInk) {
        Shadow(
            color = if (isDarkInk) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.35f),
            offset = Offset(0f, 4f),
            blurRadius = 18f,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NavyVoid)
            .clipToBounds()
    ) {
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

        // Slight zoom buffer so parallax never exposes black borders
        val baseLayerScale = 1.035f + (swipeProgress * 0.05f)
        val bgOffsetX = parallaxNormalized.x * parallaxMaxPx * 1.15f
        val bgOffsetY = parallaxNormalized.y * parallaxMaxPx * 1.15f
        val fgOffsetX = parallaxNormalized.x * parallaxMaxPx * 2.15f
        val fgOffsetY = parallaxNormalized.y * parallaxMaxPx * 2.15f

        // ── LAYER 1: BACKGROUND WALLPAPER ─────────────────────────────────────
        if (bgImageBitmap != null) {
            Image(
                bitmap = bgImageBitmap,
                contentDescription = "Lock screen background wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = baseLayerScale
                        scaleY = baseLayerScale
                        translationX = bgOffsetX.dp.toPx()
                        translationY = bgOffsetY.dp.toPx()
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0A1931), Color(0xFF050B16))
                        )
                    )
            )
        }

        // Subtle readability scrim + brightness bloom during unlock gesture
        val dimAlpha = (config.backgroundDimAlpha * (1f - swipeProgress * 0.65f)).coerceIn(0f, 0.7f)
        if (dimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha))
            )
        }
        // Top subtle atmospheric vignette so date/status stay crisp over bright skies
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height((hPx * 0.28f / densityValue()).dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (isDarkInk) 0.14f else 0.30f),
                            Color.Transparent
                        )
                    )
                )
        )
        // Brightening glow during quick swipe-up unlock
        if (swipeProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = (swipeProgress * 0.14f).coerceIn(0f, 0.18f)))
            )
        }

        // ── LAYER 2: CLOCK, DATE & LOCK INDICATOR (BEHIND SUBJECT) ───────────
        val clockYOffsetPx = (hPx * (0.115f + config.clockOffsetY)) - (swipeProgress * 54f)
        val clockAlpha = (config.clockOpacity * (1f - swipeProgress * 0.45f)).coerceIn(0f, 1f)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .offset {
                    IntOffset(
                        x = (parallaxNormalized.x * parallaxMaxPx * 0.45f * density).roundToInt(),
                        y = clockYOffsetPx.roundToInt(),
                    )
                }
                .alpha(clockAlpha)
                .padding(horizontal = 12.dp),
        ) {
            if (showLockIcon && clockScaleFactor >= 0.5f) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Locked",
                    tint = clockColor.copy(alpha = 0.85f),
                    modifier = Modifier.size((18f * clockScaleFactor).dp),
                )
                Spacer(modifier = Modifier.height((6f * clockScaleFactor).dp))
            }

            if (config.showDate) {
                Text(
                    text = dateText,
                    color = clockColor.copy(alpha = 0.92f),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (20f * clockScaleFactor).sp,
                    letterSpacing = 0.2.sp,
                    style = TextStyle(shadow = textShadow),
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height((2f * clockScaleFactor).dp))
            }

            when (config.clockStyle) {
                ClockStylePreset.STACKED_BOLD -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.offset(y = (-8f * clockScaleFactor).dp)
                    ) {
                        Text(
                            text = hourText,
                            color = clockColor,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = scaledClockSp * 0.98f,
                            lineHeight = scaledClockSp * 0.86f,
                            letterSpacing = (-2f).sp,
                            style = TextStyle(shadow = textShadow),
                        )
                        Text(
                            text = minText,
                            color = clockColor.copy(alpha = 0.92f),
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = scaledClockSp * 0.98f,
                            lineHeight = scaledClockSp * 0.86f,
                            letterSpacing = (-2f).sp,
                            style = TextStyle(shadow = textShadow),
                        )
                    }
                }

                ClockStylePreset.EDITORIAL_SERIF -> {
                    Text(
                        text = timeText,
                        color = clockColor,
                        fontFamily = com.example.ui.theme.PlayfairDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = scaledClockSp * 0.92f,
                        letterSpacing = (-1f).sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TextStyle(shadow = textShadow),
                    )
                }

                ClockStylePreset.MINIMAL_THIN -> {
                    Text(
                        text = timeText,
                        color = clockColor.copy(alpha = 0.90f),
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = scaledClockSp * 0.90f,
                        letterSpacing = 2.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TextStyle(shadow = textShadow),
                    )
                }

                ClockStylePreset.SPORT_TALL -> {
                    Text(
                        text = timeText,
                        color = clockColor,
                        fontFamily = com.example.ui.theme.BebasNeueFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = scaledClockSp * 1.18f,
                        letterSpacing = 3.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TextStyle(shadow = textShadow),
                    )
                }

                ClockStylePreset.CLASSIC_DEPTH -> {
                    Text(
                        text = timeText,
                        color = clockColor,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = scaledClockSp,
                        letterSpacing = (-2.5f).sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TextStyle(shadow = textShadow),
                    )
                }
            }
        }

        // ── LAYER 3: FOREGROUND SUBJECT CUTOUT (IN FRONT OF CLOCK) ───────────
        if (config.depthEffectEnabled && fgImageBitmap != null && extraBlurAmount < 6f) {
            val fgFade = (1f - (extraBlurAmount / 6f)).coerceIn(0f, 1f)
            Image(
                bitmap = fgImageBitmap,
                contentDescription = "Foreground depth subject layer",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = fgFade
                        scaleX = baseLayerScale * config.subjectScale
                        scaleY = baseLayerScale * config.subjectScale
                        translationX = (fgOffsetX.dp.toPx()) + (wPx * config.subjectOffsetX)
                        translationY = (fgOffsetY.dp.toPx()) + (hPx * config.subjectOffsetY)
                    }
            )
        }

        // Bottom subtle readability gradient for swipe prompt and shortcuts
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height((hPx * 0.25f / densityValue()).dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f))
                    )
                )
        )

        // Optional compact info chip (personal caption OR genuine next alarm — never fake weather)
        if (config.showCaptionTag && clockScaleFactor >= 0.6f) {
            val chipText = when {
                config.captionText.isNotBlank() -> config.captionText
                systemStatus.nextAlarmLabel != null -> systemStatus.nextAlarmLabel
                else -> null
            }
            if (chipText != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.34f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 22.dp, bottom = 122.dp)
                        .alpha(1f - swipeProgress)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        if (config.captionText.isBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = "Next alarm",
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = chipText,
                            color = PureWhite.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Fluid edge glow accent while swiping up
        if (swipeProgress > 0.02f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val glowHeight = size.height * (0.28f + swipeProgress * 0.55f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            accentColor.copy(alpha = swipeProgress * 0.22f),
                            accentColor.copy(alpha = swipeProgress * 0.42f),
                        ),
                        startY = size.height - glowHeight,
                        endY = size.height
                    )
                )
            }
        }
    }
}

@Composable
private fun densityValue(): Float = androidx.compose.ui.platform.LocalDensity.current.density
