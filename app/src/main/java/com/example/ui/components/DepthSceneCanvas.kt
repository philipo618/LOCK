package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.depth.BitmapProcessor
import com.example.data.model.ClockAlign
import com.example.data.model.ClockColorMode
import com.example.data.model.ClockFontFamily
import com.example.data.model.ClockStylePreset
import com.example.data.model.DepthConfig
import com.example.data.model.SceneEffectMode
import com.example.data.model.WeatherSnapshot
import com.example.system.isSystemReducedMotionEnabled
import com.example.ui.theme.BebasNeueFont
import com.example.ui.theme.BlushRoseClock
import com.example.ui.theme.DarkInkClock
import com.example.ui.theme.IceBlueClock
import com.example.ui.theme.MintFrostClock
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.PlayfairDisplayFont
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldClock
import com.example.ui.theme.toComposeFontFamily
import com.example.wallpaper.WallpaperExporter
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Core 3-layer Depth Effect & 3D Scene renderer shared identically across Home preview,
 * Create studio, Effects lab, and Full-Screen Live Preview.
 *
 * Layer 1: Background image (color-graded, optional frosted blur, perspective plane)
 * Layer 2: Large customizable clock, date, and optional real weather widget
 * Layer 3: Extracted foreground subject cutout rendered directly ABOVE the clock
 */
@Composable
fun DepthSceneCanvas(
    config: DepthConfig,
    backgroundBitmap: Bitmap?,
    foregroundBitmap: Bitmap?,
    autoClockDark: Boolean,
    weather: WeatherSnapshot?,
    parallaxNormalized: Offset = Offset.Zero,
    enableAmbientMotion: Boolean = false,
    showClockOverlay: Boolean = true,
    clockScaleFactor: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reducedMotion = remember(config.respectReducedMotion) {
        config.respectReducedMotion && isSystemReducedMotionEnabled(context)
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(config.showSeconds) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val step = if (config.showSeconds) 1_000L else (60_000L - (nowMillis % 60_000L) + 120L)
            delay(step.coerceIn(500L, 60_000L))
        }
    }

    // Subtle organic ambient drift for Scene preview when sensors are idle
    val ambientPhase = if (enableAmbientMotion && !reducedMotion && config.sceneEffectMode != SceneEffectMode.STATIC) {
        val transition = rememberInfiniteTransition(label = "scene_ambient")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "scene_phase",
        ).value
    } else {
        0f
    }

    val effectiveParallax = remember(parallaxNormalized, ambientPhase, config.sceneEffectMode, config.sceneIntensity, reducedMotion) {
        if (reducedMotion || config.sceneEffectMode == SceneEffectMode.STATIC) {
            Offset.Zero
        } else {
            val intensity = config.sceneIntensity.coerceIn(0f, 1f)
            val baseX = parallaxNormalized.x
            val baseY = parallaxNormalized.y
            val ambientX = if (enableAmbientMotion && kotlin.math.abs(baseX) < 0.08f) sin(ambientPhase) * 0.38f else 0f
            val ambientY = if (enableAmbientMotion && kotlin.math.abs(baseY) < 0.08f) sin(ambientPhase * 0.7f + 1.1f) * 0.24f else 0f
            Offset((baseX + ambientX).coerceIn(-1.2f, 1.2f) * intensity, (baseY + ambientY).coerceIn(-1.2f, 1.2f) * intensity)
        }
    }

    val blurredBg = remember(backgroundBitmap, (config.backgroundBlurRadius / 1.5f).roundToInt()) {
        if (backgroundBitmap != null && config.backgroundBlurRadius >= 1f) {
            BitmapProcessor.createFrostedBlurBitmap(backgroundBitmap, config.backgroundBlurRadius)
        } else {
            null
        }
    }
    val bgImageBitmap = remember(backgroundBitmap, blurredBg) {
        (blurredBg ?: backgroundBitmap)?.asImageBitmap()
    }
    val fgImageBitmap = remember(foregroundBitmap) { foregroundBitmap?.asImageBitmap() }

    val colorFilter = remember(config.bgBrightness, config.bgContrast, config.bgSaturation, config.bgTemperature) {
        val cm = WallpaperExporter.buildAdjustmentColorMatrix(
            brightness = config.bgBrightness,
            contrast = config.bgContrast,
            saturation = config.bgSaturation,
            temperature = config.bgTemperature,
        )
        ColorFilter.colorMatrix(ColorMatrix(cm.array))
    }

    val accentColor = Color(config.themePalette.accentHex)
    val clockColor = remember(config.clockColorMode, autoClockDark, accentColor) {
        when (config.clockColorMode) {
            ClockColorMode.AUTO_CONTRAST -> if (autoClockDark) DarkInkClock else PureWhite
            ClockColorMode.WHITE -> PureWhite
            ClockColorMode.BLUSH_ROSE -> BlushRoseClock
            ClockColorMode.ICE_BLUE -> IceBlueClock
            ClockColorMode.SOFT_GOLD -> WarmGoldClock
            ClockColorMode.MINT_FROST -> MintFrostClock
            ClockColorMode.ACCENT -> accentColor
            ClockColorMode.OBSIDIAN -> DarkInkClock
        }
    }
    val isDarkInk = clockColor == DarkInkClock
    val textShadow = remember(isDarkInk) {
        Shadow(
            color = if (isDarkInk) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.36f),
            offset = Offset(0f, 4f),
            blurRadius = 18f,
        )
    }

    val timePattern = when {
        config.use24HourFormat && config.showSeconds -> "HH:mm:ss"
        config.use24HourFormat -> "HH:mm"
        config.showSeconds -> "h:mm:ss"
        else -> "h:mm"
    }
    val hourPattern = if (config.use24HourFormat) "HH" else "hh"
    val timeText = remember(nowMillis, timePattern) {
        SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(nowMillis))
    }
    val hourText = remember(nowMillis, hourPattern) {
        SimpleDateFormat(hourPattern, Locale.getDefault()).format(Date(nowMillis))
    }
    val minText = remember(nowMillis) {
        SimpleDateFormat("mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis, config.dateFormat) {
        SimpleDateFormat(config.dateFormat.pattern, Locale.getDefault()).format(Date(nowMillis))
    }

    val fontFamily = config.clockFont.toComposeFontFamily()
    val fontWeight = FontWeight(config.clockWeightValue.coerceIn(200, 900))
    val scaledClockSp = (config.clockSizeSp * clockScaleFactor).sp
    val density = LocalDensity.current.density

    val is3D = config.sceneEffectMode == SceneEffectMode.DYNAMIC_3D && !reducedMotion
    val parallaxScaleDp = when (config.sceneEffectMode) {
        SceneEffectMode.STATIC -> 0f
        SceneEffectMode.SUBTLE_PARALLAX -> 10f
        SceneEffectMode.DYNAMIC_3D -> 18f
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NavyVoid)
            .clipToBounds()
    ) {
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

        val baseZoom = if (config.sceneEffectMode == SceneEffectMode.STATIC) 1.0f else 1.06f
        val bgOffX = effectiveParallax.x * parallaxScaleDp * 0.9f
        val bgOffY = effectiveParallax.y * parallaxScaleDp * 0.9f
        val clockOffX = effectiveParallax.x * parallaxScaleDp * 0.4f
        val clockOffY = effectiveParallax.y * parallaxScaleDp * 0.4f
        val fgOffX = effectiveParallax.x * parallaxScaleDp * 1.9f
        val fgOffY = effectiveParallax.y * parallaxScaleDp * 1.9f
        val rotY = if (is3D) effectiveParallax.x * 5.5f else 0f
        val rotX = if (is3D) -effectiveParallax.y * 4.5f else 0f

        // ── LAYER 1: BACKGROUND WALLPAPER ─────────────────────────────────────
        if (bgImageBitmap != null) {
            Image(
                bitmap = bgImageBitmap,
                contentDescription = "Wallpaper background layer",
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = baseZoom
                        scaleY = baseZoom
                        translationX = bgOffX.dp.toPx()
                        translationY = bgOffY.dp.toPx()
                        rotationX = rotX * 0.45f
                        rotationY = rotY * 0.45f
                        cameraDistance = 14f * density
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF0A1931), Color(0xFF050B16)))
                    )
            )
        }

        if (config.backgroundDimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = config.backgroundDimAlpha.coerceIn(0f, 0.65f)))
            )
        }

        // Top subtle atmospheric vignette for readability
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height((hPx * 0.28f / density).dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = if (isDarkInk) 0.14f else 0.30f), Color.Transparent)
                    )
                )
        )

        // ── LAYER 2: CLOCK, DATE & OPTIONAL WEATHER (BEHIND SUBJECT) ─────────
        if (showClockOverlay) {
            val horizAlign = when (config.clockAlign) {
                ClockAlign.START -> Alignment.Start
                ClockAlign.CENTER -> Alignment.CenterHorizontally
                ClockAlign.END -> Alignment.End
            }
            val textAlign = when (config.clockAlign) {
                ClockAlign.START -> TextAlign.Start
                ClockAlign.CENTER -> TextAlign.Center
                ClockAlign.END -> TextAlign.End
            }

            Column(
                horizontalAlignment = horizAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = (22f * clockScaleFactor).dp)
                    .offset {
                        IntOffset(
                            x = (wPx * config.clockOffsetX + clockOffX * density).roundToInt(),
                            y = (hPx * (0.125f + config.clockOffsetY) + clockOffY * density).roundToInt(),
                        )
                    }
                    .graphicsLayer {
                        alpha = config.clockOpacity.coerceIn(0.30f, 1f)
                        rotationX = rotX * 0.25f
                        rotationY = rotY * 0.25f
                        cameraDistance = 14f * density
                    }
            ) {
                if (config.showDate) {
                    Text(
                        text = dateText,
                        color = clockColor.copy(alpha = 0.92f),
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (19f * clockScaleFactor).sp,
                        letterSpacing = 0.2.sp,
                        textAlign = textAlign,
                        style = TextStyle(shadow = textShadow),
                        maxLines = 1,
                    )
                }

                if (config.showWeatherWidget && weather != null && !weather.isError && !weather.temperatureC.isNaN()) {
                    Spacer(modifier = Modifier.height((3f * clockScaleFactor).dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((4f * clockScaleFactor).dp),
                    ) {
                        Icon(
                            imageVector = weatherIconForWmo(weather.weatherCode),
                            contentDescription = weather.conditionLabel,
                            tint = clockColor.copy(alpha = 0.90f),
                            modifier = Modifier.size((15f * clockScaleFactor).dp),
                        )
                        Text(
                            text = "${weather.temperatureC.roundToInt()}°C · ${weather.conditionLabel}",
                            color = clockColor.copy(alpha = 0.88f),
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = (14f * clockScaleFactor).sp,
                            style = TextStyle(shadow = textShadow),
                            maxLines = 1,
                        )
                    }
                }

                val clockMod = Modifier.graphicsLayer {
                    scaleX = config.clockWidthScale.coerceIn(0.75f, 1.25f)
                }

                when (config.clockStyle) {
                    ClockStylePreset.STACKED_BOLD -> {
                        val lh = scaledClockSp * config.clockLineHeightFactor.coerceIn(0.72f, 1.2f)
                        Column(horizontalAlignment = horizAlign, modifier = clockMod) {
                            Text(
                                text = hourText,
                                color = clockColor,
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = scaledClockSp * 0.96f,
                                lineHeight = lh,
                                letterSpacing = (config.clockLetterSpacingSp * clockScaleFactor).sp,
                                style = TextStyle(shadow = textShadow),
                            )
                            Text(
                                text = minText,
                                color = clockColor.copy(alpha = 0.92f),
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = scaledClockSp * 0.96f,
                                lineHeight = lh,
                                letterSpacing = (config.clockLetterSpacingSp * clockScaleFactor).sp,
                                style = TextStyle(shadow = textShadow),
                            )
                        }
                    }

                    ClockStylePreset.EDITORIAL_SERIF -> {
                        Text(
                            text = timeText,
                            color = clockColor,
                            fontFamily = PlayfairDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = scaledClockSp * 0.92f,
                            letterSpacing = (config.clockLetterSpacingSp * clockScaleFactor).sp,
                            maxLines = 1,
                            textAlign = textAlign,
                            style = TextStyle(shadow = textShadow),
                            modifier = clockMod,
                        )
                    }

                    ClockStylePreset.MINIMAL_GLASS -> {
                        Text(
                            text = timeText,
                            color = clockColor.copy(alpha = 0.86f),
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Light,
                            fontSize = scaledClockSp * 0.90f,
                            letterSpacing = (config.clockLetterSpacingSp * clockScaleFactor + 1.5f).sp,
                            maxLines = 1,
                            textAlign = textAlign,
                            style = TextStyle(shadow = textShadow),
                            modifier = clockMod,
                        )
                    }

                    ClockStylePreset.SPORT_TALL -> {
                        Text(
                            text = timeText,
                            color = clockColor,
                            fontFamily = BebasNeueFont,
                            fontWeight = FontWeight.Normal,
                            fontSize = scaledClockSp * 1.15f,
                            letterSpacing = (config.clockLetterSpacingSp * clockScaleFactor + 2.5f).sp,
                            maxLines = 1,
                            textAlign = textAlign,
                            style = TextStyle(shadow = textShadow),
                            modifier = clockMod,
                        )
                    }

                    ClockStylePreset.CLASSIC_DEPTH -> {
                        Text(
                            text = timeText,
                            color = clockColor,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight,
                            fontSize = scaledClockSp,
                            letterSpacing = (config.clockLetterSpacingSp * clockScaleFactor).sp,
                            maxLines = 1,
                            textAlign = textAlign,
                            style = TextStyle(shadow = textShadow),
                            modifier = clockMod,
                        )
                    }
                }
            }
        }

        // ── LAYER 3: FOREGROUND SUBJECT CUTOUT (IN FRONT OF CLOCK) ───────────
        if (config.depthEffectEnabled && fgImageBitmap != null) {
            Image(
                bitmap = fgImageBitmap,
                contentDescription = "Foreground depth subject layer",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = baseZoom * config.subjectScale
                        scaleY = baseZoom * config.subjectScale
                        translationX = fgOffX.dp.toPx() + (wPx * config.subjectOffsetX)
                        translationY = fgOffY.dp.toPx() + (hPx * config.subjectOffsetY)
                        rotationX = rotX
                        rotationY = rotY
                        cameraDistance = 14f * density
                    }
            )
        }

        // Optional personal caption tag
        if (config.showCaptionTag && config.captionText.isNotBlank() && clockScaleFactor >= 0.55f) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.36f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, bottom = 22.dp)
            ) {
                Text(
                    text = config.captionText,
                    color = PureWhite.copy(alpha = 0.94f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

fun weatherIconForWmo(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Rounded.WbSunny
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WaterDrop
}
