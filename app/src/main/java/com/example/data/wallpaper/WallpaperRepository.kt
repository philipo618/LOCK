package com.example.data.wallpaper

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.depth.BitmapProcessor
import com.example.data.model.SegmentationMode
import com.example.data.model.WallpaperItem
import com.example.data.preferences.LockScreenPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class WallpaperRepository(
    private val context: Context,
    private val preferencesRepository: LockScreenPreferencesRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val userWallpapersDir = File(context.filesDir, "wallpapers").apply { mkdirs() }

    val curatedWallpapers: List<WallpaperItem> = listOf(
        WallpaperItem(
            id = "builtin_woman",
            title = "Studio Portrait",
            subtitle = "Braided portrait · Soft bokeh sky",
            isBundled = true,
            drawableName = "img_portrait_woman",
            recommendedMode = SegmentationMode.PORTRAIT_ML.name,
            defaultClockYOffset = -0.02f,
            defaultSubjectScale = 1.0f,
            defaultClockSizeSp = 116f,
        ),
        WallpaperItem(
            id = "builtin_man",
            title = "Blue Sky Editorial",
            subtitle = "Navy hoodie · Vivid sky contrast",
            isBundled = true,
            drawableName = "img_portrait_man",
            recommendedMode = SegmentationMode.PORTRAIT_ML.name,
            defaultClockYOffset = 0.04f,
            defaultSubjectScale = 1.04f,
            defaultClockSizeSp = 118f,
        ),
        WallpaperItem(
            id = "builtin_flower",
            title = "Camellia Macro",
            subtitle = "Object depth · Deep navy bokeh",
            isBundled = true,
            drawableName = "img_camellia_flower",
            recommendedMode = SegmentationMode.OBJECT_SALIENCY.name,
            defaultClockYOffset = 0.0f,
            defaultSubjectScale = 1.0f,
            defaultClockSizeSp = 114f,
        ),
        WallpaperItem(
            id = "builtin_bonsai",
            title = "Twilight Bonsai",
            subtitle = "Silhouette depth · Sunset reflection",
            isBundled = true,
            drawableName = "img_sunset_bonsai",
            recommendedMode = SegmentationMode.OBJECT_SALIENCY.name,
            defaultClockYOffset = 0.01f,
            defaultSubjectScale = 1.0f,
            defaultClockSizeSp = 114f,
        ),
    )

    val allWallpapersFlow: Flow<List<WallpaperItem>> =
        preferencesRepository.customWallpapersJsonFlow.map { raw ->
            curatedWallpapers + decodeCustomList(raw)
        }

    fun resolveDrawableResId(drawableName: String?): Int? {
        return when (drawableName) {
            "img_portrait_woman" -> R.drawable.img_portrait_woman
            "img_portrait_man" -> R.drawable.img_portrait_man
            "img_camellia_flower" -> R.drawable.img_camellia_flower
            "img_sunset_bonsai" -> R.drawable.img_sunset_bonsai
            else -> null
        }
    }

    fun takePersistableReadPermission(uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Document provider may not support persistable grants; internal local copy guarantees persistence.
        } catch (_: Exception) {
            // Graceful fallback
        }
    }

    suspend fun loadPreviewBitmapFromUri(uri: Uri, maxDimPx: Int = 1440): android.graphics.Bitmap? =
        withContext(Dispatchers.IO) {
            val tempFile = File(context.cacheDir, "import_preview_tmp.jpg")
            if (!BitmapProcessor.copyUriToInternalFile(context, uri, tempFile)) return@withContext null
            val bm = BitmapProcessor.decodeSampledFile(tempFile, maxDimPx)
            tempFile.delete()
            bm
        }

    suspend fun saveCroppedUserWallpaper(
        sourceUri: Uri?,
        croppedBitmap: android.graphics.Bitmap,
        label: String = "My Photo",
        replaceWallpaperId: String? = null,
    ): WallpaperItem? = withContext(Dispatchers.IO) {
        val id = if (replaceWallpaperId != null && !replaceWallpaperId.startsWith("builtin_")) {
            replaceWallpaperId
        } else {
            "user_${UUID.randomUUID().toString().take(8)}"
        }
        val destFile = File(userWallpapersDir, "$id.jpg")
        val tempFile = File(userWallpapersDir, "$id.jpg.tmp")
        val saved = try {
            tempFile.outputStream().use { fos ->
                croppedBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, fos)
            }
            if (destFile.exists()) destFile.delete()
            tempFile.renameTo(destFile)
        } catch (_: Exception) {
            if (tempFile.exists()) tempFile.delete()
            false
        }
        if (!saved) return@withContext null

        val item = WallpaperItem(
            id = id,
            title = label,
            subtitle = "${croppedBitmap.width}×${croppedBitmap.height} · Local photo",
            isBundled = false,
            localFilePath = destFile.absolutePath,
            sourceUriString = sourceUri?.toString(),
            widthPx = croppedBitmap.width,
            heightPx = croppedBitmap.height,
            recommendedMode = SegmentationMode.AUTO.name,
        )

        val existing = decodeCustomList(preferencesRepository.customWallpapersJsonFlow.first())
        val updated = if (replaceWallpaperId != null && existing.any { it.id == replaceWallpaperId }) {
            existing.map { if (it.id == replaceWallpaperId) item else it }
        } else {
            listOf(item) + existing
        }
        preferencesRepository.saveCustomWallpapersJson(json.encodeToString(updated))
        item
    }

    suspend fun importUserWallpaper(uri: Uri, label: String = "My Photo"): WallpaperItem? =
        withContext(Dispatchers.IO) {
            takePersistableReadPermission(uri)
            val id = "user_${UUID.randomUUID().toString().take(8)}"
            val destFile = File(userWallpapersDir, "$id.jpg")
            val copied = BitmapProcessor.copyUriToInternalFile(context, uri, destFile)
            if (!copied) return@withContext null

            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(destFile.absolutePath, bounds)

            val item = WallpaperItem(
                id = id,
                title = label,
                subtitle = if (bounds.outWidth > 0) {
                    "${bounds.outWidth}×${bounds.outHeight} · Local photo"
                } else {
                    "Imported from Gallery"
                },
                isBundled = false,
                localFilePath = destFile.absolutePath,
                sourceUriString = uri.toString(),
                widthPx = bounds.outWidth.coerceAtLeast(0),
                heightPx = bounds.outHeight.coerceAtLeast(0),
                recommendedMode = SegmentationMode.AUTO.name,
            )
            val existing = decodeCustomList(preferencesRepository.customWallpapersJsonFlow.first())
            val updated = listOf(item) + existing
            preferencesRepository.saveCustomWallpapersJson(json.encodeToString(updated))
            item
        }

    suspend fun deleteUserWallpaper(id: String) = withContext(Dispatchers.IO) {
        val existing = decodeCustomList(preferencesRepository.customWallpapersJsonFlow.first())
        val target = existing.find { it.id == id }
        if (target?.localFilePath != null) {
            File(target.localFilePath).delete()
        }
        // Release persistable URI permission if no other item references it
        val uriStr = target?.sourceUriString
        val remaining = existing.filterNot { it.id == id }
        if (uriStr != null && remaining.none { it.sourceUriString == uriStr }) {
            try {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(uriStr),
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
        }
        preferencesRepository.saveCustomWallpapersJson(json.encodeToString(remaining))
    }

    private fun decodeCustomList(raw: String): List<WallpaperItem> {
        return runCatching {
            json.decodeFromString<List<WallpaperItem>>(raw)
                .filter { item ->
                    item.localFilePath != null && File(item.localFilePath).exists()
                }
        }.getOrDefault(emptyList())
    }
}
