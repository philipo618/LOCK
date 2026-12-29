package com.example.system

import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PDLockScreenApplication
import com.example.data.model.DepthProcessingState
import com.example.ui.screens.ImmersiveLockScreenHost
import com.example.ui.theme.PDLockScreenTheme

/**
 * Dedicated full-screen lock screen presentation Activity.
 *
 * Uses supported Android 10 (API 29) APIs:
 * - setShowWhenLocked(true) & setTurnScreenOn(true)
 * - KeyguardManager.requestDismissKeyguard() so Samsung's trusted lock screen stays respected.
 */
class LockScreenActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenWindow()
        enableEdgeToEdge()
        hideSystemBars()

        val app = application as PDLockScreenApplication
        val container = app.container

        setContent {
            val config by container.preferencesRepository.configFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.model.LockScreenConfig()
            )
            val wallpapers by container.wallpaperRepository.allWallpapersFlow.collectAsStateWithLifecycle(
                initialValue = container.wallpaperRepository.curatedWallpapers
            )
            val sysStatus by container.systemStatusMonitor.status.collectAsStateWithLifecycle()

            var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
            var fgBitmap by remember { mutableStateOf<Bitmap?>(null) }
            var depthState by remember { mutableStateOf<DepthProcessingState>(DepthProcessingState.Idle) }

            val activeWallpaper = remember(config.selectedWallpaperId, wallpapers) {
                wallpapers.find { it.id == config.selectedWallpaperId } ?: wallpapers.firstOrNull()
            }

            LaunchedEffect(activeWallpaper?.id, config.depthEffectEnabled, config.segmentationMode, config.maskThreshold, config.edgeFeatherPx) {
                val wp = activeWallpaper ?: return@LaunchedEffect
                baseBitmap = container.depthSegmentationEngine.loadWallpaperBitmap(wp, config.maxProcessingSizePx)
                val state = container.depthSegmentationEngine.processWallpaper(
                    item = wp,
                    depthEnabled = config.depthEffectEnabled,
                    mode = config.segmentationMode,
                    threshold = config.maskThreshold,
                    featherPx = config.edgeFeatherPx,
                    maxSizePx = config.maxProcessingSizePx,
                )
                depthState = state
                fgBitmap = if (state is DepthProcessingState.Ready) {
                    container.depthSegmentationEngine.loadForegroundBitmap(state.foregroundMaskPath)
                } else null
            }

            PDLockScreenTheme(accentPreset = config.accentPreset) {
                ImmersiveLockScreenHost(
                    config = config,
                    backgroundBitmap = baseBitmap,
                    foregroundBitmap = fgBitmap,
                    depthState = depthState,
                    systemStatus = sysStatus,
                    credentialVault = container.authCredentialVault,
                    onToggleFlashlight = { container.systemStatusMonitor.toggleFlashlight() },
                    onOpenCamera = { launchCameraSafely(container.systemStatusMonitor) },
                    onOpenEmergencyDialer = { openEmergencyDialer() },
                    onUnlockComplete = { requestSystemUnlockAndFinish() },
                    onClosePreview = null,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as PDLockScreenApplication
        app.container.systemStatusMonitor.startMonitoring()
        hideSystemBars()
    }

    override fun onPause() {
        val app = application as PDLockScreenApplication
        app.container.systemStatusMonitor.stopMonitoring()
        super.onPause()
    }

    private fun configureLockScreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun requestSystemUnlockAndFinish() {
        val km = getSystemService(KeyguardManager::class.java)
        if (km != null && km.isKeyguardLocked) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                km.requestDismissKeyguard(
                    this,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() {
                            finish()
                        }

                        override fun onDismissError() {
                            finish()
                        }

                        override fun onDismissCancelled() {
                            // Keep custom screen visible if native Keyguard was cancelled.
                        }
                    }
                )
            } else {
                finish()
            }
        } else {
            finish()
        }
    }

    private fun launchCameraSafely(monitor: SystemStatusMonitor) {
        try {
            startActivity(monitor.buildCameraIntent())
        } catch (_: Exception) {
            Toast.makeText(this, "No camera app available.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openEmergencyDialer() {
        try {
            val intent = Intent(Intent.ACTION_DIAL).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open dialer.", Toast.LENGTH_SHORT).show()
        }
    }
}
