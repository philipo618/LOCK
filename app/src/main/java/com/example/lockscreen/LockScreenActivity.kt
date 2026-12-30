package com.example.lockscreen

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PDDepthApplication
import com.example.data.model.DepthConfig
import com.example.data.model.DepthProcessingState
import com.example.notifications.NotificationRepository
import com.example.system.LockScreenPermissions
import com.example.system.rememberBatteryStatus
import com.example.ui.theme.PDDepthTheme
import kotlinx.coroutines.flow.first

/**
 * Full-screen Custom Lock Screen Activity shown when the device wakes (or via Test Lock Screen).
 *
 * Security model:
 * - Uses official Android APIs: [setShowWhenLocked] & [setTurnScreenOn] (API 27+) with
 *   FLAG_SHOW_WHEN_LOCKED / FLAG_TURN_SCREEN_ON fallback on API 24-26.
 * - NEVER replaces, fakes, or bypasses secure Android/Samsung Keyguard (PIN/pattern/password/fingerprint).
 * - On swipe-up unlock, delegates directly to [KeyguardManager.requestDismissKeyguard] so Android/Samsung
 *   handles actual device authentication when required.
 */
class LockScreenActivity : ComponentActivity() {

    private var isTestMode = false
    private var dismissReceiverRegistered = false

    private val finishReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_FINISH_LOCK_SCREEN) {
                finishSilently()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isTestMode = intent?.getBooleanExtra(EXTRA_TEST_MODE, false) ?: false

        applyLockScreenWindowFlags()
        enableEdgeToEdge()
        hideSystemNavigationChrome()
        registerFinishReceiver()

        val app = application as PDDepthApplication
        val container = app.container

        setContent {
            val config by container.preferencesRepository.configFlow
                .collectAsStateWithLifecycle(initialValue = DepthConfig())
            val wallpapers by container.wallpaperRepository.allWallpapersFlow
                .collectAsStateWithLifecycle(initialValue = container.wallpaperRepository.curatedWallpapers)
            val weather by container.preferencesRepository.weatherCacheFlow
                .collectAsStateWithLifecycle(initialValue = null)
            val notifications by NotificationRepository.notifications.collectAsStateWithLifecycle()
            val batteryStatus = rememberBatteryStatus()

            var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
            var fgBitmap by remember { mutableStateOf<Bitmap?>(null) }
            var autoClockDark by remember { mutableStateOf(false) }

            val activeWp = remember(wallpapers, config.selectedWallpaperId) {
                wallpapers.find { it.id == config.selectedWallpaperId } ?: wallpapers.firstOrNull()
            }

            LaunchedEffect(
                activeWp?.id,
                config.depthEffectEnabled,
                config.segmentationMode,
                config.maskThreshold,
                config.edgeFeatherPx,
                config.edgeDecontamination,
                config.maxProcessingSizePx,
            ) {
                val wp = activeWp ?: return@LaunchedEffect
                val loadedBase = container.depthSegmentationEngine.loadWallpaperBitmap(
                    wp,
                    config.maxProcessingSizePx,
                )
                baseBitmap = loadedBase
                if (config.depthEffectEnabled) {
                    val result = container.depthSegmentationEngine.processWallpaper(
                        item = wp,
                        depthEnabled = true,
                        mode = config.segmentationMode,
                        threshold = config.maskThreshold,
                        featherPx = config.edgeFeatherPx,
                        maxSizePx = config.maxProcessingSizePx,
                        edgeDecontamination = config.edgeDecontamination,
                        forceReprocess = false,
                        onProgress = { _, _ -> },
                    )
                    when (result) {
                        is DepthProcessingState.Ready -> {
                            autoClockDark = result.autoClockDark
                            fgBitmap = container.depthSegmentationEngine.loadForegroundBitmap(result.foregroundMaskPath)
                        }
                        is DepthProcessingState.Fallback -> {
                            autoClockDark = result.autoClockDark
                            fgBitmap = null
                        }
                        else -> fgBitmap = null
                    }
                } else {
                    fgBitmap = null
                }
            }

            val notifGranted = remember { LockScreenPermissions.isNotificationAccessGranted(this) }
            val keyguardSecure = remember { LockScreenPermissions.isKeyguardSecure(this) }

            // In test mode back closes cleanly; in real lock screen user swipes up to hand off to Keyguard.
            BackHandler {
                if (isTestMode) finishSilently()
            }

            PDDepthTheme(
                palette = config.themePalette,
                appearanceMode = config.appearanceMode,
            ) {
                LockScreenSurface(
                    config = config,
                    backgroundBitmap = baseBitmap,
                    foregroundBitmap = fgBitmap,
                    autoClockDark = autoClockDark,
                    weather = weather,
                    batteryStatus = batteryStatus,
                    notifications = notifications,
                    notificationAccessGranted = notifGranted,
                    isKeyguardSecure = keyguardSecure,
                    isTestMode = isTestMode,
                    onDismissNotification = { key -> NotificationRepository.dismissNotification(key) },
                    onUnlockRequested = { handleUnlockRequest() },
                    onStatusMessage = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        isTestMode = intent.getBooleanExtra(EXTRA_TEST_MODE, isTestMode)
    }

    override fun onResume() {
        super.onResume()
        hideSystemNavigationChrome()
    }

    override fun onDestroy() {
        if (dismissReceiverRegistered) {
            runCatching { unregisterReceiver(finishReceiver) }
            dismissReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun applyLockScreenWindowFlags() {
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
    }

    private fun hideSystemNavigationChrome() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
    }

    private fun registerFinishReceiver() {
        val filter = IntentFilter(ACTION_FINISH_LOCK_SCREEN)
        runCatching {
            ContextCompat.registerReceiver(
                this,
                finishReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            dismissReceiverRegistered = true
        }
    }

    private fun handleUnlockRequest() {
        if (isTestMode) {
            Toast.makeText(this, "Test Lock Screen closed", Toast.LENGTH_SHORT).show()
            finishSilently()
            return
        }

        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km != null && km.isKeyguardLocked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            km.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        finishSilently()
                    }

                    override fun onDismissCancelled() {
                        // User cancelled PIN/pattern/password/fingerprint — remain on custom lock screen.
                    }

                    override fun onDismissError() {
                        finishSilently()
                    }
                },
            )
        } else if (km != null && km.isKeyguardLocked) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
            finishSilently()
        } else {
            finishSilently()
        }
    }

    private fun finishSilently() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, android.R.anim.fade_out)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, android.R.anim.fade_out)
        }
    }

    companion object {
        const val EXTRA_TEST_MODE = "extra_test_mode"
        const val ACTION_FINISH_LOCK_SCREEN = "com.example.lockscreen.ACTION_FINISH"

        fun createIntent(context: Context, isTestMode: Boolean): Intent {
            return Intent(context, LockScreenActivity::class.java).apply {
                putExtra(EXTRA_TEST_MODE, isTestMode)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
        }

        fun finishIfActive(context: Context) {
            val intent = Intent(ACTION_FINISH_LOCK_SCREEN).setPackage(context.packageName)
            context.sendBroadcast(intent)
        }
    }
}
