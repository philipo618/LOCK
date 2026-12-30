package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DepthConfig
import com.example.data.model.DepthProcessingState
import com.example.data.model.SceneEffectMode
import com.example.system.rememberParallaxOffset
import com.example.ui.components.PhoneDevicePreviewFrame
import com.example.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

private data class ColorGradePreset(
    val name: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val temperature: Float,
    val blur: Float,
)

private val gradePresets = listOf(
    ColorGradePreset("Natural", 0f, 1.0f, 1.0f, 0f, 0f),
    ColorGradePreset("Cinematic Warm", 0.02f, 1.14f, 1.12f, 0.35f, 2f),
    ColorGradePreset("Arctic Cool", 0.0f, 1.08f, 0.92f, -0.45f, 1f),
    ColorGradePreset("Studio Mono", 0.02f, 1.24f, 0.0f, 0f, 3f),
    ColorGradePreset("Dreamy Bokeh", 0.04f, 0.98f, 1.08f, 0.12f, 10f),
)

@Composable
fun EffectsScreen(
    uiState: MainUiState,
    onUpdateConfig: ((DepthConfig) -> DepthConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val cfg = uiState.config
    val tiltEnabled = cfg.sceneTiltEnabled && cfg.sceneEffectMode != SceneEffectMode.STATIC
    val parallaxOffset by rememberParallaxOffset(
        enabled = tiltEnabled,
        respectReducedMotion = cfg.respectReducedMotion,
    )
    val autoDark = (uiState.depthState as? DepthProcessingState.Ready)?.autoClockDark
        ?: (uiState.depthState as? DepthProcessingState.Fallback)?.autoClockDark
        ?: false

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text("Scene & Effects", style = MaterialTheme.typography.headlineLarge, color = cs.onBackground)
                Text(
                    "Tilt your phone to feel true foreground, clock, and backdrop depth.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Live interactive portrait 3D scene viewport
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                PhoneDevicePreviewFrame(
                    targetMetrics = uiState.targetMetrics,
                    config = cfg,
                    backgroundBitmap = uiState.baseBitmap,
                    foregroundBitmap = uiState.foregroundBitmap,
                    autoClockDark = autoDark,
                    weather = uiState.weather,
                    parallaxNormalized = parallaxOffset,
                    enableAmbientMotion = true,
                    showClockOverlay = true,
                    showSafeAreaGuides = false,
                    showCameraCutout = true,
                    modifier = Modifier.height(360.dp),
                )
            }
        }

        // Scene Mode Picker
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceVariant,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("3D Scene Mode", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    SceneEffectMode.entries.forEach { mode ->
                        val selected = cfg.sceneEffectMode == mode
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) cs.primary.copy(alpha = 0.16f) else cs.surface,
                            border = BorderStroke(1.dp, if (selected) cs.primary else cs.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateConfig { it.copy(sceneEffectMode = mode) } }
                                .testTag("scene_mode_${mode.name.lowercase()}"),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(mode.label, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                                Text(mode.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    LabeledSlider(
                        label = "Scene Intensity",
                        valueText = "${(cfg.sceneIntensity * 100).roundToInt()}%",
                        value = cfg.sceneIntensity,
                        range = 0f..1f,
                        onChange = { v -> onUpdateConfig { it.copy(sceneIntensity = v) } },
                    )
                    ToggleRow(
                        title = "Device Tilt Sensor",
                        subtitle = "Active only while previewing scenes to save battery",
                        checked = cfg.sceneTiltEnabled,
                        onCheckedChange = { c -> onUpdateConfig { it.copy(sceneTiltEnabled = c) } },
                    )
                    ToggleRow(
                        title = "Respect Reduced Motion",
                        subtitle = "Honors Android accessibility animation settings",
                        checked = cfg.respectReducedMotion,
                        onCheckedChange = { c -> onUpdateConfig { it.copy(respectReducedMotion = c) } },
                    )
                }
            }
        }

        // Color Grading & Background Blur Presets
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceVariant,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Backdrop Looks", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        gradePresets.forEach { p ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onUpdateConfig {
                                        it.copy(
                                            bgBrightness = p.brightness,
                                            bgContrast = p.contrast,
                                            bgSaturation = p.saturation,
                                            bgTemperature = p.temperature,
                                            backgroundBlurRadius = p.blur,
                                        )
                                    }
                                },
                                label = { Text(p.name) },
                            )
                        }
                    }

                    LabeledSlider(
                        label = "Background Blur",
                        valueText = "${cfg.backgroundBlurRadius.roundToInt()} px",
                        value = cfg.backgroundBlurRadius,
                        range = 0f..22f,
                        onChange = { v -> onUpdateConfig { it.copy(backgroundBlurRadius = v) } },
                    )
                    LabeledSlider(
                        label = "Dim Scrim",
                        valueText = "${(cfg.backgroundDimAlpha * 100).roundToInt()}%",
                        value = cfg.backgroundDimAlpha,
                        range = 0f..0.55f,
                        onChange = { v -> onUpdateConfig { it.copy(backgroundDimAlpha = v) } },
                    )
                }
            }
        }
    }
}

@Composable
fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = cs.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
