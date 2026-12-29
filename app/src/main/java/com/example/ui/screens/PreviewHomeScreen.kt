package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DepthProcessingState
import com.example.data.model.WallpaperItem
import com.example.ui.components.DepthLockCanvas
import com.example.ui.components.StatusInfoBar
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.DarkInkClock
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.PdCrimson
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateTextMuted
import com.example.ui.viewmodel.MainUiState
import java.io.File

@Composable
fun PreviewHomeScreen(
    uiState: MainUiState,
    onLaunchFullPreview: () -> Unit,
    onSelectWallpaper: (WallpaperItem) -> Unit,
    onReprocessDepth: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenWallpapers: () -> Unit,
    onOpenUnlockSecurity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = uiState.config
    val accent = Color(config.accentPreset.colorHex)
    val autoDark = when (val s = uiState.depthState) {
        is DepthProcessingState.Ready -> s.autoClockDark
        is DepthProcessingState.Fallback -> s.autoClockDark
        else -> false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Brand Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NavySurfaceElevated,
                    border = BorderStroke(1.dp, NavyOutline),
                    modifier = Modifier.size(40.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.ic_launcher_art,
                        contentDescription = "PD Lock Screen icon",
                        placeholder = if (LocalInspectionMode.current) painterResource(R.drawable.ic_launcher_art) else null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "PD",
                            style = MaterialTheme.typography.headlineSmall,
                            color = PdCrimson,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Lock Screen",
                            style = MaterialTheme.typography.headlineSmall,
                            color = PureWhite,
                        )
                    }
                    Text(
                        text = "iPhone-style Depth Effect · Local Engine",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextMuted,
                    )
                }
            }

            // Status pill driven by genuine live service + permission health
            val health = uiState.integrationStatus.health
            val pillColor = when (health) {
                com.example.data.model.IntegrationHealth.ENABLED_RUNNING -> EmeraldStatus
                com.example.data.model.IntegrationHealth.ENABLED_STOPPED,
                com.example.data.model.IntegrationHealth.NEEDS_SETUP -> AmberStatus
                com.example.data.model.IntegrationHealth.DISABLED -> SlateTextMuted
            }
            val pillText = when (health) {
                com.example.data.model.IntegrationHealth.ENABLED_RUNNING -> "Running"
                com.example.data.model.IntegrationHealth.ENABLED_STOPPED -> "Stopped"
                com.example.data.model.IntegrationHealth.NEEDS_SETUP -> "Setup"
                com.example.data.model.IntegrationHealth.DISABLED -> "Standby"
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (health == com.example.data.model.IntegrationHealth.DISABLED) {
                    NavySurfaceElevated
                } else {
                    pillColor.copy(alpha = 0.16f)
                },
                border = BorderStroke(
                    1.dp,
                    if (health == com.example.data.model.IntegrationHealth.DISABLED) NavyOutline else pillColor.copy(alpha = 0.55f)
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(pillColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = pillText,
                        color = PureWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Curved-Edge OLED Phone Frame Live 3-Layer Depth Preview
        Surface(
            shape = RoundedCornerShape(34.dp),
            color = Color.Black,
            shadowElevation = 14.dp,
            border = BorderStroke(
                width = 2.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.72f),
                        NavyOutline,
                        PureWhite.copy(alpha = 0.28f),
                    )
                )
            ),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(9f / 17.8f)
                .clickable(onClick = onLaunchFullPreview)
                .testTag("preview_phone_frame"),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DepthLockCanvas(
                    config = config,
                    backgroundBitmap = uiState.baseBitmap,
                    foregroundBitmap = uiState.foregroundBitmap,
                    autoClockDark = autoDark,
                    systemStatus = uiState.systemStatus,
                    clockScaleFactor = 0.68f,
                    showLockIcon = true,
                )

                if (config.showCustomStatusBar) {
                    StatusInfoBar(
                        status = uiState.systemStatus,
                        config = config,
                        tintColor = if (autoDark) DarkInkClock else PureWhite,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 4.dp),
                    )
                }

                // Bottom swipe hint inside mock phone frame
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.36f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp),
                ) {
                    Text(
                        text = "Tap to test swipe & unlock",
                        color = PureWhite.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                // Overlay badge while segmenting
                if (uiState.depthState is DepthProcessingState.Processing) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                color = accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.depthState.stageLabel,
                                color = PureWhite,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Depth Engine Status Chip
        DepthStatusBanner(
            depthState = uiState.depthState,
            accentColor = accent,
            onRetry = onReprocessDepth,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Primary CTA Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onLaunchFullPreview,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .height(50.dp)
                    .testTag("launch_live_preview_button"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Live Preview", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onOpenCustomize,
                border = BorderStroke(1.dp, NavyOutline),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("quick_customize_button"),
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Customize")
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Quick Switch Curated Depth Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Quick Depth Switch",
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite,
            )
            Text(
                text = "All (${uiState.wallpapers.size})",
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenWallpapers)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(uiState.wallpapers, key = { it.id }) { wp ->
                val isSelected = wp.id == uiState.activeWallpaper?.id
                QuickWallpaperThumb(
                    item = wp,
                    isSelected = isSelected,
                    accentColor = accent,
                    onClick = { onSelectWallpaper(wp) },
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Quick Feature Navigation Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FeatureQuickCard(
                icon = Icons.Rounded.Palette,
                title = "Clock & Style",
                subtitle = config.clockFont.label,
                accent = accent,
                onClick = onOpenCustomize,
                modifier = Modifier.weight(1f),
            )
            FeatureQuickCard(
                icon = if (config.unlockMethod.name == "SWIPE_ONLY") Icons.Rounded.LockOpen else Icons.Rounded.Security,
                title = "Unlock Gate",
                subtitle = config.unlockMethod.label,
                accent = accent,
                onClick = onOpenUnlockSecurity,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DepthStatusBanner(
    depthState: DepthProcessingState,
    accentColor: Color,
    onRetry: () -> Unit,
) {
    val (bg, icon, title, subtitle) = when (depthState) {
        is DepthProcessingState.Ready -> Quad(
            EmeraldStatus.copy(alpha = 0.14f),
            Icons.Rounded.CheckCircle,
            if (depthState.hasManualEdits) "Depth Active · Refined" else "Depth Active",
            buildString {
                append(depthState.engineUsed)
                if (depthState.processingTimeMs > 0L) {
                    append(" · ${depthState.processingTimeMs} ms")
                }
            },
        )
        is DepthProcessingState.Processing -> Quad(
            accentColor.copy(alpha = 0.14f),
            Icons.Rounded.AutoAwesome,
            depthState.stageLabel,
            "Running locally on device",
        )
        is DepthProcessingState.Fallback -> Quad(
            AmberStatus.copy(alpha = 0.14f),
            Icons.Rounded.Layers,
            "Standard Clock",
            depthState.reason,
        )
        is DepthProcessingState.Error -> Quad(
            PdCrimson.copy(alpha = 0.14f),
            Icons.Rounded.Layers,
            "Depth Unavailable",
            depthState.message,
        )
        DepthProcessingState.Idle -> Quad(
            NavySurface,
            Icons.Rounded.Layers,
            "Preparing depth engine",
            "Select a portrait or high-contrast object",
        )
    }

    val tint = when (depthState) {
        is DepthProcessingState.Ready -> EmeraldStatus
        is DepthProcessingState.Processing -> accentColor
        is DepthProcessingState.Fallback -> AmberStatus
        is DepthProcessingState.Error -> PdCrimson
        DepthProcessingState.Idle -> SlateTextMuted
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    color = SlateTextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (depthState !is DepthProcessingState.Processing) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NavySurfaceElevated,
                    modifier = Modifier
                        .clickable(onClick = onRetry)
                        .testTag("reprocess_depth_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reprocess", tint = PureWhite, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickWallpaperThumb(
    item: WallpaperItem,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val model: Any? = when {
        item.isBundled -> resolveBundledDrawable(item.drawableName)
        item.localFilePath != null -> File(item.localFilePath)
        else -> null
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clickable(onClick = onClick)
            .testTag("quick_wp_${item.id}"),
    ) {
        Box(
            modifier = Modifier
                .size(width = 68.dp, height = 104.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isSelected) 2.2.dp else 1.dp,
                    color = if (isSelected) accentColor else NavyOutline,
                    shape = RoundedCornerShape(14.dp),
                )
        ) {
            AsyncImage(
                model = model,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = item.title.substringBefore(" "),
            color = if (isSelected) PureWhite else SlateTextMuted,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FeatureQuickCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NavyDeep,
        border = BorderStroke(1.dp, NavyOutline),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(subtitle, color = SlateTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

fun resolveBundledDrawable(name: String?): Int = when (name) {
    "img_portrait_woman" -> R.drawable.img_portrait_woman
    "img_portrait_man" -> R.drawable.img_portrait_man
    "img_camellia_flower" -> R.drawable.img_camellia_flower
    "img_sunset_bonsai" -> R.drawable.img_sunset_bonsai
    else -> R.drawable.img_portrait_woman
}
