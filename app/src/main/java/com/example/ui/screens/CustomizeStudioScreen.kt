package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccentPreset
import com.example.data.model.AnimationIntensity
import com.example.data.model.ClockColorMode
import com.example.data.model.ClockFontFamily
import com.example.data.model.ClockStylePreset
import com.example.data.model.DateFormatOption
import com.example.data.model.DepthProcessingState
import com.example.data.model.LockScreenConfig
import com.example.data.model.SegmentationMode
import com.example.data.model.UnlockLightStyle
import com.example.ui.components.DepthLockCanvas
import com.example.ui.components.MaskTouchUpDialog
import com.example.ui.theme.DarkInkClock
import com.example.ui.theme.IceBlueClock
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavySurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.WarmGoldClock
import com.example.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@Composable
fun CustomizeStudioScreen(
    uiState: MainUiState,
    onUpdateConfig: ((LockScreenConfig) -> LockScreenConfig) -> Unit,
    onReprocessDepth: () -> Unit,
    onSaveManualMask: (Bitmap) -> Unit,
    onResetManualMask: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = uiState.config
    val accent = Color(config.accentPreset.colorHex)
    var selectedTab by remember { mutableIntStateOf(0) }
    var showMaskEditor by remember { mutableStateOf(false) }

    val autoDark = when (val s = uiState.depthState) {
        is DepthProcessingState.Ready -> s.autoClockDark
        is DepthProcessingState.Fallback -> s.autoClockDark
        else -> false
    }

    if (showMaskEditor && uiState.baseBitmap != null) {
        MaskTouchUpDialog(
            baseBitmap = uiState.baseBitmap,
            initialForegroundBitmap = uiState.foregroundBitmap,
            onSave = { edited ->
                onSaveManualMask(edited)
                showMaskEditor = false
            },
            onResetToAuto = {
                onResetManualMask()
                showMaskEditor = false
            },
            onDismiss = { showMaskEditor = false },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Pinned live mini 3-layer Depth preview card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavyDeep)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .width(126.dp)
                        .aspectRatio(9f / 16f),
                ) {
                    DepthLockCanvas(
                        config = config,
                        backgroundBitmap = uiState.baseBitmap,
                        foregroundBitmap = uiState.foregroundBitmap,
                        autoClockDark = autoDark,
                        systemStatus = uiState.systemStatus,
                        clockScaleFactor = 0.36f,
                        showLockIcon = false,
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = uiState.activeWallpaper?.title ?: "Wallpaper",
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val engineText = when (val s = uiState.depthState) {
                        is DepthProcessingState.Ready -> s.engineUsed
                        is DepthProcessingState.Processing -> s.stageLabel
                        is DepthProcessingState.Fallback -> "Standard clock"
                        is DepthProcessingState.Error -> "Error"
                        DepthProcessingState.Idle -> "Ready"
                    }
                    Text(
                        text = engineText,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextMuted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onReprocessDepth,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NavyOutline),
                        modifier = Modifier.testTag("studio_reprocess_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reprocess", fontSize = 12.sp)
                    }
                }
            }
        }

        // Studio tabs
        val tabs = listOf(
            "Depth" to Icons.Rounded.Layers,
            "Clock" to Icons.Rounded.Schedule,
            "Look" to Icons.Rounded.Palette,
        )
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = NavyDeep,
            contentColor = accent,
        ) {
            tabs.forEachIndexed { idx, (label, icon) ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    modifier = Modifier.testTag("studio_tab_${label.lowercase()}"),
                )
            }
        }

        // Tab content
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (selectedTab) {
                0 -> DepthTabControls(
                    config = config,
                    accent = accent,
                    canEditMask = uiState.baseBitmap != null && config.depthEffectEnabled,
                    onUpdateConfig = onUpdateConfig,
                    onOpenMaskEditor = { showMaskEditor = true },
                )
                1 -> ClockTabControls(
                    config = config,
                    accent = accent,
                    onUpdateConfig = onUpdateConfig,
                )
                2 -> AppearanceTabControls(
                    config = config,
                    accent = accent,
                    onUpdateConfig = onUpdateConfig,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DepthTabControls(
    config: LockScreenConfig,
    accent: Color,
    canEditMask: Boolean,
    onUpdateConfig: ((LockScreenConfig) -> LockScreenConfig) -> Unit,
    onOpenMaskEditor: () -> Unit,
) {
    StudioSectionCard("Depth Effect Layering") {
        StudioSwitchRow(
            title = "Enable Depth Effect",
            subtitle = "Render isolated foreground subject above the clock",
            checked = config.depthEffectEnabled,
            onCheckedChange = { enabled -> onUpdateConfig { it.copy(depthEffectEnabled = enabled) } },
            testTag = "depth_enable_switch",
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("Segmentation Engine", style = MaterialTheme.typography.labelLarge, color = SlateTextMuted)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SegmentationMode.entries.forEach { mode ->
                FilterChip(
                    selected = config.segmentationMode == mode,
                    onClick = { onUpdateConfig { it.copy(segmentationMode = mode) } },
                    label = { Text(mode.label, fontSize = 12.sp) },
                    modifier = Modifier.testTag("seg_mode_${mode.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onOpenMaskEditor,
            enabled = canEditMask,
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("open_mask_editor_button"),
        ) {
            Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Manual Brush Refine Mask", fontWeight = FontWeight.SemiBold)
        }
    }

    StudioSectionCard("Edge Precision & Subject Fit") {
        StudioSliderRow(
            label = "Mask Threshold",
            valueLabel = "${(config.maskThreshold * 100).roundToInt()}%",
            value = config.maskThreshold,
            range = 0.20f..0.80f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(maskThreshold = v) } },
        )
        StudioSliderRow(
            label = "Edge Feathering",
            valueLabel = "${config.edgeFeatherPx.roundToInt()} px",
            value = config.edgeFeatherPx,
            range = 0f..6f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(edgeFeatherPx = v) } },
        )
        StudioSwitchRow(
            title = "Edge De-Halo",
            subtitle = "Suppress bright sky outlines around hair & edges",
            checked = config.edgeDecontamination,
            onCheckedChange = { enabled -> onUpdateConfig { it.copy(edgeDecontamination = enabled) } },
            testTag = "edge_dehalo_switch",
        )
        StudioSliderRow(
            label = "Subject Scale",
            valueLabel = "${(config.subjectScale * 100).roundToInt()}%",
            value = config.subjectScale,
            range = 0.90f..1.35f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(subjectScale = v) } },
        )
        StudioSliderRow(
            label = "Subject Vertical Offset",
            valueLabel = "${(config.subjectOffsetY * 100).roundToInt()}%",
            value = config.subjectOffsetY,
            range = -0.20f..0.20f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(subjectOffsetY = v) } },
        )
        StudioSliderRow(
            label = "Subject Horizontal Offset",
            valueLabel = "${(config.subjectOffsetX * 100).roundToInt()}%",
            value = config.subjectOffsetX,
            range = -0.20f..0.20f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(subjectOffsetX = v) } },
        )
    }
}

@Composable
private fun ClockTabControls(
    config: LockScreenConfig,
    accent: Color,
    onUpdateConfig: ((LockScreenConfig) -> LockScreenConfig) -> Unit,
) {
    StudioSectionCard("Clock Style & Font") {
        Text("Layout Style", style = MaterialTheme.typography.labelLarge, color = SlateTextMuted)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ClockStylePreset.entries.forEach { style ->
                FilterChip(
                    selected = config.clockStyle == style,
                    onClick = { onUpdateConfig { it.copy(clockStyle = style) } },
                    label = { Text(style.label, fontSize = 12.sp) },
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Typeface", style = MaterialTheme.typography.labelLarge, color = SlateTextMuted)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ClockFontFamily.entries.forEach { font ->
                FilterChip(
                    selected = config.clockFont == font,
                    onClick = { onUpdateConfig { it.copy(clockFont = font) } },
                    label = { Text(font.label, fontSize = 12.sp) },
                )
            }
        }
    }

    StudioSectionCard("Sizing & Position") {
        StudioSliderRow(
            label = "Clock Size",
            valueLabel = "${config.clockSizeSp.roundToInt()} sp",
            value = config.clockSizeSp,
            range = 76f..144f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(clockSizeSp = v) } },
        )
        StudioSliderRow(
            label = "Font Weight",
            valueLabel = "${config.clockWeightValue}",
            value = config.clockWeightValue.toFloat(),
            range = 300f..900f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(clockWeightValue = ((v / 100f).roundToInt() * 100).coerceIn(300, 900)) } },
        )
        StudioSliderRow(
            label = "Vertical Position",
            valueLabel = "${(config.clockOffsetY * 100).roundToInt()}%",
            value = config.clockOffsetY,
            range = -0.10f..0.18f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(clockOffsetY = v) } },
        )
        StudioSliderRow(
            label = "Clock Opacity",
            valueLabel = "${(config.clockOpacity * 100).roundToInt()}%",
            value = config.clockOpacity,
            range = 0.50f..1.0f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(clockOpacity = v) } },
        )
    }

    StudioSectionCard("Color, Time & Date") {
        Text("Clock Color", style = MaterialTheme.typography.labelLarge, color = SlateTextMuted)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ClockColorMode.entries.forEach { mode ->
                val swatch = when (mode) {
                    ClockColorMode.AUTO_CONTRAST -> accent
                    ClockColorMode.WHITE -> PureWhite
                    ClockColorMode.ACCENT -> accent
                    ClockColorMode.ICE_BLUE -> IceBlueClock
                    ClockColorMode.SOFT_GOLD -> WarmGoldClock
                    ClockColorMode.OBSIDIAN -> DarkInkClock
                }
                val selected = config.clockColorMode == mode
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(clockColorMode = mode) } }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) accent else NavyOutline,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (mode == ClockColorMode.AUTO_CONTRAST) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Auto", tint = PureWhite, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(mode.label, color = if (selected) PureWhite else SlateTextMuted, fontSize = 10.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        StudioSwitchRow(
            title = "24-Hour Clock",
            subtitle = "Switch between 15:28 and 3:28",
            checked = config.use24HourFormat,
            onCheckedChange = { checked -> onUpdateConfig { it.copy(use24HourFormat = checked) } },
            testTag = "clock_24h_switch",
        )
        StudioSwitchRow(
            title = "Show Date Above Clock",
            subtitle = "Display weekday and calendar date",
            checked = config.showDate,
            onCheckedChange = { checked -> onUpdateConfig { it.copy(showDate = checked) } },
            testTag = "show_date_switch",
        )
        if (config.showDate) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateFormatOption.entries.forEach { fmt ->
                    FilterChip(
                        selected = config.dateFormat == fmt,
                        onClick = { onUpdateConfig { it.copy(dateFormat = fmt) } },
                        label = { Text(fmt.label, fontSize = 12.sp) },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = config.captionText,
            onValueChange = { txt -> onUpdateConfig { it.copy(captionText = txt.take(32)) } },
            label = { Text("Custom lock tag (optional)") },
            placeholder = { Text("e.g. Dream Big · Dar es Salaam", color = SlateTextMuted) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PureWhite,
                unfocusedTextColor = PureWhite,
                focusedBorderColor = accent,
                unfocusedBorderColor = NavyOutline,
            ),
            modifier = Modifier.fillMaxWidth().testTag("caption_text_input"),
        )
    }
}

@Composable
private fun AppearanceTabControls(
    config: LockScreenConfig,
    accent: Color,
    onUpdateConfig: ((LockScreenConfig) -> LockScreenConfig) -> Unit,
) {
    StudioSectionCard("Brand Accent Theme") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AccentPreset.entries.forEach { preset ->
                val selected = config.accentPreset == preset
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onUpdateConfig { it.copy(accentPreset = preset) } }
                        .padding(vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(preset.colorHex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) PureWhite else NavyOutline,
                                shape = CircleShape,
                            )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        preset.label.substringBefore(" "),
                        color = if (selected) PureWhite else SlateTextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    StudioSectionCard("Surface Blur & Atmosphere") {
        StudioSliderRow(
            label = "Background Blur",
            valueLabel = "${config.backgroundBlurRadius.roundToInt()}",
            value = config.backgroundBlurRadius,
            range = 0f..16f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(backgroundBlurRadius = v) } },
        )
        StudioSliderRow(
            label = "Background Dim",
            valueLabel = "${(config.backgroundDimAlpha * 100).roundToInt()}%",
            value = config.backgroundDimAlpha,
            range = 0f..0.48f,
            accent = accent,
            onValueChange = { v -> onUpdateConfig { it.copy(backgroundDimAlpha = v) } },
        )
        StudioSwitchRow(
            title = "Custom Status Bar",
            subtitle = "Hide Samsung bar in immersive mode and render custom indicators",
            checked = config.showCustomStatusBar,
            onCheckedChange = { c -> onUpdateConfig { it.copy(showCustomStatusBar = c) } },
            testTag = "status_bar_switch",
        )
        if (config.showCustomStatusBar) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Status Bar Style", style = MaterialTheme.typography.labelLarge, color = SlateTextMuted)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                com.example.data.model.StatusBarStyle.entries.forEach { style ->
                    FilterChip(
                        selected = config.statusBarStyle == style,
                        onClick = { onUpdateConfig { it.copy(statusBarStyle = style) } },
                        label = { Text(style.label, fontSize = 12.sp) },
                    )
                }
            }
            StudioSwitchRow(
                title = "Carrier Name",
                subtitle = "Show real mobile operator when available",
                checked = config.showStatusCarrier,
                onCheckedChange = { c -> onUpdateConfig { it.copy(showStatusCarrier = c) } },
                testTag = "status_carrier_switch",
            )
            StudioSwitchRow(
                title = "Signal & Wi-Fi Icons",
                subtitle = "Reflect real cellular/Wi-Fi state",
                checked = config.showStatusNetwork,
                onCheckedChange = { c -> onUpdateConfig { it.copy(showStatusNetwork = c) } },
                testTag = "status_network_switch",
            )
            StudioSwitchRow(
                title = "Battery Percentage",
                subtitle = "Show numeric battery charge %",
                checked = config.showStatusBatteryPercent,
                onCheckedChange = { c -> onUpdateConfig { it.copy(showStatusBatteryPercent = c) } },
                testTag = "status_battery_pct_switch",
            )
            StudioSwitchRow(
                title = "Battery Icon",
                subtitle = "Show charge level bar & charging bolt",
                checked = config.showStatusBatteryIcon,
                onCheckedChange = { c -> onUpdateConfig { it.copy(showStatusBatteryIcon = c) } },
                testTag = "status_battery_icon_switch",
            )
            StudioSwitchRow(
                title = "Top-Left Mini Time",
                subtitle = "Optional compact clock in status area",
                checked = config.showStatusTime,
                onCheckedChange = { c -> onUpdateConfig { it.copy(showStatusTime = c) } },
                testTag = "status_time_switch",
            )
        }
        StudioSwitchRow(
            title = "Flashlight & Camera Shortcuts",
            subtitle = "Frosted corner action buttons",
            checked = config.showShortcuts,
            onCheckedChange = { c -> onUpdateConfig { it.copy(showShortcuts = c) } },
            testTag = "shortcuts_switch",
        )
    }

    StudioSectionCard("Motion & Unlock Light") {
        Text("Parallax & Animation Intensity", style = MaterialTheme.typography.labelLarge, color = SlateTextMuted)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimationIntensity.entries.forEach { intensity ->
                FilterChip(
                    selected = config.animationIntensity == intensity,
                    onClick = { onUpdateConfig { it.copy(animationIntensity = intensity) } },
                    label = { Text(intensity.label, fontSize = 12.sp) },
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text("Swipe Light Style", style = MaterialTheme.typography.labelLarge, color = SlateTextMuted)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UnlockLightStyle.entries.forEach { light ->
                FilterChip(
                    selected = config.unlockLightStyle == light,
                    onClick = { onUpdateConfig { it.copy(unlockLightStyle = light) } },
                    label = { Text(light.label, fontSize = 12.sp) },
                )
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = NavyDeep,
        border = BorderStroke(1.dp, NavyOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun StudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = SlateTextMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, color = PureWhite, fontSize = 13.sp)
            Text(valueLabel, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = PureWhite,
                activeTrackColor = accent,
                inactiveTrackColor = NavySurface,
            ),
        )
    }
}
