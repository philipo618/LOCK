package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LockScreenConfig
import com.example.data.model.StatusBarStyle
import com.example.data.model.SystemStatusSnapshot
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.PdCrimson
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Custom lock screen status bar driven strictly by genuine Android system telemetry.
 * Fully configurable via LockScreenConfig (carrier, network, battery %, battery icon, mini time, visual style).
 */
@Composable
fun StatusInfoBar(
    status: SystemStatusSnapshot,
    config: LockScreenConfig = LockScreenConfig(),
    tintColor: Color = PureWhite,
    modifier: Modifier = Modifier,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(config.showStatusTime) {
        if (!config.showStatusTime) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            val delayMs = 60_000L - (nowMs % 60_000L) + 120L
            delay(delayMs.coerceIn(1000L, 60_000L))
        }
    }

    val effectiveTint = if (config.statusBarStyle == StatusBarStyle.BOLD_OLED) PureWhite else tintColor
    val pillBg = when (config.statusBarStyle) {
        StatusBarStyle.MINIMAL -> Color.Transparent
        StatusBarStyle.FROSTED_PILL -> Color.Black.copy(alpha = 0.34f)
        StatusBarStyle.BOLD_OLED -> Color.Black.copy(alpha = 0.72f)
    }
    val timeText = remember(nowMs, config.use24HourFormat) {
        val pattern = if (config.use24HourFormat) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(nowMs))
    }

    val leftItemsPresent = config.showStatusTime || config.showStatusCarrier
    val rightItemsPresent = config.showStatusNetwork || config.showStatusBatteryPercent || config.showStatusBatteryIcon
    if (!leftItemsPresent && !rightItemsPresent) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left cluster (optional mini time + genuine carrier name)
        if (leftItemsPresent) {
            StatusPillContainer(background = pillBg, isMinimal = config.statusBarStyle == StatusBarStyle.MINIMAL) {
                if (config.showStatusTime) {
                    Text(
                        text = timeText,
                        color = effectiveTint.copy(alpha = 0.96f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                if (config.showStatusCarrier) {
                    Text(
                        text = status.carrierLabel,
                        color = effectiveTint.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        } else {
            // Keep right cluster aligned cleanly
            Text(text = "", fontSize = 1.sp)
        }

        // Right cluster (signal bars, Wi-Fi, battery %, battery icon/charging)
        if (rightItemsPresent) {
            StatusPillContainer(background = pillBg, isMinimal = config.statusBarStyle == StatusBarStyle.MINIMAL) {
                if (config.showStatusNetwork) {
                    SignalBars(
                        level = status.signalLevel,
                        tint = effectiveTint,
                        modifier = Modifier.size(width = 16.dp, height = 11.dp),
                    )
                    Icon(
                        imageVector = if (status.isWifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        contentDescription = if (status.isWifiConnected) "Wi-Fi connected" else "Wi-Fi disconnected",
                        tint = effectiveTint.copy(alpha = if (status.isWifiConnected) 0.95f else 0.45f),
                        modifier = Modifier.size(14.dp),
                    )
                }

                if (config.showStatusBatteryPercent || config.showStatusBatteryIcon) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (config.showStatusBatteryPercent) {
                            Text(
                                text = "${status.batteryPercent}%",
                                color = effectiveTint.copy(alpha = 0.95f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (config.showStatusBatteryIcon) {
                            if (status.isCharging) {
                                Icon(
                                    imageVector = Icons.Rounded.BatteryChargingFull,
                                    contentDescription = "Charging",
                                    tint = EmeraldStatus,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                BatteryBadge(
                                    percent = status.batteryPercent,
                                    tint = effectiveTint,
                                    modifier = Modifier.size(width = 24.dp, height = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPillContainer(
    background: Color,
    isMinimal: Boolean,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    if (isMinimal) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    } else {
        Surface(
            shape = RoundedCornerShape(50),
            color = background,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun SignalBars(
    level: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barCount = 4
        val gap = 2.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val barHeight = size.height * ((i + 1) / barCount.toFloat())
            val x = i * (barWidth + gap)
            val y = size.height - barHeight
            val active = i < level
            drawRoundRect(
                color = tint.copy(alpha = if (active) 0.95f else 0.30f),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            )
        }
    }
}

@Composable
private fun BatteryBadge(
    percent: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val capWidth = 2.dp.toPx()
        val bodyWidth = size.width - capWidth - 1.5.dp.toPx()
        val stroke = 1.2.dp.toPx()
        drawRoundRect(
            color = tint.copy(alpha = 0.85f),
            topLeft = Offset(0f, stroke / 2),
            size = Size(bodyWidth, size.height - stroke),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = tint.copy(alpha = 0.85f),
            topLeft = Offset(bodyWidth + 1.5.dp.toPx(), size.height * 0.28f),
            size = Size(capWidth, size.height * 0.44f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
        val innerPad = 2.2.dp.toPx()
        val maxFill = (bodyWidth - innerPad * 2).coerceAtLeast(1f)
        val fillWidth = maxFill * (percent.coerceIn(0, 100) / 100f)
        val fillColor = if (percent <= 15) PdCrimson else tint.copy(alpha = 0.95f)
        drawRoundRect(
            color = fillColor,
            topLeft = Offset(innerPad, innerPad),
            size = Size(fillWidth, size.height - innerPad * 2),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )
    }
}
