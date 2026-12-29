package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavySurface
import com.example.ui.theme.PdCrimson
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateTextMuted

/**
 * Interactive manual brush editor letting users refine imperfect depth masks directly on device.
 * - Restore mode copies original wallpaper pixels back into the foreground mask.
 * - Erase mode clears unwanted background pixels out of the foreground mask.
 */
@Composable
fun MaskTouchUpDialog(
    baseBitmap: Bitmap,
    initialForegroundBitmap: Bitmap?,
    onSave: (Bitmap) -> Unit,
    onResetToAuto: () -> Unit,
    onDismiss: () -> Unit,
) {
    val editableBitmap = remember(baseBitmap, initialForegroundBitmap) {
        if (initialForegroundBitmap != null &&
            initialForegroundBitmap.width == baseBitmap.width &&
            initialForegroundBitmap.height == baseBitmap.height
        ) {
            initialForegroundBitmap.copy(Bitmap.Config.ARGB_8888, true)
        } else {
            val fresh = Bitmap.createBitmap(baseBitmap.width, baseBitmap.height, Bitmap.Config.ARGB_8888)
            if (initialForegroundBitmap != null) {
                val c = Canvas(fresh)
                val dest = android.graphics.Rect(0, 0, baseBitmap.width, baseBitmap.height)
                c.drawBitmap(initialForegroundBitmap, null, dest, null)
            }
            fresh
        }
    }

    var strokeRevision by remember { mutableIntStateOf(0) }
    var eraseMode by remember { mutableStateOf(false) }
    var brushRadiusNorm by remember { mutableFloatStateOf(0.065f) } // fraction of image width

    val applyBrush: (Offset, Float, Float) -> Unit = { pos, viewW, viewH ->
        if (viewW > 0f && viewH > 0f) {
            val bmX = (pos.x / viewW).coerceIn(0f, 1f) * editableBitmap.width
            val bmY = (pos.y / viewH).coerceIn(0f, 1f) * editableBitmap.height
            val radiusPx = (brushRadiusNorm * editableBitmap.width).coerceAtLeast(8f)

            val canvas = Canvas(editableBitmap)
            if (eraseMode) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                }
                canvas.drawCircle(bmX, bmY, radiusPx, paint)
            } else {
                // Restore circular patch directly from baseBitmap
                val patchSize = (radiusPx * 2f).toInt().coerceAtLeast(4)
                val patch = Bitmap.createBitmap(patchSize, patchSize, Bitmap.Config.ARGB_8888)
                val pCanvas = Canvas(patch)
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                pCanvas.drawCircle(radiusPx, radiusPx, radiusPx, maskPaint)
                maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                val srcRect = android.graphics.Rect(
                    (bmX - radiusPx).toInt(),
                    (bmY - radiusPx).toInt(),
                    (bmX + radiusPx).toInt(),
                    (bmY + radiusPx).toInt(),
                )
                val dstRect = android.graphics.Rect(0, 0, patchSize, patchSize)
                pCanvas.drawBitmap(baseBitmap, srcRect, dstRect, maskPaint)
                canvas.drawBitmap(patch, bmX - radiusPx, bmY - radiusPx, null)
                patch.recycle()
            }
            strokeRevision++
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NavyDeep,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .border(1.dp, NavyOutline, RoundedCornerShape(24.dp)),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Refine Depth Mask",
                            style = MaterialTheme.typography.headlineSmall,
                            color = PureWhite,
                        )
                        Text(
                            text = "Paint to restore or erase subject edges",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextMuted,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close editor", tint = PureWhite)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Interactive Canvas matching base wallpaper aspect ratio
                val aspect = (baseBitmap.width.toFloat() / baseBitmap.height.toFloat()).coerceIn(0.45f, 1.0f)
                val displayFg = remember(strokeRevision) { editableBitmap.asImageBitmap() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF030710)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(aspect)
                            .fillMaxSize()
                            .pointerInput(eraseMode, brushRadiusNorm) {
                                detectTapGestures { offset ->
                                    applyBrush(offset, size.width.toFloat(), size.height.toFloat())
                                }
                            }
                            .pointerInput(eraseMode, brushRadiusNorm) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    applyBrush(change.position, size.width.toFloat(), size.height.toFloat())
                                }
                            }
                    ) {
                        // Dimmed original photo behind mask
                        Image(
                            bitmap = baseBitmap.asImageBitmap(),
                            contentDescription = "Original wallpaper reference",
                            contentScale = ContentScale.FillBounds,
                            alpha = 0.28f,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Highlighted crimson/blue tint behind foreground mask to clearly reveal edges
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(color = Color(0xFF0C182D).copy(alpha = 0.35f))
                        }
                        // Live editable foreground cutout
                        Image(
                            bitmap = displayFg,
                            contentDescription = "Editable foreground mask",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilterChip(
                        selected = !eraseMode,
                        onClick = { eraseMode = false },
                        label = { Text("Restore Subject") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Healing, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.weight(1f).testTag("mask_restore_chip"),
                    )
                    FilterChip(
                        selected = eraseMode,
                        onClick = { eraseMode = true },
                        label = { Text("Erase BG") },
                        leadingIcon = {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.weight(1f).testTag("mask_erase_chip"),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Brush Size",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateTextMuted,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Slider(
                        value = brushRadiusNorm,
                        onValueChange = { brushRadiusNorm = it },
                        valueRange = 0.025f..0.14f,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = onResetToAuto,
                        modifier = Modifier.weight(1f).testTag("mask_reset_button"),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Auto Reset")
                    }
                    Button(
                        onClick = { onSave(editableBitmap) },
                        modifier = Modifier.weight(1f).testTag("mask_save_button"),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Mask", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
