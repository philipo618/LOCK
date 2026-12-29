package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.SystemStatusSnapshot
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.PdCrimson
import com.example.ui.theme.PureWhite

/**
 * Custom lock screen status bar displaying genuine Android system information:
 * carrier operator, cellular bars, Wi-Fi state, battery percentage, and charging state.
 */
@Composable
fun StatusInfoBar(
    status: SystemStatusSnapshot,
    tintColor: Color = PureWhite,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = status.carrierLabel,
            color = tintColor.copy(alpha = 0.94f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Signal strength bars (real network transport state)
            SignalBars(
                level = status.signalLevel,
                tint = tintColor,
                modifier = Modifier.size(width = 16.dp, height = 11.dp),
            )

            // Wi-Fi icon
            Icon(
                imageVector = if (status.isWifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                contentDescription = if (status.isWifiConnected) "Wi-Fi connected" else "Wi-Fi disconnected",
                tint = tintColor.copy(alpha = if (status.isWifiConnected) 0.95f else 0.45f),
                modifier = Modifier.size(14.dp),
            )

            // Battery percentage & vector battery icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${status.batteryPercent}%",
                    color = tintColor.copy(alpha = 0.95f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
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
                        tint = tintColor,
                        modifier = Modifier.size(width = 24.dp, height = 12.dp),
                    )
                }
            }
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
        // Terminal nub
        drawRoundRect(
            color = tint.copy(alpha = 0.85f),
            topLeft = Offset(bodyWidth + 1.5.dp.toPx(), size.height * 0.28f),
            size = Size(capWidth, size.height * 0.44f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
        val innerPad = 2.2.dp.toPx()
        val maxFill = (bodyWidth - innerPad * 2).coerceAtLeast(1f)
        val fillWidth = maxFill * (percent.coerceIn(0, 100) / 100f)
        val fillColor = when {
            percent <= 15 -> PdCrimson
            else -> tint.copy(alpha = 0.95f)
        }
        drawRoundRect(
            color = fillColor,
            topLeft = Offset(innerPad, innerPad),
            size = Size(fillWidth, size.height - innerPad * 2),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )
    }
}
