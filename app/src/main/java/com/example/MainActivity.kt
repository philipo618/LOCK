package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.CustomizeStudioScreen
import com.example.ui.screens.ImmersiveLockScreenHost
import com.example.ui.screens.PreviewHomeScreen
import com.example.ui.screens.SettingsAndAboutScreen
import com.example.ui.screens.UnlockSecurityScreen
import com.example.ui.screens.WallpapersScreen
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.PDLockScreenTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateTextMuted
import com.example.ui.viewmodel.MainViewModel

enum class AppDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    PREVIEW(R.string.nav_preview, Icons.Rounded.Smartphone, Icons.Outlined.Smartphone, "nav_preview"),
    WALLPAPERS(R.string.nav_wallpapers, Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_wallpapers"),
    STUDIO(R.string.nav_studio, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_studio"),
    SECURITY(R.string.nav_security, Icons.Rounded.Lock, Icons.Outlined.Lock, "nav_security"),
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
            var activeDestination by remember { mutableStateOf(AppDestination.PREVIEW) }

            LaunchedEffect(Unit) {
                viewModel.toastEvents.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }

            PDLockScreenTheme(accentPreset = uiState.config.accentPreset) {
                val accentColor = Color(uiState.config.accentPreset.colorHex)

                pendingCrop?.let { cropReq ->
                    com.example.ui.components.WallpaperCropDialog(
                        sourceBitmap = cropReq.bitmap,
                        initialLabel = cropReq.initialLabel,
                        accentColor = accentColor,
                        onConfirmCrop = { cropped, label ->
                            viewModel.confirmCropAndApply(cropped, label)
                        },
                        onDismiss = { viewModel.cancelPendingCrop() },
                    )
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            containerColor = NavyVoid,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = NavyDeep,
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
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = PureWhite,
                                                    selectedTextColor = accentColor,
                                                    indicatorColor = accentColor.copy(alpha = 0.24f),
                                                    unselectedIconColor = SlateTextMuted,
                                                    unselectedTextColor = SlateTextMuted,
                                                ),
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
                                        containerColor = NavyDeep,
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
                                                colors = NavigationRailItemDefaults.colors(
                                                    selectedIconColor = PureWhite,
                                                    selectedTextColor = accentColor,
                                                    indicatorColor = accentColor.copy(alpha = 0.24f),
                                                    unselectedIconColor = SlateTextMuted,
                                                    unselectedTextColor = SlateTextMuted,
                                                ),
                                                modifier = Modifier.testTag(dest.testTag),
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (activeDestination) {
                                        AppDestination.PREVIEW -> PreviewHomeScreen(
                                            uiState = uiState,
                                            onLaunchFullPreview = { viewModel.setLivePreviewVisible(true) },
                                            onSelectWallpaper = viewModel::selectWallpaper,
                                            onReprocessDepth = viewModel::reprocessCurrentWallpaper,
                                            onOpenCustomize = { activeDestination = AppDestination.STUDIO },
                                            onOpenWallpapers = { activeDestination = AppDestination.WALLPAPERS },
                                            onOpenUnlockSecurity = { activeDestination = AppDestination.SECURITY },
                                        )

                                        AppDestination.WALLPAPERS -> WallpapersScreen(
                                            wallpapers = uiState.wallpapers,
                                            selectedWallpaperId = uiState.config.selectedWallpaperId,
                                            accentColor = accentColor,
                                            onSelectWallpaper = viewModel::selectWallpaper,
                                            onImportPhotoUri = viewModel::startGalleryCropImport,
                                            onReCropActive = viewModel::startReCropActiveWallpaper,
                                            onDeleteCustomWallpaper = viewModel::deleteUserWallpaper,
                                        )

                                        AppDestination.STUDIO -> CustomizeStudioScreen(
                                            uiState = uiState,
                                            onUpdateConfig = viewModel::updateConfig,
                                            onReprocessDepth = viewModel::reprocessCurrentWallpaper,
                                            onSaveManualMask = viewModel::saveManualMask,
                                            onResetManualMask = viewModel::resetManualMask,
                                        )

                                        AppDestination.SECURITY -> UnlockSecurityScreen(
                                            config = uiState.config,
                                            isDeviceKeyguardSecure = uiState.systemStatus.isKeyguardSecure,
                                            credentialVault = viewModel.credentialVault,
                                            onUpdateConfig = viewModel::updateConfig,
                                            onSaveCredential = viewModel::saveCredential,
                                            onClearAllCredentials = viewModel::clearAllAuthCredentials,
                                            onMessage = viewModel::emitMessage,
                                        )

                                        AppDestination.SETTINGS -> SettingsAndAboutScreen(
                                            config = uiState.config,
                                            integrationStatus = uiState.integrationStatus,
                                            cacheSizeBytes = uiState.cacheSizeBytes,
                                            onUpdateConfig = viewModel::updateConfig,
                                            onToggleCompanion = { enabled ->
                                                viewModel.toggleCompanionService(this@MainActivity, enabled)
                                            },
                                            onRefreshIntegration = {
                                                viewModel.refreshIntegrationStatus(this@MainActivity)
                                            },
                                            onClearCache = viewModel::clearDepthCache,
                                            onResetSettings = viewModel::resetCustomizations,
                                            onMessage = viewModel::emitMessage,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Full-screen interactive Live Preview overlay
                    AnimatedVisibility(
                        visible = uiState.showLivePreview,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        ImmersiveLockScreenHost(
                            config = uiState.config,
                            backgroundBitmap = uiState.baseBitmap,
                            foregroundBitmap = uiState.foregroundBitmap,
                            depthState = uiState.depthState,
                            systemStatus = uiState.systemStatus,
                            credentialVault = viewModel.credentialVault,
                            onToggleFlashlight = { viewModel.systemStatusMonitor.toggleFlashlight() },
                            onOpenCamera = { launchCameraSafely() },
                            onOpenEmergencyDialer = { launchDialerSafely() },
                            onUnlockComplete = {
                                viewModel.setLivePreviewVisible(false)
                                viewModel.emitMessage("Unlocked smoothly")
                            },
                            onClosePreview = { viewModel.setLivePreviewVisible(false) },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.systemStatusMonitor.startMonitoring()
        viewModel.refreshIntegrationStatus(this)
    }

    override fun onPause() {
        viewModel.systemStatusMonitor.stopMonitoring()
        super.onPause()
    }

    private fun launchCameraSafely() {
        try {
            startActivity(viewModel.systemStatusMonitor.buildCameraIntent())
        } catch (_: Exception) {
            Toast.makeText(this, "No camera app available.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchDialerSafely() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL))
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open dialer.", Toast.LENGTH_SHORT).show()
        }
    }
}
