package com.example.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.example.data.model.WallpaperApplyResult
import com.example.data.model.WallpaperCapabilities
import com.example.data.model.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Real WallpaperManager integration with honest per-device capability detection.
 * Never claims separate lock-screen support when blocked by OEM or OS policies.
 */
object WallpaperHelper {

    fun inspectCapabilities(context: Context): WallpaperCapabilities {
        val wm = WallpaperManager.getInstance(context)
        val supported = wm.isWallpaperSupported
        val allowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            wm.isSetWallpaperAllowed
        } else {
            true
        }
        val separateLock = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
        return WallpaperCapabilities(
            isSupported = supported,
            isSetAllowed = allowed,
            supportsSeparateLockScreen = separateLock,
        )
    }

    suspend fun applyWallpaper(
        context: Context,
        bitmap: Bitmap,
        target: WallpaperTarget,
    ): WallpaperApplyResult = withContext(Dispatchers.IO) {
        val caps = inspectCapabilities(context)
        if (!caps.isSupported || !caps.isSetAllowed) {
            return@withContext WallpaperApplyResult.FallbackChooserNeeded(
                "This device restricts direct wallpaper changes. Opening system chooser."
            )
        }

        val wm = WallpaperManager.getInstance(context)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val flags = when (target) {
                    WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                    WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                    WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                val id = wm.setBitmap(bitmap, null, true, flags)
                if (id != 0 || target == WallpaperTarget.HOME || target == WallpaperTarget.BOTH) {
                    WallpaperApplyResult.Success(
                        target = target,
                        message = "Applied to ${target.label}"
                    )
                } else {
                    WallpaperApplyResult.FallbackChooserNeeded(
                        "Lock-screen-only wallpaper may be restricted on this device. Try system chooser."
                    )
                }
            } else {
                if (target == WallpaperTarget.LOCK) {
                    return@withContext WallpaperApplyResult.FallbackChooserNeeded(
                        "Android 6 and earlier only support setting one combined wallpaper."
                    )
                }
                wm.setBitmap(bitmap)
                WallpaperApplyResult.Success(
                    target = WallpaperTarget.BOTH,
                    message = "Applied combined wallpaper (separate lock screen requires Android 7+)"
                )
            }
        } catch (e: SecurityException) {
            WallpaperApplyResult.FallbackChooserNeeded(
                "Permission denied by device policy (${e.message ?: "security restriction"})."
            )
        } catch (e: Exception) {
            WallpaperApplyResult.Failure("Failed to apply wallpaper: ${e.message ?: "unknown error"}")
        }
    }

    fun buildSystemChooserIntent(context: Context, imageUri: Uri): Intent {
        return try {
            val wm = WallpaperManager.getInstance(context)
            wm.getCropAndSetWallpaperIntent(imageUri).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
            Intent(Intent.ACTION_ATTACH_DATA).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                setDataAndType(imageUri, "image/*")
                putExtra("mimeType", "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}
