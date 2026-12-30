package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DepthProject
import com.example.data.model.WallpaperItem
import java.io.File

@Composable
fun LibraryScreen(
    wallpapers: List<WallpaperItem>,
    projects: List<DepthProject>,
    selectedWallpaperId: String,
    onSelectWallpaper: (WallpaperItem) -> Unit,
    onImportPhotoUri: (Uri) -> Unit,
    onCreateCameraUri: () -> Uri,
    onCameraCaptured: (Boolean) -> Unit,
    onReCropActive: () -> Unit,
    onDeleteCustomWallpaper: (WallpaperItem) -> Unit,
    onOpenProject: (DepthProject) -> Unit,
    onDuplicateProject: (DepthProject) -> Unit,
    onDeleteProject: (DepthProject) -> Unit,
    onPreviewAndApplyProject: (DepthProject) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) onImportPhotoUri(uri) },
    )
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success -> onCameraCaptured(success) },
    )

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text("My Wallpapers", style = MaterialTheme.typography.headlineLarge, color = cs.onBackground)
                Text(
                    "Import photos, manage saved depth creations, and apply anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Import & Camera Action Row
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { openDocLauncher.launch(arrayOf("image/*")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.2f).height(48.dp).testTag("library_import_button"),
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        val uri = onCreateCameraUri()
                        cameraLauncher.launch(uri)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("library_camera_button"),
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Camera")
                }
                OutlinedButton(
                    onClick = onReCropActive,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(48.dp).testTag("library_crop_button"),
                ) {
                    Icon(Icons.Rounded.Crop, contentDescription = "Crop active photo", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Saved Projects Section
        item {
            Text(
                text = "Saved Creations (${projects.size})",
                style = MaterialTheme.typography.titleMedium,
                color = cs.onBackground,
            )
            if (projects.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceVariant,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(22.dp),
                    ) {
                        Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = cs.primary, modifier = Modifier.size(30.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("No saved projects yet", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        Text(
                            "Style a wallpaper in Create and tap Save to keep editable copies here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(projects, key = { it.id }) { proj ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cs.surfaceVariant,
                            border = BorderStroke(1.dp, cs.outlineVariant),
                            modifier = Modifier.width(168.dp),
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .background(cs.surface)
                                        .clickable { onPreviewAndApplyProject(proj) }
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
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = proj.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${proj.config.clockFont.label} · ${proj.config.sceneEffectMode.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        IconButton(onClick = { onOpenProject(proj) }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit project", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDuplicateProject(proj) }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate project", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteProject(proj) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete project", tint = cs.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Photo & Curated Wallpapers Grid Header
        item {
            Text(
                text = "Photos & Studio Collection",
                style = MaterialTheme.typography.titleMedium,
                color = cs.onBackground,
            )
        }

        // 2-column rows inside LazyColumn
        items(wallpapers.chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { wp ->
                    WallpaperTile(
                        item = wp,
                        selected = wp.id == selectedWallpaperId,
                        onSelect = { onSelectWallpaper(wp) },
                        onDelete = { onDeleteCustomWallpaper(wp) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun WallpaperTile(
    item: WallpaperItem,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant),
        modifier = modifier
            .aspectRatio(0.58f)
            .clickable(onClick = onSelect)
            .testTag("wallpaper_card_${item.id}"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = if (item.isBundled) {
                    when (item.drawableName) {
                        "img_portrait_woman" -> R.drawable.img_portrait_woman
                        "img_portrait_man" -> R.drawable.img_portrait_man
                        "img_camellia_flower" -> R.drawable.img_camellia_flower
                        "img_sunset_bonsai" -> R.drawable.img_sunset_bonsai
                        else -> null
                    }
                } else {
                    item.localFilePath?.let { File(it) }
                },
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            if (selected) {
                Surface(
                    shape = CircleShape,
                    color = cs.primary,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp).size(26.dp),
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = cs.onPrimary,
                        modifier = Modifier.padding(3.dp),
                    )
                }
            }
            if (!item.isBundled) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                ) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove imported photo",
                            tint = Color.White,
                            modifier = Modifier.padding(6.dp).size(18.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.82f))))
                    .padding(10.dp)
            ) {
                Column {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.subtitle,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
