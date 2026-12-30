package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.AppThemePalette
import com.example.data.model.AppearanceMode
import com.example.data.model.DepthConfig
import com.example.data.model.ExportQuality
import com.example.data.model.WallpaperCapabilities

@Composable
fun SettingsScreen(
    config: DepthConfig,
    wallpaperCapabilities: WallpaperCapabilities,
    cacheSizeBytes: Long,
    onUpdateConfig: ((DepthConfig) -> DepthConfig) -> Unit,
    onClearCache: () -> Unit,
    onResetSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val cacheKb = (cacheSizeBytes / 1024L).coerceAtLeast(0L)

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text("Settings", style = MaterialTheme.typography.headlineLarge, color = cs.onBackground)
                Text(
                    "Themes, export quality, motion, privacy, and diagnostics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Theme & Appearance
        item {
            SettingsCard("Theme & Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.appearanceMode == mode,
                            onClick = { onUpdateConfig { it.copy(appearanceMode = mode) } },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Text("Color Theme", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    AppThemePalette.entries.forEach { pal ->
                        val selected = config.themePalette == pal
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    onUpdateConfig {
                                        val nextAppearance = if (pal == AppThemePalette.LIGHT) AppearanceMode.LIGHT else it.appearanceMode
                                        it.copy(themePalette = pal, appearanceMode = nextAppearance)
                                    }
                                }
                                .padding(2.dp)
                                .testTag("theme_${pal.name.lowercase()}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(pal.accentHex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) cs.onSurface else cs.outline,
                                        shape = CircleShape,
                                    )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(pal.label, fontSize = 10.sp, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Export & Image Processing
        item {
            SettingsCard("Export & Image Processing") {
                Text("Export Quality", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    ExportQuality.entries.forEach { q ->
                        FilterChip(
                            selected = config.exportQuality == q,
                            onClick = { onUpdateConfig { it.copy(exportQuality = q) } },
                            label = { Text(q.label) },
                        )
                    }
                }
                Text("Preview Processing Resolution", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(720 to "Fast (720)", 1080 to "Balanced (1080)", 1440 to "Sharp (1440)").forEach { (px, lbl) ->
                        FilterChip(
                            selected = config.maxProcessingSizePx == px,
                            onClick = { onUpdateConfig { it.copy(maxProcessingSizePx = px) } },
                            label = { Text(lbl) },
                        )
                    }
                }
                ToggleRow(
                    title = "Respect Reduced Motion",
                    subtitle = "Disables parallax tilt when system animations are off",
                    checked = config.respectReducedMotion,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(respectReducedMotion = v) } },
                )
            }
        }

        // Device Wallpaper Capabilities
        item {
            SettingsCard("Device Wallpaper Capabilities") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("WallpaperManager Report", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                }
                CapabilityLine("Wallpaper supported", wallpaperCapabilities.isSupported)
                CapabilityLine("Setting wallpaper allowed", wallpaperCapabilities.isSetAllowed)
                CapabilityLine("Separate Lock & Home screen", wallpaperCapabilities.supportsSeparateLockScreen)
                Text(
                    "PD Depth Effect applies genuine Android wallpapers without replacing native Keyguard or system lock-screen security.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Storage & Cache
        item {
            SettingsCard("Storage & Maintenance") {
                Text("Depth mask cache: $cacheKb KB", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onClearCache, modifier = Modifier.weight(1f).testTag("settings_clear_cache")) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Cache")
                    }
                    OutlinedButton(
                        onClick = onResetSettings,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                        modifier = Modifier.weight(1f).testTag("settings_reset_all"),
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Style")
                    }
                }
            }
        }

        // Privacy & Open Source Licences
        item {
            SettingsCard("Privacy & Licences") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("On-Device Privacy", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                }
                Text(
                    "Photos are processed locally on your device using ML Kit Selfie Segmentation and on-device saliency. No personal photos are uploaded, and no broad storage, location, overlay, or accessibility permissions are requested. Optional weather uses Open-Meteo with manual city search only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Bundled Font Licences (OFL / Apache 2.0): Inter, Manrope, Nunito, Outfit, Plus Jakarta Sans, DM Sans, Montserrat, Poppins, Space Grotesk, Playfair Display, Lora, Bebas Neue, JetBrains Mono. No proprietary Apple SF Pro font files are included.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // About
        item {
            SettingsCard("About PD Depth Effect") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PD Depth Effect · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                }
                Text(
                    "Brand: PD · AI Depth Wallpaper & 3D Scene Studio. Built with Kotlin, Jetpack Compose, Material 3, and ML Kit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceVariant,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            content()
        }
    }
}

@Composable
private fun CapabilityLine(label: String, ok: Boolean) {
    val cs = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
        Text(
            text = if (ok) "Yes" else "Limited",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (ok) Color(0xFF22C55E) else cs.error,
        )
    }
}
