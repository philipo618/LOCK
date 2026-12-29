package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.GestureSensitivity
import com.example.data.model.UnlockLightStyle
import com.example.ui.theme.PureWhite

/**
 * Fluid short-swipe unlock interaction overlay featuring:
 * - Short upward swipe gesture with velocity detection & cancellation
 * - Aurora light-wave arc blooming up smoothly with drag progress
 * - Accessible tap/button unlock alternative
 * - Frosted circular Flashlight & Camera shortcuts
 */
@Composable
fun SwipeUnlockOverlay(
    accentColor: Color,
    lightStyle: UnlockLightStyle,
    sensitivity: GestureSensitivity,
    showShortcuts: Boolean,
    hasFlashlight: Boolean,
    isFlashlightOn: Boolean,
    dragProgress: Float,
    onDragProgressChange: (Float) -> Unit,
    onUnlockTriggered: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { sensitivity.distanceDp.dp.toPx() }
    val pulseTransition = rememberInfiniteTransition(label = "chevron_pulse")
    val chevronOffset by pulseTransition.animateFloat(
        initialValue = 2f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "chevron_y"
    )
    val chevronAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.98f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "chevron_alpha"
    )

    val unlockAccessibility = stringResource(R.string.accessibility_unlock)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(thresholdPx) {
                var accumulatedUp = 0f
                var lastDragTime = System.currentTimeMillis()
                var lastDeltaY = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        accumulatedUp = 0f
                        lastDeltaY = 0f
                        lastDragTime = System.currentTimeMillis()
                    },
                    onVerticalDrag = { _, dragAmount ->
                        val now = System.currentTimeMillis()
                        val dt = (now - lastDragTime).coerceAtLeast(1L)
                        lastDeltaY = dragAmount / (dt / 1000f)
                        lastDragTime = now
                        accumulatedUp = (accumulatedUp - dragAmount).coerceAtLeast(0f)
                        val progress = (accumulatedUp / (thresholdPx * 1.45f)).coerceIn(0f, 1f)
                        onDragProgressChange(progress)
                    },
                    onDragEnd = {
                        val isFastSwipe = -lastDeltaY >= sensitivity.minVelocityPx && accumulatedUp > thresholdPx * 0.35f
                        if (accumulatedUp >= thresholdPx || isFastSwipe) {
                            onUnlockTriggered()
                        } else {
                            onDragProgressChange(0f)
                        }
                    },
                    onDragCancel = {
                        onDragProgressChange(0f)
                    }
                )
            }
    ) {
        // Aurora curved light wave rising dynamically with upward swipe
        if (dragProgress > 0.01f && lightStyle != UnlockLightStyle.MINIMAL_FADE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseH = size.height
                val peakY = baseH - (baseH * (0.14f + dragProgress * 0.36f))
                val wavePath = Path().apply {
                    moveTo(0f, baseH)
                    lineTo(0f, baseH - baseH * 0.04f)
                    cubicTo(
                        size.width * 0.32f, baseH - baseH * 0.06f,
                        size.width * 0.38f, peakY,
                        size.width * 0.5f, peakY
                    )
                    cubicTo(
                        size.width * 0.62f, peakY,
                        size.width * 0.68f, baseH - baseH * 0.06f,
                        size.width, baseH - baseH * 0.04f
                    )
                    lineTo(size.width, baseH)
                    close()
                }
                drawPath(
                    path = wavePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = (dragProgress * 0.45f).coerceIn(0f, 0.48f)),
                            Color.Transparent,
                        ),
                        startY = peakY,
                        endY = baseH,
                    )
                )
                if (lightStyle == UnlockLightStyle.AURORA_WAVE) {
                    val strokePath = Path().apply {
                        moveTo(0f, baseH - baseH * 0.04f)
                        cubicTo(
                            size.width * 0.32f, baseH - baseH * 0.06f,
                            size.width * 0.38f, peakY,
                            size.width * 0.5f, peakY
                        )
                        cubicTo(
                            size.width * 0.62f, peakY,
                            size.width * 0.68f, baseH - baseH * 0.06f,
                            size.width, baseH - baseH * 0.04f
                        )
                    }
                    drawPath(
                        path = strokePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                PureWhite.copy(alpha = dragProgress * 0.72f),
                                accentColor.copy(alpha = dragProgress * 0.95f),
                                PureWhite.copy(alpha = dragProgress * 0.72f),
                                Color.Transparent,
                            )
                        ),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }

        // Bottom controls area
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (showShortcuts) {
                ShortcutCircleButton(
                    icon = if (isFlashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    contentDescription = stringResource(R.string.shortcut_flashlight),
                    active = isFlashlightOn,
                    accentColor = accentColor,
                    enabled = hasFlashlight,
                    testTag = "flashlight_shortcut_button",
                    onClick = onToggleFlashlight,
                    modifier = Modifier.alpha(1f - dragProgress * 0.6f),
                )
            } else {
                Spacer(modifier = Modifier.size(52.dp))
            }

            // Center swipe indicator pill (also tappable for TalkBack / accessibility)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onUnlockTriggered)
                    .semantics { contentDescription = unlockAccessibility }
                    .testTag("swipe_unlock_pill")
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardDoubleArrowUp,
                    contentDescription = null,
                    tint = if (dragProgress > 0.4f) accentColor else PureWhite.copy(alpha = chevronAlpha),
                    modifier = Modifier
                        .size(28.dp)
                        .offset(y = (chevronOffset - dragProgress * 18f).dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.36f + dragProgress * 0.14f),
                ) {
                    Text(
                        text = if (dragProgress >= 0.68f) {
                            stringResource(R.string.release_to_unlock)
                        } else {
                            stringResource(R.string.swipe_up_to_unlock)
                        },
                        color = PureWhite.copy(alpha = 0.94f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            if (showShortcuts) {
                ShortcutCircleButton(
                    icon = Icons.Rounded.CameraAlt,
                    contentDescription = stringResource(R.string.shortcut_camera),
                    active = false,
                    accentColor = accentColor,
                    enabled = true,
                    testTag = "camera_shortcut_button",
                    onClick = onOpenCamera,
                    modifier = Modifier.alpha(1f - dragProgress * 0.6f),
                )
            } else {
                Spacer(modifier = Modifier.size(52.dp))
            }
        }
    }
}

@Composable
private fun ShortcutCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    accentColor: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        active -> PureWhite
        else -> Color.Black.copy(alpha = 0.42f)
    }
    val iconTint = when {
        active -> Color(0xFF0A1628)
        enabled -> PureWhite.copy(alpha = 0.94f)
        else -> PureWhite.copy(alpha = 0.35f)
    }
    Surface(
        shape = CircleShape,
        color = bgColor,
        modifier = modifier
            .size(52.dp)
            .testTag(testTag),
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (active) Brush.radialGradient(listOf(PureWhite, accentColor.copy(alpha = 0.25f)))
                    else Brush.radialGradient(listOf(Color.Transparent, Color.Transparent))
                ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
