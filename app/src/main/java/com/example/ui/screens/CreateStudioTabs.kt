package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AspectRatioPreset
import com.example.data.model.CitySuggestion
import com.example.data.model.ClockAlign
import com.example.data.model.ClockColorMode
import com.example.data.model.ClockFontFamily
import com.example.data.model.ClockStylePreset
import com.example.data.model.DateFormatOption
import com.example.data.model.DepthConfig
import com.example.data.model.DepthProcessingState
import com.example.data.model.SceneEffectMode
import com.example.data.model.SegmentationMode
import com.example.ui.theme.toComposeFontFamily
import com.example.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@Composable
internal fun StudioSectionCard(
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
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            content()
        }
    }
}

@Composable
internal fun ClockTabContent(
    cfg: DepthConfig,
    onUpdateConfig: (Boolean, (DepthConfig) -> DepthConfig) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioSectionCard("Clock Style & Alignment") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                ClockStylePreset.entries.forEach { style ->
                    FilterChip(
                        selected = cfg.clockStyle == style,
                        onClick = { onUpdateConfig(true) { it.copy(clockStyle = style) } },
                        label = { Text(style.label) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClockAlign.entries.forEach { align ->
                    FilterChip(
                        selected = cfg.clockAlign == align,
                        onClick = { onUpdateConfig(true) { it.copy(clockAlign = align) } },
                        label = { Text(align.label) },
                    )
                }
            }
        }

        StudioSectionCard("Color & Opacity") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                ClockColorMode.entries.forEach { mode ->
                    val selected = cfg.clockColorMode == mode
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onUpdateConfig(true) { it.copy(clockColorMode = mode) } }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (mode == ClockColorMode.ACCENT) cs.primary else Color(mode.previewHex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) cs.primary else cs.outline,
                                    shape = CircleShape,
                                )
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(mode.label, fontSize = 10.sp, color = cs.onSurfaceVariant)
                    }
                }
            }
            LabeledSlider(
                label = "Opacity",
                valueText = "${(cfg.clockOpacity * 100).roundToInt()}%",
                value = cfg.clockOpacity,
                range = 0.30f..1f,
                onChange = { v -> onUpdateConfig(false) { it.copy(clockOpacity = v) } },
            )
        }

        StudioSectionCard("Precision Size & Position") {
            LabeledSlider(
                label = "Size",
                valueText = "${cfg.clockSizeSp.roundToInt()} u",
                value = cfg.clockSizeSp,
                range = 56f..180f,
                onChange = { v -> onUpdateConfig(false) { it.copy(clockSizeSp = v) } },
            )
            LabeledSlider(
                label = "Height Stretch",
                valueText = "${(cfg.clockHeightScale * 100).roundToInt()}%",
                value = cfg.clockHeightScale,
                range = 0.70f..1.45f,
                onChange = { v -> onUpdateConfig(false) { it.copy(clockHeightScale = v) } },
            )
            LabeledSlider(
                label = "Width Scale",
                valueText = "${(cfg.clockWidthScale * 100).roundToInt()}%",
                value = cfg.clockWidthScale,
                range = 0.70f..1.30f,
                onChange = { v -> onUpdateConfig(false) { it.copy(clockWidthScale = v) } },
            )
            LabeledSlider(
                label = "Weight",
                valueText = "${cfg.clockWeightValue}",
                value = cfg.clockWeightValue.toFloat(),
                range = 200f..900f,
                onChange = { v ->
                    val snapped = ((v / 100f).roundToInt() * 100).coerceIn(200, 900)
                    onUpdateConfig(false) { it.copy(clockWeightValue = snapped) }
                },
            )
            LabeledSlider(
                label = "Letter Spacing",
                valueText = "${cfg.clockLetterSpacingSp.roundToInt()} sp",
                value = cfg.clockLetterSpacingSp,
                range = -8f..16f,
                onChange = { v -> onUpdateConfig(false) { it.copy(clockLetterSpacingSp = v) } },
            )
            LabeledSlider(
                label = "Horizontal Position",
                valueText = "${(cfg.clockOffsetX * 100).roundToInt()}%",
                value = cfg.clockOffsetX,
                range = -0.40f..0.40f,
                onChange = { v -> onUpdateConfig(false) { it.copy(clockOffsetX = v) } },
            )
            LabeledSlider(
                label = "Vertical Position",
                valueText = "${(cfg.clockOffsetY * 100).roundToInt()}%",
                value = cfg.clockOffsetY,
                range = -0.12f..0.65f,
                onChange = { v -> onUpdateConfig(false) { it.copy(clockOffsetY = v) } },
            )
            if (cfg.clockStyle == ClockStylePreset.STACKED_BOLD) {
                LabeledSlider(
                    label = "Stacked Line Spacing",
                    valueText = "${(cfg.clockLineHeightFactor * 100).roundToInt()}%",
                    value = cfg.clockLineHeightFactor,
                    range = 0.70f..1.25f,
                    onChange = { v -> onUpdateConfig(false) { it.copy(clockLineHeightFactor = v) } },
                )
            }
            TextButton(
                onClick = {
                    onUpdateConfig(true) {
                        it.copy(
                            clockSizeSp = 112f,
                            clockWidthScale = 1f,
                            clockHeightScale = 1f,
                            clockOffsetX = 0f,
                            clockOffsetY = 0f,
                            clockLetterSpacingSp = -2f,
                        )
                    }
                },
            ) { Text("Reset Clock Layout") }
        }

        StudioSectionCard("Time & Date Format") {
            ToggleRow("24-Hour Time", "Off uses 12-hour format", cfg.use24HourFormat) { v ->
                onUpdateConfig(true) { it.copy(use24HourFormat = v) }
            }
            ToggleRow("Show Seconds", "Live ticking seconds in preview", cfg.showSeconds) { v ->
                onUpdateConfig(true) { it.copy(showSeconds = v) }
            }
            ToggleRow("Show Date", "Display current device date above clock", cfg.showDate) { v ->
                onUpdateConfig(true) { it.copy(showDate = v) }
            }
            if (cfg.showDate) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    DateFormatOption.entries.forEach { df ->
                        FilterChip(
                            selected = cfg.dateFormat == df,
                            onClick = { onUpdateConfig(true) { it.copy(dateFormat = df) } },
                            label = { Text(df.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImageTabContent(
    cfg: DepthConfig,
    onUpdateConfig: (Boolean, (DepthConfig) -> DepthConfig) -> Unit,
    onPickGallery: () -> Unit,
    onOpenCamera: () -> Unit,
    onReCropActive: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioSectionCard("Target Screen Aspect Ratio") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                AspectRatioPreset.entries.forEach { ratio ->
                    FilterChip(
                        selected = cfg.targetAspectRatio == ratio,
                        onClick = { onUpdateConfig(true) { it.copy(targetAspectRatio = ratio) } },
                        label = { Text(ratio.label) },
                        modifier = Modifier.testTag("aspect_ratio_${ratio.name.lowercase()}"),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onPickGallery, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Gallery")
                }
                OutlinedButton(onClick = onOpenCamera, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Camera")
                }
                OutlinedButton(onClick = onReCropActive, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Crop")
                }
            }
        }

        StudioSectionCard("Background Layer Transform") {
            LabeledSlider(
                label = "Zoom",
                valueText = "${(cfg.bgScale * 100).roundToInt()}%",
                value = cfg.bgScale,
                range = 0.8f..2.5f,
                onChange = { v -> onUpdateConfig(false) { it.copy(bgScale = v) } },
            )
            LabeledSlider(
                label = "Horizontal Offset",
                valueText = "${(cfg.bgOffsetX * 100).roundToInt()}%",
                value = cfg.bgOffsetX,
                range = -0.50f..0.50f,
                onChange = { v -> onUpdateConfig(false) { it.copy(bgOffsetX = v) } },
            )
            LabeledSlider(
                label = "Vertical Offset",
                valueText = "${(cfg.bgOffsetY * 100).roundToInt()}%",
                value = cfg.bgOffsetY,
                range = -0.50f..0.50f,
                onChange = { v -> onUpdateConfig(false) { it.copy(bgOffsetY = v) } },
            )
            LabeledSlider(
                label = "Rotation",
                valueText = "${cfg.bgRotationDeg.roundToInt()}°",
                value = cfg.bgRotationDeg,
                range = -45f..45f,
                onChange = { v -> onUpdateConfig(false) { it.copy(bgRotationDeg = v) } },
            )
            TextButton(
                onClick = {
                    onUpdateConfig(true) {
                        it.copy(bgScale = 1f, bgOffsetX = 0f, bgOffsetY = 0f, bgRotationDeg = 0f)
                    }
                },
            ) { Text("Reset Background") }
        }

        StudioSectionCard("Foreground Subject Transform") {
            LabeledSlider(
                label = "Zoom",
                valueText = "${(cfg.subjectScale * 100).roundToInt()}%",
                value = cfg.subjectScale,
                range = 0.6f..2.0f,
                onChange = { v -> onUpdateConfig(false) { it.copy(subjectScale = v) } },
            )
            LabeledSlider(
                label = "Horizontal Offset",
                valueText = "${(cfg.subjectOffsetX * 100).roundToInt()}%",
                value = cfg.subjectOffsetX,
                range = -0.45f..0.45f,
                onChange = { v -> onUpdateConfig(false) { it.copy(subjectOffsetX = v) } },
            )
            LabeledSlider(
                label = "Vertical Offset",
                valueText = "${(cfg.subjectOffsetY * 100).roundToInt()}%",
                value = cfg.subjectOffsetY,
                range = -0.45f..0.45f,
                onChange = { v -> onUpdateConfig(false) { it.copy(subjectOffsetY = v) } },
            )
            LabeledSlider(
                label = "Rotation",
                valueText = "${cfg.subjectRotationDeg.roundToInt()}°",
                value = cfg.subjectRotationDeg,
                range = -45f..45f,
                onChange = { v -> onUpdateConfig(false) { it.copy(subjectRotationDeg = v) } },
            )
            TextButton(
                onClick = {
                    onUpdateConfig(true) {
                        it.copy(subjectScale = 1f, subjectOffsetX = 0f, subjectOffsetY = 0f, subjectRotationDeg = 0f)
                    }
                },
            ) { Text("Reset Foreground") }
        }
    }
}

@Composable
internal fun DepthTabContent(
    uiState: MainUiState,
    onUpdateConfig: (Boolean, (DepthConfig) -> DepthConfig) -> Unit,
    onReprocessDepth: () -> Unit,
    onOpenMaskEditor: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val cfg = uiState.config
    StudioSectionCard("Subject Segmentation & Mask") {
        ToggleRow(
            title = "Enable Depth Effect",
            subtitle = "Render isolated foreground subject in front of clock",
            checked = cfg.depthEffectEnabled,
            onCheckedChange = { v -> onUpdateConfig(true) { it.copy(depthEffectEnabled = v) } },
        )
        val statusText = when (val ds = uiState.depthState) {
            is DepthProcessingState.Ready -> "${ds.engineUsed} · ${ds.coveragePercent}% subject mask"
            is DepthProcessingState.Processing -> ds.stageLabel
            is DepthProcessingState.Fallback -> "No mask: ${ds.reason}"
            is DepthProcessingState.Error -> ds.message
            DepthProcessingState.Idle -> "Ready"
        }
        Text(statusText, style = MaterialTheme.typography.bodySmall, color = cs.primary)

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            SegmentationMode.entries.forEach { mode ->
                FilterChip(
                    selected = cfg.segmentationMode == mode,
                    onClick = { onUpdateConfig(true) { it.copy(segmentationMode = mode) } },
                    label = { Text(mode.label) },
                )
            }
        }
        ToggleRow(
            title = "Edge De-Halo",
            subtitle = "Suppresses bright sky fringes around hair & shoulders",
            checked = cfg.edgeDecontamination,
            onCheckedChange = { v -> onUpdateConfig(true) { it.copy(edgeDecontamination = v) } },
        )
        LabeledSlider(
            label = "Mask Threshold",
            valueText = "${(cfg.maskThreshold * 100).roundToInt()}%",
            value = cfg.maskThreshold,
            range = 0.20f..0.80f,
            onChange = { v -> onUpdateConfig(false) { it.copy(maskThreshold = v) } },
        )
        LabeledSlider(
            label = "Edge Feather",
            valueText = "${cfg.edgeFeatherPx.roundToInt()} px",
            value = cfg.edgeFeatherPx,
            range = 0f..9f,
            onChange = { v -> onUpdateConfig(false) { it.copy(edgeFeatherPx = v) } },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onReprocessDepth, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Re-segment")
            }
            Button(
                onClick = onOpenMaskEditor,
                modifier = Modifier.weight(1f).testTag("open_mask_editor_button"),
            ) {
                Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Refine Mask")
            }
        }
    }
}

@Composable
internal fun SceneTabContent(
    cfg: DepthConfig,
    onUpdateConfig: (Boolean, (DepthConfig) -> DepthConfig) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    StudioSectionCard("3D Scene & Parallax") {
        SceneEffectMode.entries.forEach { mode ->
            val selected = cfg.sceneEffectMode == mode
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) cs.primary.copy(alpha = 0.16f) else cs.surface,
                border = BorderStroke(1.dp, if (selected) cs.primary else cs.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateConfig(true) { it.copy(sceneEffectMode = mode) } },
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(mode.label, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                    Text(mode.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
        LabeledSlider(
            label = "Scene Intensity",
            valueText = "${(cfg.sceneIntensity * 100).roundToInt()}%",
            value = cfg.sceneIntensity,
            range = 0f..1f,
            onChange = { v -> onUpdateConfig(false) { it.copy(sceneIntensity = v) } },
        )
        ToggleRow("Device Tilt Sensor", "Active during preview only to conserve battery", cfg.sceneTiltEnabled) { c ->
            onUpdateConfig(true) { it.copy(sceneTiltEnabled = c) }
        }
        ToggleRow("Respect Reduced Motion", "Honors Android accessibility animation preferences", cfg.respectReducedMotion) { c ->
            onUpdateConfig(true) { it.copy(respectReducedMotion = c) }
        }
    }
}

@Composable
internal fun FontsTabContent(
    cfg: DepthConfig,
    onUpdateConfig: (Boolean, (DepthConfig) -> DepthConfig) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    StudioSectionCard("Clock Fonts (13 Bundled Open-Source Fonts)") {
        val pairs = ClockFontFamily.entries.chunked(2)
        pairs.forEach { rowFonts ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowFonts.forEach { font ->
                    val selected = cfg.clockFont == font
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) cs.primary.copy(alpha = 0.18f) else cs.surface,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onUpdateConfig(true) { it.copy(clockFont = font) } }
                            .testTag("font_card_${font.name.lowercase()}"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "09:41",
                                fontFamily = font.toComposeFontFamily(),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                            )
                            Text(
                                text = font.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) cs.primary else cs.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = font.styleNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                fontSize = 10.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (rowFonts.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun AdjustTabContent(
    uiState: MainUiState,
    cityQuery: String,
    onCityQueryChange: (String) -> Unit,
    onUpdateConfig: (Boolean, (DepthConfig) -> DepthConfig) -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectCity: (CitySuggestion) -> Unit,
    onRefreshWeather: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val cfg = uiState.config
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioSectionCard("Photo & Color Grading") {
            LabeledSlider("Brightness", "${(cfg.bgBrightness * 100).roundToInt()}%", cfg.bgBrightness, -0.35f..0.35f) { v ->
                onUpdateConfig(false) { it.copy(bgBrightness = v) }
            }
            LabeledSlider("Contrast", "${(cfg.bgContrast * 100).roundToInt()}%", cfg.bgContrast, 0.7f..1.5f) { v ->
                onUpdateConfig(false) { it.copy(bgContrast = v) }
            }
            LabeledSlider("Saturation", "${(cfg.bgSaturation * 100).roundToInt()}%", cfg.bgSaturation, 0f..1.6f) { v ->
                onUpdateConfig(false) { it.copy(bgSaturation = v) }
            }
            LabeledSlider("Temperature", "${(cfg.bgTemperature * 100).roundToInt()}", cfg.bgTemperature, -0.8f..0.8f) { v ->
                onUpdateConfig(false) { it.copy(bgTemperature = v) }
            }
            LabeledSlider("Background Blur", "${cfg.backgroundBlurRadius.roundToInt()} px", cfg.backgroundBlurRadius, 0f..22f) { v ->
                onUpdateConfig(false) { it.copy(backgroundBlurRadius = v) }
            }
            LabeledSlider("Dim Scrim", "${(cfg.backgroundDimAlpha * 100).roundToInt()}%", cfg.backgroundDimAlpha, 0f..0.55f) { v ->
                onUpdateConfig(false) { it.copy(backgroundDimAlpha = v) }
            }
            TextButton(
                onClick = {
                    onUpdateConfig(true) {
                        it.copy(
                            bgBrightness = 0f,
                            bgContrast = 1f,
                            bgSaturation = 1f,
                            bgTemperature = 0f,
                            backgroundBlurRadius = 0f,
                            backgroundDimAlpha = 0.06f,
                        )
                    }
                },
            ) { Text("Reset Color Adjustments") }
        }

        StudioSectionCard("Optional Weather Widget (No Location Permission)") {
            ToggleRow(
                title = "Show Weather",
                subtitle = "Real data via Open-Meteo using manual city search",
                checked = cfg.showWeatherWidget,
                onCheckedChange = { v -> onUpdateConfig(true) { it.copy(showWeatherWidget = v) } },
            )
            if (cfg.showWeatherWidget) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cityQuery,
                        onValueChange = onCityQueryChange,
                        singleLine = true,
                        label = { Text("Search city") },
                        modifier = Modifier.weight(1f).testTag("weather_city_input"),
                    )
                    Button(
                        onClick = { onSearchCities(cityQuery) },
                        enabled = !uiState.weatherLoading,
                        modifier = Modifier.height(52.dp),
                    ) {
                        if (uiState.weatherLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = "Search city")
                        }
                    }
                }
                uiState.cityResults.forEach { city ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = cs.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectCity(city)
                                onCityQueryChange(city.name)
                            }
                            .padding(vertical = 2.dp),
                    ) {
                        Text(city.displayLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                    }
                }
                val weather = uiState.weather
                if (weather != null && !weather.isError && !weather.temperatureC.isNaN()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val staleTag = if (weather.isStale()) " (stale)" else ""
                        Text(
                            "${weather.cityName}: ${weather.temperatureC.roundToInt()}°C · ${weather.conditionLabel}$staleTag",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.primary,
                        )
                        TextButton(onClick = onRefreshWeather) { Text("Refresh") }
                    }
                } else if (cfg.weatherCityLabel.isBlank()) {
                    Text(
                        "No city selected yet. Weather stays hidden until real data loads.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        StudioSectionCard("Optional Caption Tag") {
            ToggleRow("Show Caption Chip", "Small bottom tag (optional)", cfg.showCaptionTag) { v ->
                onUpdateConfig(true) { it.copy(showCaptionTag = v) }
            }
            if (cfg.showCaptionTag) {
                OutlinedTextField(
                    value = cfg.captionText,
                    onValueChange = { txt -> onUpdateConfig(false) { it.copy(captionText = txt.take(40)) } },
                    singleLine = true,
                    label = { Text("Caption text") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
