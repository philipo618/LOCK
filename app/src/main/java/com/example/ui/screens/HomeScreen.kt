package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.DepthProcessingState
import com.example.data.model.DepthProject
import com.example.data.model.WallpaperItem
import com.example.ui.components.PhoneDevicePreviewFrame
import com.example.ui.theme.EmeraldStatus
import com.example.ui.viewmodel.MainUiState
import java.io.File

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onOpenCreate: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenLivePreview: () -> Unit,
    onSelectWallpaper: (WallpaperItem) -> Unit,
    onOpenProject: (DepthProject) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val autoDark = when (val ds = uiState.depthState) {
        is DepthProcessingState.Ready -> ds.autoClockDark
        is DepthProcessingState.Fallback -> ds.autoClockDark
        else -> false
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PD Depth Effect",
                        style = MaterialTheme.typography.headlineLarge,
                        color = cs.onBackground,
                    )
                    Text(
                        text = "AI Depth Wallpaper & 3D Scene Studio",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = cs.primary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when (uiState.depthState) {
                                        is DepthProcessingState.Ready -> EmeraldStatus
                                        is DepthProcessingState.Processing -> cs.primary
                                        else -> cs.onSurfaceVariant
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (uiState.depthState) {
                                is DepthProcessingState.Ready -> "Depth Ready"
                                is DepthProcessingState.Processing -> "Analyzing"
                                else -> "Studio"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onBackground,
                        )
                    }
                }
            }
        }

        // Featured Portrait Device Hero Preview
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = cs.surfaceVariant.copy(alpha = 0.50f),
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenLivePreview)
                    .testTag("home_hero_preview"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(14.dp),
                ) {
                    val proc = uiState.depthState as? DepthProcessingState.Processing
                    if (proc != null) {
                        LinearProgressIndicator(
                            progress = { proc.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(50)),
                            color = cs.primary,
                            trackColor = cs.surface,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    PhoneDevicePreviewFrame(
                        targetMetrics = uiState.targetMetrics,
                        config = uiState.config,
                        backgroundBitmap = uiState.baseBitmap,
                        foregroundBitmap = uiState.foregroundBitmap,
                        autoClockDark = autoDark,
                        weather = uiState.weather,
                        enableAmbientMotion = true,
                        showClockOverlay = true,
                        showSafeAreaGuides = false,
                        showCameraCutout = true,
                        modifier = Modifier.height(340.dp),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.activeWallpaper?.title ?: "Featured Depth Wallpaper",
                                style = MaterialTheme.typography.titleMedium,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = when (val ds = uiState.depthState) {
                                is DepthProcessingState.Ready ->
                                    "${ds.engineUsed}${if (ds.processingTimeMs > 0L) " · ${ds.processingTimeMs} ms" else ""} · ${uiState.targetMetrics.label}"
                                is DepthProcessingState.Processing -> ds.stageLabel
                                is DepthProcessingState.Fallback -> "No mask · ${ds.reason}"
                                is DepthProcessingState.Error -> ds.message
                                DepthProcessingState.Idle -> "Tap for full-screen preview & apply"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = CircleShape,
                            color = cs.primary,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "Open full preview",
                                    tint = cs.onPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary CTA Row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onOpenCreate,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("home_create_button"),
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Depth", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onOpenEffects,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, cs.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("home_scene_button"),
                ) {
                    Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scene Effect", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Quick Curated Inspiration Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Quick Styles",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onBackground,
                )
                Text(
                    text = "See all",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.primary,
                    modifier = Modifier
                        .clickable(onClick = onOpenLibrary)
                        .padding(horizontal = 6.dp, vertical = 12.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(uiState.wallpapers.take(6), key = { it.id }) { wp ->
                    val selected = wp.id == uiState.config.selectedWallpaperId
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) cs.primary else cs.outlineVariant,
                        ),
                        modifier = Modifier
                            .width(106.dp)
                            .aspectRatio(0.58f)
                            .clickable { onSelectWallpaper(wp) },
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = if (wp.isBundled) {
                                    when (wp.drawableName) {
                                        "img_portrait_woman" -> com.example.R.drawable.img_portrait_woman
                                        "img_portrait_man" -> com.example.R.drawable.img_portrait_man
                                        "img_camellia_flower" -> com.example.R.drawable.img_camellia_flower
                                        "img_sunset_bonsai" -> com.example.R.drawable.img_sunset_bonsai
                                        else -> null
                                    }
                                } else {
                                    wp.localFilePath?.let { File(it) }
                                },
                                contentDescription = wp.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.75f))))
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = wp.title,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Projects (if any saved)
        if (uiState.projects.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Projects",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onBackground,
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(uiState.projects.take(6), key = { it.id }) { proj ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceVariant,
                            border = BorderStroke(1.dp, cs.outlineVariant),
                            modifier = Modifier
                                .width(120.dp)
                                .clickable { onOpenProject(proj) },
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .background(cs.surface)
                                ) {
                                    if (!proj.thumbnailPath.isNullOrBlank() && File(proj.thumbnailPath).exists()) {
                                        AsyncImage(
                                            model = File(proj.thumbnailPath),
                                            contentDescription = proj.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.Wallpaper,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.align(Alignment.Center),
                                        )
                                    }
                                }
                                Text(
                                    text = proj.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurface,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Feature Highlight Cards
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FeatureInfoCard(
                    icon = Icons.Rounded.CenterFocusStrong,
                    title = "On-Device AI",
                    subtitle = "Private ML Kit + saliency masking",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCreate,
                )
                FeatureInfoCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "13 Pro Fonts",
                    subtitle = "Layered depth typography",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCreate,
                )
            }
        }
    }
}

@Composable
private fun FeatureInfoCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceVariant,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}
