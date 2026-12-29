package com.example.ui.screens

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AnimationIntensity
import com.example.data.model.DepthProcessingState
import com.example.data.model.LockScreenConfig
import com.example.data.model.SystemStatusSnapshot
import com.example.data.model.UnlockMethod
import com.example.data.security.AuthCredentialVault
import com.example.system.rememberParallaxOffset
import com.example.ui.components.AuthGateOverlay
import com.example.ui.components.DepthLockCanvas
import com.example.ui.components.StatusInfoBar
import com.example.ui.components.SwipeUnlockOverlay
import com.example.ui.theme.DarkInkClock
import com.example.ui.theme.PureWhite

/**
 * Full-screen immersive Lock Screen presentation host.
 * Shared identically by LockScreenActivity and the in-app Live Preview mode.
 */
@Composable
fun ImmersiveLockScreenHost(
    config: LockScreenConfig,
    backgroundBitmap: Bitmap?,
    foregroundBitmap: Bitmap?,
    depthState: DepthProcessingState,
    systemStatus: SystemStatusSnapshot,
    credentialVault: AuthCredentialVault,
    onToggleFlashlight: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenEmergencyDialer: () -> Unit,
    onUnlockComplete: () -> Unit,
    onClosePreview: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    var rawDragProgress by remember { mutableFloatStateOf(0f) }
    var showAuthGate by remember { mutableStateOf(false) }

    val smoothDragProgress by animateFloatAsState(
        targetValue = if (showAuthGate) 1f else rawDragProgress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "swipe_progress"
    )

    val parallaxEnabled = config.animationIntensity != AnimationIntensity.REDUCED && !showAuthGate
    val parallaxOffset by rememberParallaxOffset(enabled = parallaxEnabled)

    val autoClockDark = when (depthState) {
        is DepthProcessingState.Ready -> depthState.autoClockDark
        is DepthProcessingState.Fallback -> depthState.autoClockDark
        else -> false
    }
    val statusTint = if (autoClockDark && !showAuthGate) DarkInkClock else PureWhite
    val accentColor = Color(config.accentPreset.colorHex)

    if (onClosePreview != null) {
        BackHandler {
            if (showAuthGate) {
                showAuthGate = false
                rawDragProgress = 0f
            } else {
                onClosePreview()
            }
        }
    }

    val handleUnlockTriggered: () -> Unit = {
        if (config.hapticFeedbackEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
        val needsAuth = config.unlockMethod != UnlockMethod.SWIPE_ONLY &&
            credentialVault.isConfigured(config.unlockMethod)
        if (needsAuth) {
            showAuthGate = true
        } else {
            rawDragProgress = 1f
            onUnlockComplete()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Core 3-layer Depth Effect wallpaper + clock + foreground subject
        DepthLockCanvas(
            config = config,
            backgroundBitmap = backgroundBitmap,
            foregroundBitmap = foregroundBitmap,
            autoClockDark = autoClockDark,
            systemStatus = systemStatus,
            parallaxNormalized = parallaxOffset,
            swipeProgress = smoothDragProgress,
            extraBlurAmount = if (showAuthGate) 16f else (rawDragProgress * 8f),
        )

        // Custom genuine system status bar (uses display cutout safe margin without layout shift)
        if (config.showCustomStatusBar && !showAuthGate) {
            StatusInfoBar(
                status = systemStatus,
                config = config,
                tintColor = statusTint,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
            )
        }

        // Swipe-to-unlock gesture overlay + shortcuts
        AnimatedVisibility(
            visible = !showAuthGate,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
        ) {
            SwipeUnlockOverlay(
                accentColor = accentColor,
                lightStyle = config.unlockLightStyle,
                sensitivity = config.gestureSensitivity,
                showShortcuts = config.showShortcuts,
                hasFlashlight = systemStatus.hasFlashlight,
                isFlashlightOn = systemStatus.isFlashlightOn,
                dragProgress = rawDragProgress,
                onDragProgressChange = { rawDragProgress = it },
                onUnlockTriggered = handleUnlockTriggered,
                onToggleFlashlight = onToggleFlashlight,
                onOpenCamera = onOpenCamera,
            )
        }

        // Optional Auth Gate (PIN / Password / Pattern)
        AnimatedVisibility(
            visible = showAuthGate,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(260)),
            exit = fadeOut(tween(180)),
        ) {
            AuthGateOverlay(
                method = config.unlockMethod,
                pinLength = config.pinLength,
                accentColor = accentColor,
                hapticsEnabled = config.hapticFeedbackEnabled,
                lockoutSecondsInitial = credentialVault.getLockoutSecondsRemaining(),
                onVerify = { secret ->
                    credentialVault.verifyCredential(config.unlockMethod, secret)
                },
                onSuccess = {
                    showAuthGate = false
                    rawDragProgress = 0f
                    onUnlockComplete()
                },
                onEmergencyClick = onOpenEmergencyDialer,
                onBack = {
                    showAuthGate = false
                    rawDragProgress = 0f
                },
            )
        }

        // Close button only when opened as an in-app Live Preview
        if (onClosePreview != null && !showAuthGate) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 44.dp, end = 14.dp)
                    .size(48.dp)
                    .testTag("close_live_preview_button"),
            ) {
                IconButton(onClick = onClosePreview) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Exit live preview",
                        tint = PureWhite,
                    )
                }
            }
        }
    }
}
