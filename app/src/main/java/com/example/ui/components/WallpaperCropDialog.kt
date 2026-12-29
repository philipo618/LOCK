package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateTextMuted
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive pinch-zoom and drag framing dialog before applying a real Gallery photograph.
 * Displays a translucent clock-zone guide so users position head/subject right behind the clock.
 */
@Composable
fun WallpaperCropDialog(
    sourceBitmap: Bitmap,
    initialLabel: String = "My Photo",
    accentColor: Color,
    onConfirmCrop: (croppedBitmap: Bitmap, label: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var label by remember { mutableStateOf(initialLabel) }
    val density = LocalDensity.current
    val imageBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NavyDeep,
            border = BorderStroke(1.dp, NavyOutline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Crop & Frame Photo", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                        Text("Pinch or drag so the subject overlaps the clock", style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel crop", tint = PureWhite)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Interactive 9:18 phone aspect framing viewport (matches Galaxy S9+ OLED aspect!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .aspectRatio(9f / 18f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                            .border(2.dp, accentColor.copy(alpha = 0.72f), RoundedCornerShape(22.dp))
                            .background(Color.Black)
                            .clipToBounds()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                                    val maxOffsetX = size.width * (nextScale - 1f) * 0.5f + size.width * 0.28f
                                    val maxOffsetY = size.height * (nextScale - 1f) * 0.5f + size.height * 0.28f
                                    scale = nextScale
                                    offset = Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                        y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY),
                                    )
                                }
                            }
                    ) {
                        val viewportW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val viewportH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Selected photo crop preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        )

                        // Clock-zone overlap guide (subtle dashed frame)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = with(density) { (viewportH * 0.12f).toDp() })
                                .fillMaxWidth(0.84f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, PureWhite.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.18f))
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = "12:45",
                                color = PureWhite.copy(alpha = 0.65f),
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Place head/subject edge here",
                                color = PureWhite.copy(alpha = 0.72f),
                                fontSize = 9.sp,
                            )
                        }

                        // Expose rendering closure through action button below using latest viewport size
                        Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)) {
                            Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.55f)) {
                                Text(
                                    text = "${(scale * 100).roundToInt()}%",
                                    color = PureWhite,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }

                        // Stash latest ratio inside remember holder cleanly
                        CropViewportHolder.lastWidthPx = viewportW
                        CropViewportHolder.lastHeightPx = viewportH
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(28) },
                    singleLine = true,
                    label = { Text("Wallpaper name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = NavyOutline,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("crop_label_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        border = BorderStroke(1.dp, NavyOutline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset")
                    }
                    Button(
                        onClick = {
                            val cropped = renderCroppedPortraitBitmap(
                                source = sourceBitmap,
                                scale = scale,
                                offset = offset,
                                viewportW = CropViewportHolder.lastWidthPx,
                                viewportH = CropViewportHolder.lastHeightPx,
                            )
                            onConfirmCrop(cropped, label.ifBlank { "My Photo" })
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.4f).testTag("crop_apply_button"),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply & Segment", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private object CropViewportHolder {
    var lastWidthPx: Float = 540f
    var lastHeightPx: Float = 1080f
}

/**
 * Renders exact 9:18 portrait output bitmap matching user pinch-zoom and pan framing.
 * Output capped at 1080x2160 for sharp Samsung Galaxy S9+ clarity with safe memory footprint.
 */
fun renderCroppedPortraitBitmap(
    source: Bitmap,
    scale: Float,
    offset: Offset,
    viewportW: Float,
    viewportH: Float,
    outW: Int = 900,
    outH: Int = 1800,
): Bitmap {
    val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    canvas.drawColor(android.graphics.Color.BLACK)

    val srcW = source.width.toFloat().coerceAtLeast(1f)
    val srcH = source.height.toFloat().coerceAtLeast(1f)
    val baseScale = max(outW / srcW, outH / srcH)
    val totalScale = baseScale * scale.coerceAtLeast(1f)

    val drawW = srcW * totalScale
    val drawH = srcH * totalScale

    val ratioX = outW / viewportW.coerceAtLeast(1f)
    val ratioY = outH / viewportH.coerceAtLeast(1f)

    val left = (outW - drawW) * 0.5f + offset.x * ratioX
    val top = (outH - drawH) * 0.5f + offset.y * ratioY
    val dst = RectF(left, top, left + drawW, top + drawH)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, null, dst, paint)
    return result
}
