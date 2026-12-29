package com.example.system

import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.View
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
import com.example.data.model.LockScreenConfig
import com.example.ui.screens.ImmersiveLockScreenHost
import com.example.ui.theme.PDLockScreenTheme

/**
 * Dedicated full-screen lock screen presentation Activity.
 *
 * Android 10 (API 29 / Samsung Galaxy S9+) integration:
 * - setShowWhenLocked(true) & setTurnScreenOn(true)
 * - Dual immersive sticky status-bar hiding (WindowInsetsControllerCompat + legacy API 24-29 flags)
 * - KeyguardManager.requestDismissKeyguard() so Samsung's trusted lock screen stays respected
 * - Instant reuse of cached foreground cutouts (no expensive ML Kit re-run on wake)
 */
class LockScreenActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenWindow()
        enableEdgeToEdge()
        hideSystemBarsImmersive()

        val app = application as PDLockScreenApplication
        val container = app.container

        setContent {
            val config by container.preferencesRepository.configFlow.collectAsStateWithLifecycle(
                initialValue = LockScreenConfig()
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

            LaunchedEffect(
                activeWallpaper?.id,
                config.depthEffectEnabled,
                config.segmentationMode,
                config.maskThreshold,
                config.edgeFeatherPx,
                config.edgeDecontamination,
            ) {
                val wp = activeWallpaper ?: return@LaunchedEffect
                baseBitmap = container.depthSegmentationEngine.loadWallpaperBitmap(wp, config.maxProcessingSizePx)
                val state = container.depthSegmentationEngine.processWallpaper(
                    item = wp,
                    depthEnabled = config.depthEffectEnabled,
                    mode = config.segmentationMode,
                    threshold = config.maskThreshold,
                    featherPx = config.edgeFeatherPx,
                    maxSizePx = config.maxProcessingSizePx,
                    edgeDecontamination = config.edgeDecontamination,
                    forceReprocess = false, // Always prefer cached mask on wake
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        hideSystemBarsImmersive()
    }

    override fun onResume() {
        super.onResume()
        LockScreenCompanionService.cancelWakeNotification(this)
        val app = application as PDLockScreenApplication
        app.container.systemStatusMonitor.startMonitoring()
        hideSystemBarsImmersive()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBarsImmersive()
        }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun hideSystemBarsImmersive() {
        // Modern WindowInsetsControllerCompat (Android 11+ & AndroidX compat)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        // Explicit Android 10 (API 29) sticky immersive flags so Samsung One UI hides status bar without layout jump
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                )
        }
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
                            hideSystemBarsImmersive()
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
