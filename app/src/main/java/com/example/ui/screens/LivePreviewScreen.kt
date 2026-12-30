package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DepthProcessingState
import com.example.data.model.SceneEffectMode
import com.example.data.model.WallpaperTarget
import com.example.system.rememberParallaxOffset
import com.example.ui.components.DepthSceneCanvas
import com.example.ui.viewmodel.MainUiState

/**
 * Full-screen accurate Live Preview matching the exported wallpaper composition.
 * Lets users toggle whether to bake the clock into the exported wallpaper,
 * save to Gallery, share, or apply via Android WallpaperManager.
 */
@Composable
fun LivePreviewScreen(
    uiState: MainUiState,
    onClose: () -> Unit,
    onApplyWallpaper: (WallpaperTarget, Boolean) -> Unit,
    onSaveToGallery: (Boolean) -> Unit,
    onShare: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    val cfg = uiState.config
    var includeClockInExport by remember { mutableStateOf(true) }
    val parallax by rememberParallaxOffset(
        enabled = cfg.sceneTiltEnabled && cfg.sceneEffectMode != SceneEffectMode.STATIC,
        respectReducedMotion = cfg.respectReducedMotion,
    )
    val autoDark = (uiState.depthState as? DepthProcessingState.Ready)?.autoClockDark
        ?: (uiState.depthState as? DepthProcessingState.Fallback)?.autoClockDark
        ?: false

    BoxWithConstraints(
        modifier = modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val ratio = uiState.targetMetrics.aspectRatio.coerceIn(0.4f, 0.9f)
        val containerRatio = if (maxHeight.value > 0f) maxWidth / maxHeight else ratio
        val previewW = if (containerRatio > ratio) maxHeight * ratio else maxWidth
        val previewH = if (containerRatio > ratio) maxHeight else maxWidth / ratio

        DepthSceneCanvas(
            config = cfg,
            backgroundBitmap = uiState.baseBitmap,
            foregroundBitmap = uiState.foregroundBitmap,
            autoClockDark = autoDark,
            weather = uiState.weather,
            parallaxNormalized = parallax,
            enableAmbientMotion = true,
            showClockOverlay = includeClockInExport,
            showSafeAreaGuides = false,
            statusBarTopFraction = uiState.targetMetrics.statusBarTopFraction,
            bottomSafeFraction = uiState.targetMetrics.bottomSafeFraction,
            modifier = Modifier.size(width = previewW, height = previewH),
        )

        // Top controls
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = includeClockInExport,
                onClick = { includeClockInExport = !includeClockInExport },
                label = {
                    Text(
                        if (includeClockInExport) "Clock included" else "Clean wallpaper",
                        color = Color.White,
                    )
                },
            )
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.50f)) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_live_preview_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = Color.White)
                }
            }
        }

        // Bottom Export & WallpaperManager Sheet
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.86f))))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!uiState.wallpaperCapabilities.supportsSeparateLockScreen) {
                Text(
                    text = "Note: This Android version only supports setting one combined wallpaper.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.80f),
                )
            } else if (!includeClockInExport) {
                Text(
                    text = "Clean mode exports the depth-framed photo without baking a static clock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.80f),
                )
            }

            if (uiState.isExporting) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Rendering high-res wallpaper…", color = Color.White)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onApplyWallpaper(WallpaperTarget.LOCK, includeClockInExport) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("apply_lock_button"),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Lock", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onApplyWallpaper(WallpaperTarget.HOME, includeClockInExport) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("apply_home_button"),
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Home", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onApplyWallpaper(WallpaperTarget.BOTH, includeClockInExport) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("apply_both_button"),
                    ) {
                        Icon(Icons.Rounded.Smartphone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Both", fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onSaveToGallery(includeClockInExport) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_gallery_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save to Gallery", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = { onShare(includeClockInExport) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.75f).height(48.dp).testTag("share_wallpaper_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", color = Color.White)
                    }
                }
            }
        }
    }
}
