package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.CitySuggestion
import com.example.data.model.ClockAlign
import com.example.data.model.ClockColorMode
import com.example.data.model.ClockFontFamily
import com.example.data.model.ClockStylePreset
import com.example.data.model.DateFormatOption
import com.example.data.model.DepthConfig
import com.example.data.model.DepthProcessingState
import com.example.data.model.SegmentationMode
import com.example.ui.components.DepthSceneCanvas
import com.example.ui.components.MaskTouchUpDialog
import com.example.ui.theme.toComposeFontFamily
import com.example.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@Composable
fun CreateScreen(
    uiState: MainUiState,
    onUpdateConfig: (Boolean, (DepthConfig) -> DepthConfig) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onImportPhotoUri: (Uri) -> Unit,
    onCreateCameraUri: () -> Uri,
    onCameraCaptured: (Boolean) -> Unit,
    onReCropActive: () -> Unit,
    onReprocessDepth: () -> Unit,
    onSaveManualMask: (android.graphics.Bitmap) -> Unit,
    onResetManualMask: () -> Unit,
    onSaveProject: (String) -> Unit,
    onOpenLivePreview: () -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectCity: (CitySuggestion) -> Unit,
    onRefreshWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val cfg = uiState.config
    var selectedTab by remember { mutableIntStateOf(0) }
    var showMaskEditor by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var projectNameInput by remember { mutableStateOf("") }
    var cityQuery by remember { mutableStateOf("") }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) onImportPhotoUri(uri) },
    )
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { ok -> onCameraCaptured(ok) },
    )

    val autoDark = (uiState.depthState as? DepthProcessingState.Ready)?.autoClockDark
        ?: (uiState.depthState as? DepthProcessingState.Fallback)?.autoClockDark
        ?: false

    if (showMaskEditor && uiState.baseBitmap != null) {
        MaskTouchUpDialog(
            baseBitmap = uiState.baseBitmap,
            initialForegroundBitmap = uiState.foregroundBitmap,
            onSave = { edited ->
                showMaskEditor = false
                onSaveManualMask(edited)
            },
            onResetToAuto = {
                showMaskEditor = false
                onResetManualMask()
            },
            onDismiss = { showMaskEditor = false },
        )
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Creation") },
            text = {
                OutlinedTextField(
                    value = projectNameInput,
                    onValueChange = { projectNameInput = it.take(28) },
                    singleLine = true,
                    label = { Text("Project name") },
                    placeholder = { Text(uiState.activeWallpaper?.title ?: "My Depth Wallpaper") },
                )
            },
            confirmButton = {
                Button(onClick = {
                    showSaveDialog = false
                    onSaveProject(projectNameInput)
                    projectNameInput = ""
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Compact Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Create Studio",
                style = MaterialTheme.typography.headlineSmall,
                color = cs.onBackground,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onUndo, enabled = uiState.canUndo, modifier = Modifier.testTag("create_undo_button")) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = onRedo, enabled = uiState.canRedo, modifier = Modifier.testTag("create_redo_button")) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
            }
            IconButton(onClick = { showSaveDialog = true }, modifier = Modifier.testTag("create_save_project_button")) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save project")
            }
            IconButton(onClick = onOpenLivePreview, modifier = Modifier.testTag("create_preview_button")) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = "Full preview & apply")
            }
        }

        // Live Studio Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(215.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenLivePreview),
        ) {
            DepthSceneCanvas(
                config = cfg,
                backgroundBitmap = uiState.baseBitmap,
                foregroundBitmap = uiState.foregroundBitmap,
                autoClockDark = autoDark,
                weather = uiState.weather,
                enableAmbientMotion = false,
                clockScaleFactor = 0.50f,
                modifier = Modifier.fillMaxSize(),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
            ) {
                SmallStagePill(Icons.Rounded.AddPhotoAlternate, "Gallery") {
                    openDocLauncher.launch(arrayOf("image/*"))
                }
                SmallStagePill(Icons.Rounded.CameraAlt, "Camera") {
                    cameraLauncher.launch(onCreateCameraUri())
                }
                SmallStagePill(Icons.Rounded.Crop, "Crop") {
                    onReCropActive()
                }
                SmallStagePill(Icons.Rounded.Brush, "Mask") {
                    if (uiState.baseBitmap != null) showMaskEditor = true
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val tabs = listOf("Depth", "Clock", "Adjust")
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("create_tab_${title.lowercase()}"),
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        StudioSectionCard("Subject Segmentation") {
                            ToggleRow(
                                title = "Enable Depth Effect",
                                subtitle = "Place clock naturally behind isolated subject",
                                checked = cfg.depthEffectEnabled,
                                onCheckedChange = { v -> onUpdateConfig(true) { it.copy(depthEffectEnabled = v) } },
                            )
                            val statusText = when (val ds = uiState.depthState) {
                                is DepthProcessingState.Ready -> "${ds.engineUsed} · ${ds.coveragePercent}% subject"
                                is DepthProcessingState.Processing -> ds.stageLabel
                                is DepthProcessingState.Fallback -> ds.reason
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
                                OutlinedButton(
                                    onClick = onReprocessDepth,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Re-segment")
                                }
                                Button(
                                    onClick = { if (uiState.baseBitmap != null) showMaskEditor = true },
                                    modifier = Modifier.weight(1f).testTag("open_mask_editor_button"),
                                ) {
                                    Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refine Mask")
                                }
                            }
                        }
                    }
                    item {
                        StudioSectionCard("Foreground Layer Position") {
                            LabeledSlider(
                                label = "Subject Scale",
                                valueText = "${(cfg.subjectScale * 100).roundToInt()}%",
                                value = cfg.subjectScale,
                                range = 0.75f..1.55f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(subjectScale = v) } },
                            )
                            LabeledSlider(
                                label = "Horizontal Offset",
                                valueText = "${(cfg.subjectOffsetX * 100).roundToInt()}%",
                                value = cfg.subjectOffsetX,
                                range = -0.35f..0.35f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(subjectOffsetX = v) } },
                            )
                            LabeledSlider(
                                label = "Vertical Offset",
                                valueText = "${(cfg.subjectOffsetY * 100).roundToInt()}%",
                                value = cfg.subjectOffsetY,
                                range = -0.30f..0.30f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(subjectOffsetY = v) } },
                            )
                            TextButton(
                                onClick = {
                                    onUpdateConfig(true) {
                                        it.copy(subjectScale = 1f, subjectOffsetX = 0f, subjectOffsetY = 0f)
                                    }
                                },
                            ) { Text("Reset Foreground Position") }
                        }
                    }
                }

                1 -> {
                    item {
                        StudioSectionCard("Clock Style & Font Library (13 Fonts)") {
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
                            Text(
                                "Legally bundled open-source fonts (instant preview)",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                ClockFontFamily.entries.forEach { font ->
                                    val selected = cfg.clockFont == font
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) cs.primary.copy(alpha = 0.18f) else cs.surface,
                                        border = BorderStroke(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) cs.primary else cs.outlineVariant,
                                        ),
                                        modifier = Modifier
                                            .width(106.dp)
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
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.onSurface,
                                            )
                                            Text(
                                                text = font.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) cs.primary else cs.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        StudioSectionCard("Clock Color & Opacity") {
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
                                            .padding(2.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (mode == ClockColorMode.ACCENT) cs.primary
                                                    else Color(mode.previewHex)
                                                )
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
                                range = 0.35f..1f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(clockOpacity = v) } },
                            )
                        }
                    }

                    item {
                        StudioSectionCard("Typography & Placement") {
                            LabeledSlider(
                                label = "Font Size",
                                valueText = "${cfg.clockSizeSp.roundToInt()} sp",
                                value = cfg.clockSizeSp,
                                range = 64f..165f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(clockSizeSp = v) } },
                            )
                            LabeledSlider(
                                label = "Font Weight",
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
                                range = -6f..12f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(clockLetterSpacingSp = v) } },
                            )
                            LabeledSlider(
                                label = "Width Scale",
                                valueText = "${(cfg.clockWidthScale * 100).roundToInt()}%",
                                value = cfg.clockWidthScale,
                                range = 0.78f..1.22f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(clockWidthScale = v) } },
                            )
                            LabeledSlider(
                                label = "Vertical Position",
                                valueText = "${(cfg.clockOffsetY * 100).roundToInt()}%",
                                value = cfg.clockOffsetY,
                                range = -0.14f..0.40f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(clockOffsetY = v) } },
                            )
                            LabeledSlider(
                                label = "Horizontal Position",
                                valueText = "${(cfg.clockOffsetX * 100).roundToInt()}%",
                                value = cfg.clockOffsetX,
                                range = -0.25f..0.25f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(clockOffsetX = v) } },
                            )
                            if (cfg.clockStyle == ClockStylePreset.STACKED_BOLD) {
                                LabeledSlider(
                                    label = "Stacked Line Spacing",
                                    valueText = "${(cfg.clockLineHeightFactor * 100).roundToInt()}%",
                                    value = cfg.clockLineHeightFactor,
                                    range = 0.74f..1.15f,
                                    onChange = { v -> onUpdateConfig(false) { it.copy(clockLineHeightFactor = v) } },
                                )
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

                else -> {
                    item {
                        StudioSectionCard("Photo & Color Grading") {
                            LabeledSlider(
                                label = "Brightness",
                                valueText = "${(cfg.bgBrightness * 100).roundToInt()}%",
                                value = cfg.bgBrightness,
                                range = -0.35f..0.35f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(bgBrightness = v) } },
                            )
                            LabeledSlider(
                                label = "Contrast",
                                valueText = "${(cfg.bgContrast * 100).roundToInt()}%",
                                value = cfg.bgContrast,
                                range = 0.7f..1.5f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(bgContrast = v) } },
                            )
                            LabeledSlider(
                                label = "Saturation",
                                valueText = "${(cfg.bgSaturation * 100).roundToInt()}%",
                                value = cfg.bgSaturation,
                                range = 0.0f..1.6f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(bgSaturation = v) } },
                            )
                            LabeledSlider(
                                label = "Temperature (Cool / Warm)",
                                valueText = "${(cfg.bgTemperature * 100).roundToInt()}",
                                value = cfg.bgTemperature,
                                range = -0.8f..0.8f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(bgTemperature = v) } },
                            )
                            LabeledSlider(
                                label = "Background Blur",
                                valueText = "${cfg.backgroundBlurRadius.roundToInt()} px",
                                value = cfg.backgroundBlurRadius,
                                range = 0f..22f,
                                onChange = { v -> onUpdateConfig(false) { it.copy(backgroundBlurRadius = v) } },
                            )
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
                                }
                            ) { Text("Reset Color Adjustments") }
                        }
                    }

                    item {
                        StudioSectionCard("Optional Weather Widget (No Location Permission)") {
                            ToggleRow(
                                title = "Show Weather",
                                subtitle = "Real data via Open-Meteo using manual city search",
                                checked = cfg.showWeatherWidget,
                                onCheckedChange = { v -> onUpdateConfig(true) { it.copy(showWeatherWidget = v) } },
                            )
                            if (cfg.showWeatherWidget) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = cityQuery,
                                        onValueChange = { cityQuery = it },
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
                                                cityQuery = city.name
                                            }
                                            .padding(vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = city.displayLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(12.dp),
                                        )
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
                                            text = "${weather.cityName}: ${weather.temperatureC.roundToInt()}°C · ${weather.conditionLabel}$staleTag",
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
                    }

                    item {
                        StudioSectionCard("Optional Caption Tag") {
                            ToggleRow(
                                title = "Show Caption Chip",
                                subtitle = "Small bottom tag (optional)",
                                checked = cfg.showCaptionTag,
                                onCheckedChange = { v -> onUpdateConfig(true) { it.copy(showCaptionTag = v) } },
                            )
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
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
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
private fun SmallStagePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}
