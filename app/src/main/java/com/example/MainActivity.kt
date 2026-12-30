package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.WallpaperCropDialog
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.EffectsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LivePreviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PDDepthTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.wallpaper.WallpaperHelper

enum class AppDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    CREATE(R.string.nav_create, Icons.Rounded.Layers, Icons.Outlined.Layers, "nav_create"),
    LIBRARY(R.string.nav_wallpapers, Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_library"),
    EFFECTS(R.string.nav_effects, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_effects"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val pendingCrop by viewModel.pendingCrop.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            var activeDestination by remember { mutableStateOf(AppDestination.HOME) }

            LaunchedEffect(Unit) {
                viewModel.toastEvents.collect { msg -> snackbarHostState.showSnackbar(msg) }
            }
            LaunchedEffect(Unit) {
                viewModel.shareUriEvents.collect { uri -> launchShareIntent(uri) }
            }
            LaunchedEffect(Unit) {
                viewModel.chooserFallbackEvents.collect { uri -> launchWallpaperChooser(uri) }
            }

            PDDepthTheme(
                palette = uiState.config.themePalette,
                appearanceMode = uiState.config.appearanceMode,
            ) {
                val cs = MaterialTheme.colorScheme

                pendingCrop?.let { cropReq ->
                    WallpaperCropDialog(
                        sourceBitmap = cropReq.bitmap,
                        initialLabel = cropReq.initialLabel,
                        accentColor = cs.primary,
                        onConfirmCrop = { cropped, label -> viewModel.confirmCropAndApply(cropped, label) },
                        onDismiss = { viewModel.cancelPendingCrop() },
                    )
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            containerColor = cs.background,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = cs.surface,
                                        windowInsets = WindowInsets.navigationBars,
                                    ) {
                                        AppDestination.entries.forEach { dest ->
                                            val selected = activeDestination == dest
                                            val label = stringResource(dest.labelRes)
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { activeDestination = dest },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = label,
                                                    )
                                                },
                                                label = { Text(label) },
                                                modifier = Modifier.testTag(dest.testTag),
                                            )
                                        }
                                    }
                                }
                            },
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                            ) {
                                if (useRail) {
                                    NavigationRail(
                                        containerColor = cs.surface,
                                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                                    ) {
                                        AppDestination.entries.forEach { dest ->
                                            val selected = activeDestination == dest
                                            val label = stringResource(dest.labelRes)
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { activeDestination = dest },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = label,
                                                    )
                                                },
                                                label = { Text(label) },
                                                modifier = Modifier.testTag(dest.testTag),
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (activeDestination) {
                                        AppDestination.HOME -> HomeScreen(
                                            uiState = uiState,
                                            onOpenCreate = { activeDestination = AppDestination.CREATE },
                                            onOpenEffects = { activeDestination = AppDestination.EFFECTS },
                                            onOpenLibrary = { activeDestination = AppDestination.LIBRARY },
                                            onOpenLivePreview = { viewModel.setLivePreviewVisible(true) },
                                            onSelectWallpaper = viewModel::selectWallpaper,
                                            onOpenProject = { proj ->
                                                viewModel.openProject(proj)
                                                activeDestination = AppDestination.CREATE
                                            },
                                        )

                                        AppDestination.CREATE -> CreateScreen(
                                            uiState = uiState,
                                            onNavigateBack = { activeDestination = AppDestination.HOME },
                                            onUpdateConfig = { record, fn -> viewModel.updateConfig(record, fn) },
                                            onOverlapChanged = viewModel::updateOverlapMetrics,
                                            onUndo = viewModel::undoConfig,
                                            onRedo = viewModel::redoConfig,
                                            onImportPhotoUri = { uri -> viewModel.startGalleryCropImport(uri) },
                                            onCreateCameraUri = viewModel::createCameraCaptureUri,
                                            onCameraCaptured = viewModel::handleCameraCaptureResult,
                                            onReCropActive = viewModel::startReCropActiveWallpaper,
                                            onReprocessDepth = viewModel::reprocessCurrentWallpaper,
                                            onSaveManualMask = viewModel::saveManualMask,
                                            onResetManualMask = viewModel::resetManualMask,
                                            onSaveProject = viewModel::saveCurrentAsProject,
                                            onOpenLivePreview = { viewModel.setLivePreviewVisible(true) },
                                            onSearchCities = viewModel::searchWeatherCities,
                                            onSelectCity = viewModel::selectWeatherCity,
                                            onRefreshWeather = { viewModel.refreshWeather() },
                                        )

                                        AppDestination.LIBRARY -> LibraryScreen(
                                            wallpapers = uiState.wallpapers,
                                            projects = uiState.projects,
                                            selectedWallpaperId = uiState.config.selectedWallpaperId,
                                            onSelectWallpaper = { wp ->
                                                viewModel.selectWallpaper(wp)
                                                activeDestination = AppDestination.CREATE
                                            },
                                            onImportPhotoUri = { uri -> viewModel.startGalleryCropImport(uri) },
                                            onCreateCameraUri = viewModel::createCameraCaptureUri,
                                            onCameraCaptured = viewModel::handleCameraCaptureResult,
                                            onReCropActive = viewModel::startReCropActiveWallpaper,
                                            onDeleteCustomWallpaper = viewModel::deleteUserWallpaper,
                                            onOpenProject = { proj ->
                                                viewModel.openProject(proj)
                                                activeDestination = AppDestination.CREATE
                                            },
                                            onDuplicateProject = viewModel::duplicateProject,
                                            onDeleteProject = viewModel::deleteProject,
                                            onPreviewAndApplyProject = { proj ->
                                                viewModel.openProject(proj)
                                                viewModel.setLivePreviewVisible(true)
                                            },
                                        )

                                        AppDestination.EFFECTS -> EffectsScreen(
                                            uiState = uiState,
                                            onUpdateConfig = { fn -> viewModel.updateConfig(true, fn) },
                                        )

                                        AppDestination.SETTINGS -> SettingsScreen(
                                            config = uiState.config,
                                            wallpaperCapabilities = uiState.wallpaperCapabilities,
                                            cacheSizeBytes = uiState.cacheSizeBytes,
                                            onUpdateConfig = { fn -> viewModel.updateConfig(false, fn) },
                                            onClearCache = viewModel::clearDepthCache,
                                            onResetSettings = viewModel::resetVisualSettings,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState.showLivePreview,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        LivePreviewScreen(
                            uiState = uiState,
                            onClose = { viewModel.setLivePreviewVisible(false) },
                            onApplyWallpaper = { target, includeClock ->
                                viewModel.applyAsWallpaper(this@MainActivity, target, includeClock)
                            },
                            onSaveToGallery = { includeClock ->
                                viewModel.exportAndSaveToGallery(this@MainActivity, includeClock)
                            },
                            onShare = { includeClock ->
                                viewModel.shareCurrentWallpaper(this@MainActivity, includeClock)
                            },
                        )
                    }
                }
            }
        }
    }

    private fun launchShareIntent(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(Intent.createChooser(intent, "Share PD Depth Effect Wallpaper")) }
            .onFailure { viewModel.emitMessage("No app available to share image.") }
    }

    private fun launchWallpaperChooser(uri: Uri) {
        val intent = WallpaperHelper.buildSystemChooserIntent(this, uri)
        runCatching { startActivity(intent) }
            .onFailure { viewModel.emitMessage("System wallpaper chooser unavailable.") }
    }
}
