package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AspectRatioPreset
import com.example.data.model.CitySuggestion
import com.example.data.model.DepthConfig
import com.example.data.model.DepthProcessingState
import com.example.ui.components.MaskTouchUpDialog
import com.example.ui.components.PhoneDevicePreviewFrame
import com.example.ui.components.PreviewEditTarget
import com.example.ui.theme.EmeraldStatus
import com.example.ui.viewmodel.MainUiState

private val STUDIO_TABS = listOf("Clock", "Image", "Depth", "Scene", "Fonts", "Adjust")

@Composable
fun CreateScreen(
    uiState: MainUiState,
    onNavigateBack: () -> Unit,
    onUpdateConfig: (Boolean, (DepthConfig) -> DepthConfig) -> Unit,
    onOverlapChanged: (Int, Boolean) -> Unit,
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
    BackHandler(onBack = onNavigateBack)

    val cs = MaterialTheme.colorScheme
    val cfg = uiState.config
    var selectedTab by remember { mutableIntStateOf(0) }
    var gestureTarget by remember { mutableStateOf(PreviewEditTarget.CLOCK) }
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
        // ── Compact Studio Header Toolbar ──────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("create_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.activeWallpaper?.title ?: "Create Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = uiState.targetMetrics.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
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
                Icon(Icons.Rounded.Fullscreen, contentDescription = "Full preview and apply")
            }
        }

        // ── Realistic Portrait Smartphone Device Preview Stage ─────────────────
        Surface(
            color = cs.surfaceVariant.copy(alpha = 0.50f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Spacer(modifier = Modifier.width(56.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        PhoneDevicePreviewFrame(
                            targetMetrics = uiState.targetMetrics,
                            config = cfg,
                            backgroundBitmap = uiState.baseBitmap,
                            foregroundBitmap = uiState.foregroundBitmap,
                            autoClockDark = autoDark,
                            weather = uiState.weather,
                            enableAmbientMotion = false,
                            showClockOverlay = true,
                            showSafeAreaGuides = cfg.showSafeAreaGuides,
                            showCameraCutout = true,
                            editTarget = gestureTarget,
                            onUpdateConfig = onUpdateConfig,
                            onOverlapChanged = onOverlapChanged,
                            modifier = Modifier.fillMaxHeight(),
                        )
                    }

                    // Slim vertical studio action rail beside the portrait phone frame
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(56.dp),
                    ) {
                        VerticalToolButton(
                            icon = Icons.Rounded.AddPhotoAlternate,
                            label = "Gallery",
                            active = false,
                            onClick = { openDocLauncher.launch(arrayOf("image/*")) },
                        )
                        VerticalToolButton(
                            icon = Icons.Rounded.CameraAlt,
                            label = "Camera",
                            active = false,
                            onClick = { cameraLauncher.launch(onCreateCameraUri()) },
                        )
                        VerticalToolButton(
                            icon = Icons.Rounded.Crop,
                            label = "Crop",
                            active = false,
                            onClick = onReCropActive,
                        )
                        VerticalToolButton(
                            icon = Icons.Rounded.Brush,
                            label = "Mask",
                            active = false,
                            onClick = { if (uiState.baseBitmap != null) showMaskEditor = true },
                        )
                        VerticalToolButton(
                            icon = Icons.Rounded.GridOn,
                            label = "Guides",
                            active = cfg.showSafeAreaGuides,
                            onClick = { onUpdateConfig(false) { it.copy(showSafeAreaGuides = !it.showSafeAreaGuides) } },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Honest depth overlap status badge
                val (badgeText, badgeDotColor) = when {
                    !cfg.depthEffectEnabled -> "Depth off · flat clock" to cs.onSurfaceVariant
                    uiState.depthState is DepthProcessingState.Processing -> "Analyzing subject mask…" to cs.primary
                    !uiState.hasValidForegroundMask -> "No mask · standard clock" to Color(0xFFF59E0B)
                    uiState.clockOverlapPercent > 0 -> "Clock behind subject · ${uiState.clockOverlapPercent}% overlap" to EmeraldStatus
                    else -> "Mask active · clock clear" to EmeraldStatus
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(badgeDotColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Gesture target selector + quick aspect ratio chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenWith,
                        contentDescription = "Drag and pinch target",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    PreviewEditTarget.entries.forEach { target ->
                        val icon = when (target) {
                            PreviewEditTarget.BACKGROUND -> Icons.Rounded.Wallpaper
                            PreviewEditTarget.FOREGROUND -> Icons.Rounded.Layers
                            PreviewEditTarget.CLOCK -> Icons.Rounded.Schedule
                        }
                        FilterChip(
                            selected = gestureTarget == target,
                            onClick = { gestureTarget = target },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text(target.label, fontSize = 11.sp) },
                            modifier = Modifier.testTag("gesture_target_${target.name.lowercase()}"),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    AspectRatioPreset.entries.forEach { ratio ->
                        FilterChip(
                            selected = cfg.targetAspectRatio == ratio,
                            onClick = { onUpdateConfig(true) { it.copy(targetAspectRatio = ratio) } },
                            label = { Text(ratio.label, fontSize = 11.sp) },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // ── 6 Non-Destructive Editor Tabs ──────────────────────────────────────
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
        ) {
            STUDIO_TABS.forEachIndexed { idx, title ->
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
            item(key = selectedTab) {
                when (selectedTab) {
                    0 -> ClockTabContent(cfg = cfg, onUpdateConfig = onUpdateConfig)
                    1 -> ImageTabContent(
                        cfg = cfg,
                        onUpdateConfig = onUpdateConfig,
                        onPickGallery = { openDocLauncher.launch(arrayOf("image/*")) },
                        onOpenCamera = { cameraLauncher.launch(onCreateCameraUri()) },
                        onReCropActive = onReCropActive,
                    )
                    2 -> DepthTabContent(
                        uiState = uiState,
                        onUpdateConfig = onUpdateConfig,
                        onReprocessDepth = onReprocessDepth,
                        onOpenMaskEditor = { if (uiState.baseBitmap != null) showMaskEditor = true },
                    )
                    3 -> SceneTabContent(cfg = cfg, onUpdateConfig = onUpdateConfig)
                    4 -> FontsTabContent(cfg = cfg, onUpdateConfig = onUpdateConfig)
                    else -> AdjustTabContent(
                        uiState = uiState,
                        cityQuery = cityQuery,
                        onCityQueryChange = { cityQuery = it },
                        onUpdateConfig = onUpdateConfig,
                        onSearchCities = onSearchCities,
                        onSelectCity = onSelectCity,
                        onRefreshWeather = onRefreshWeather,
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) cs.primary.copy(alpha = 0.22f) else cs.surface,
        border = BorderStroke(1.dp, if (active) cs.primary else cs.outlineVariant),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clickable(onClick = onClick)
            .testTag("studio_tool_${label.lowercase()}"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) cs.primary else cs.onSurface,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                color = if (active) cs.primary else cs.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
