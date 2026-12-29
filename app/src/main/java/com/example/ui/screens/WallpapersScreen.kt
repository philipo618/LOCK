package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.WallpaperItem
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavySurface
import com.example.ui.theme.PdCrimson
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateTextMuted
import java.io.File

@Composable
fun WallpapersScreen(
    wallpapers: List<WallpaperItem>,
    selectedWallpaperId: String,
    accentColor: Color,
    onSelectWallpaper: (WallpaperItem) -> Unit,
    onImportPhotoUri: (Uri) -> Unit,
    onDeleteCustomWallpaper: (WallpaperItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Zero-permission Android Photo Picker per Google Play policy
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) onImportPhotoUri(uri)
        }
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column {
                Text(
                    text = "Depth Wallpapers",
                    style = MaterialTheme.typography.headlineLarge,
                    color = PureWhite,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Pick a portrait or clear foreground subject for the best layered clock effect. Processed 100% locally.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextMuted,
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Import card using Photo Picker
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NavyDeep,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.48f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Use Your Own Photo",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite,
                            )
                            Text(
                                text = "Uses Android Photo Picker · No storage permission",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("pick_photo_button"),
                        ) {
                            Text("Choose", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Curated & Imported (${wallpapers.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = SlateTextMuted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        items(wallpapers, key = { it.id }) { wp ->
            WallpaperGalleryCard(
                item = wp,
                isSelected = wp.id == selectedWallpaperId,
                accentColor = accentColor,
                onSelect = { onSelectWallpaper(wp) },
                onDelete = { onDeleteCustomWallpaper(wp) },
            )
        }
    }
}

@Composable
private fun WallpaperGalleryCard(
    item: WallpaperItem,
    isSelected: Boolean,
    accentColor: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val model: Any? = when {
        item.isBundled -> resolveBundledDrawable(item.drawableName)
        item.localFilePath != null -> File(item.localFilePath)
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 14.5f)
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) accentColor else NavyOutline,
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onSelect)
            .testTag("wallpaper_card_${item.id}"),
    ) {
        AsyncImage(
            model = model,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Bottom caption gradient scrim
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        // Depth mode badge
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.48f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (item.isBundled) "Depth" else "Custom",
                    color = PureWhite,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Selected check or delete button
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(NavySurface.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected wallpaper",
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else if (!item.isBundled) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(48.dp),
            ) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete custom wallpaper",
                        tint = PdCrimson,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        ) {
            Text(
                text = item.title,
                color = PureWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                color = PureWhite.copy(alpha = 0.72f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
