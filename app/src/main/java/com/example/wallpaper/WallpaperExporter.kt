package com.example.wallpaper

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.depth.BitmapProcessor
import com.example.data.model.DepthConfig
import com.example.data.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

/**
 * Off-screen high-resolution 3-layer compositor that delegates directly to
 * [DepthCompositionEngine] so exported wallpapers match the live portrait preview
 * pixel-for-pixel across every resolution, font, transform, and aspect ratio.
 */
object WallpaperExporter {

    suspend fun renderCompositeWallpaper(
        context: Context,
        config: DepthConfig,
        backgroundBitmap: Bitmap,
        foregroundBitmap: Bitmap?,
        autoClockDark: Boolean,
        weather: WeatherSnapshot?,
        targetWidthPx: Int,
        targetHeightPx: Int,
        includeClockOverlay: Boolean = true,
        nowDate: Date = Date(),
    ): Bitmap = withContext(Dispatchers.Default) {
        val outW = targetWidthPx.coerceIn(540, 2400)
        val outH = targetHeightPx.coerceIn(960, 3400)
        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        val bgToDraw = if (config.backgroundBlurRadius >= 1f) {
            BitmapProcessor.createFrostedBlurBitmap(backgroundBitmap, config.backgroundBlurRadius)
        } else {
            backgroundBitmap
        }
        try {
            DepthCompositionEngine.renderFullComposition(
                canvas = canvas,
                frameW = outW.toFloat(),
                frameH = outH.toFloat(),
                context = context,
                config = config,
                backgroundBitmap = bgToDraw,
                foregroundBitmap = foregroundBitmap,
                autoClockDark = autoClockDark,
                weather = weather,
                includeClockOverlay = includeClockOverlay,
                nowDate = nowDate,
            )
        } finally {
            if (bgToDraw !== backgroundBitmap) bgToDraw.recycle()
        }

        result
    }

    fun buildAdjustmentColorMatrix(
        brightness: Float,
        contrast: Float,
        saturation: Float,
        temperature: Float,
    ): ColorMatrix = DepthCompositionEngine.buildAdjustmentColorMatrix(
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        temperature = temperature,
    )

    fun resolveClockColor(config: DepthConfig, autoClockDark: Boolean): Int =
        DepthCompositionEngine.resolveClockColor(config, autoClockDark)

    suspend fun saveToGallery(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        jpegQuality: Int,
    ): Uri? = withContext(Dispatchers.IO) {
        val cleanName = displayName.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "pd_depth" }
        val fileName = "${cleanName}_${System.currentTimeMillis()}.jpg"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PD Depth Effect")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext null
            return@withContext try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(80, 100), out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                uri
            } catch (_: Exception) {
                context.contentResolver.delete(uri, null, null)
                null
            }
        } else {
            // API 24-28 fallback without requesting WRITE_EXTERNAL_STORAGE: share via FileProvider cache
            writeTempShareFile(context, bitmap, fileName, jpegQuality)
        }
    }

    suspend fun writeTempShareFile(
        context: Context,
        bitmap: Bitmap,
        fileName: String = "pd_depth_export.jpg",
        jpegQuality: Int = 94,
    ): Uri? = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Clean older temp exports to avoid filling cache
        exportDir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
        val outFile = File(exportDir, fileName)
        return@withContext try {
            outFile.outputStream().use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(80, 100), fos)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Exception) {
            null
        }
    }
}
