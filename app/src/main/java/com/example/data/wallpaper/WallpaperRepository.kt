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

    suspend fun importUserWallpaper(uri: Uri, label: String = "Custom Photo"): WallpaperItem? =
        withContext(Dispatchers.IO) {
            val id = "user_${UUID.randomUUID().toString().take(8)}"
            val destFile = File(userWallpapersDir, "$id.jpg")
            val copied = BitmapProcessor.copyUriToInternalFile(context, uri, destFile)
            if (!copied) return@withContext null

            val item = WallpaperItem(
                id = id,
                title = label,
                subtitle = "Imported from device",
                isBundled = false,
                localFilePath = destFile.absolutePath,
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
        val remaining = existing.filterNot { it.id == id }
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
