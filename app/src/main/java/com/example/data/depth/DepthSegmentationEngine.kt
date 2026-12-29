package com.example.data.depth

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.model.DepthProcessingState
import com.example.data.model.SegmentationMode
import com.example.data.model.WallpaperItem
import com.example.data.wallpaper.WallpaperRepository
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Orchestrates on-device foreground extraction, alpha refinement, feathering,
 * manual touch-up masks, and disk caching optimized for Samsung Galaxy S9+ (API 29).
 */
class DepthSegmentationEngine(
    private val context: Context,
    private val wallpaperRepository: WallpaperRepository,
) {
    private val cacheDir: File = File(context.filesDir, "depth_cache").apply { mkdirs() }
    private val manualOverrideDir: File = File(context.filesDir, "manual_masks").apply { mkdirs() }

    private val segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        Segmentation.getClient(options)
    }

    suspend fun processWallpaper(
        item: WallpaperItem,
        depthEnabled: Boolean,
        mode: SegmentationMode,
        threshold: Float,
        featherPx: Float,
        maxSizePx: Int,
        forceReprocess: Boolean = false,
    ): DepthProcessingState = withContext(Dispatchers.Default) {
        val baseBitmap = loadWallpaperBitmap(item, maxSizePx)
            ?: return@withContext DepthProcessingState.Error("Unable to load wallpaper image.")

        val autoClockDark = BitmapProcessor.shouldUseDarkClockText(baseBitmap)

        if (!depthEnabled) {
            baseBitmap.recycle()
            return@withContext DepthProcessingState.Fallback(
                reason = "Depth Effect is disabled",
                autoClockDark = autoClockDark,
            )
        }

        val manualFile = File(manualOverrideDir, "${item.id}_manual.png")
        val hasManualEdits = manualFile.exists() && manualFile.length() > 0L

        val cacheKey = buildCacheKey(item.id, mode, threshold, featherPx, maxSizePx)
        val cachedMaskFile = File(cacheDir, "$cacheKey.png")
        if (!forceReprocess && hasManualEdits && cachedMaskFile.exists()) {
            baseBitmap.recycle()
            return@withContext DepthProcessingState.Ready(
                wallpaperId = item.id,
                foregroundMaskPath = manualFile.absolutePath,
                engineUsed = "Manual Refined",
                coveragePercent = 0,
                autoClockDark = autoClockDark,
                hasManualEdits = true,
            )
        }
        if (!forceReprocess && cachedMaskFile.exists() && cachedMaskFile.length() > 0L) {
            baseBitmap.recycle()
            return@withContext DepthProcessingState.Ready(
                wallpaperId = item.id,
                foregroundMaskPath = cachedMaskFile.absolutePath,
                engineUsed = mode.label + " (Cached)",
                coveragePercent = 0,
                autoClockDark = autoClockDark,
                hasManualEdits = hasManualEdits,
            )
        }

        try {
            var engineName = "ML Kit Portrait"
            var maskFloats: FloatArray? = null
            var coverage = 0

            val tryMlKit = mode == SegmentationMode.PORTRAIT_ML || mode == SegmentationMode.AUTO
            if (tryMlKit) {
                val mlResult = runMlKitSelfieSegmentation(baseBitmap)
                if (mlResult != null) {
                    val mlCoverage = computeCoveragePercent(mlResult, threshold)
                    if (mlCoverage in 6..90) {
                        maskFloats = mlResult
                        coverage = mlCoverage
                        engineName = "ML Kit Selfie Segmentation"
                    }
                }
            }

            if (maskFloats == null && mode != SegmentationMode.PORTRAIT_ML) {
                val saliency = SaliencySegmenter.extractConfidenceMask(baseBitmap)
                val salCoverage = computeCoveragePercent(saliency, threshold)
                if (salCoverage in 5..88) {
                    maskFloats = saliency
                    coverage = salCoverage
                    engineName = "Smart Subject Saliency"
                }
            }

            if (maskFloats == null) {
                baseBitmap.recycle()
                return@withContext DepthProcessingState.Fallback(
                    reason = "No clear isolated subject detected for Depth Effect.",
                    autoClockDark = autoClockDark,
                )
            }

            val refinedMask = refineAndFeatherMask(
                confidence = maskFloats,
                width = baseBitmap.width,
                height = baseBitmap.height,
                threshold = threshold,
                featherPx = featherPx,
            )

            val foregroundCutout = composeForegroundCutout(baseBitmap, refinedMask)
            writePngAtomically(foregroundCutout, cachedMaskFile)
            foregroundCutout.recycle()
            baseBitmap.recycle()

            if (forceReprocess && manualFile.exists()) {
                manualFile.delete()
            }

            DepthProcessingState.Ready(
                wallpaperId = item.id,
                foregroundMaskPath = cachedMaskFile.absolutePath,
                engineUsed = engineName,
                coveragePercent = coverage,
                autoClockDark = autoClockDark,
                hasManualEdits = false,
            )
        } catch (_: OutOfMemoryError) {
            baseBitmap.recycle()
            DepthProcessingState.Error("Low memory while processing image. Try lowering quality in Settings.")
        } catch (_: Exception) {
            baseBitmap.recycle()
            DepthProcessingState.Fallback(
                reason = "Segmentation could not complete; showing standard lock clock.",
                autoClockDark = autoClockDark,
            )
        }
    }

    suspend fun loadWallpaperBitmap(item: WallpaperItem, maxSizePx: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            if (item.isBundled) {
                val resId = wallpaperRepository.resolveDrawableResId(item.drawableName) ?: return@withContext null
                BitmapProcessor.decodeSampledResource(context, resId, maxSizePx)
            } else {
                val path = item.localFilePath ?: return@withContext null
                BitmapProcessor.decodeSampledFile(File(path), maxSizePx)
            }
        }

    suspend fun saveManualCutout(itemId: String, editedCutout: Bitmap): String? =
        withContext(Dispatchers.IO) {
            val outFile = File(manualOverrideDir, "${itemId}_manual.png")
            if (writePngAtomically(editedCutout, outFile)) outFile.absolutePath else null
        }

    suspend fun clearManualCutout(itemId: String) = withContext(Dispatchers.IO) {
        val file = File(manualOverrideDir, "${itemId}_manual.png")
        if (file.exists()) file.delete()
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        val freed = getCacheSizeBytes()
        cacheDir.listFiles()?.forEach { it.delete() }
        freed
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        val c1 = cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
        val c2 = manualOverrideDir.listFiles()?.sumOf { it.length() } ?: 0L
        c1 + c2
    }

    fun loadForegroundBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun runMlKitSelfieSegmentation(bitmap: Bitmap): FloatArray? {
        return try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            suspendCancellableCoroutine { cont ->
                segmenter.process(inputImage)
                    .addOnSuccessListener { mask ->
                        try {
                            val buf = mask.buffer
                            buf.rewind()
                            val mw = mask.width
                            val mh = mask.height
                            val raw = FloatArray(mw * mh)
                            for (i in raw.indices) {
                                raw[i] = buf.float.coerceIn(0f, 1f)
                            }
                            if (mw == bitmap.width && mh == bitmap.height) {
                                if (cont.isActive) cont.resume(raw)
                            } else {
                                val resized = upsampleFloatMask(raw, mw, mh, bitmap.width, bitmap.height)
                                if (cont.isActive) cont.resume(resized)
                            }
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun upsampleFloatMask(
        src: FloatArray,
        sw: Int,
        sh: Int,
        dw: Int,
        dh: Int,
    ): FloatArray {
        val dst = FloatArray(dw * dh)
        for (y in 0 until dh) {
            val fy = y.toFloat() * (sh - 1) / (dh - 1).coerceAtLeast(1)
            val y0 = fy.toInt().coerceIn(0, sh - 1)
            val y1 = (y0 + 1).coerceAtMost(sh - 1)
            val dy = fy - y0
            for (x in 0 until dw) {
                val fx = x.toFloat() * (sw - 1) / (dw - 1).coerceAtLeast(1)
                val x0 = fx.toInt().coerceIn(0, sw - 1)
                val x1 = (x0 + 1).coerceAtMost(sw - 1)
                val dx = fx - x0
                val v00 = src[y0 * sw + x0]
                val v10 = src[y0 * sw + x1]
                val v01 = src[y1 * sw + x0]
                val v11 = src[y1 * sw + x1]
                val top = v00 + (v10 - v00) * dx
                val bot = v01 + (v11 - v01) * dx
                dst[y * dw + x] = top + (bot - top) * dy
            }
        }
        return dst
    }

    internal fun refineAndFeatherMask(
        confidence: FloatArray,
        width: Int,
        height: Int,
        threshold: Float,
        featherPx: Float,
    ): FloatArray {
        val band = 0.085f
        val low = (threshold - band).coerceIn(0f, 0.95f)
        val high = (threshold + band).coerceIn(low + 0.02f, 1f)
        val range = high - low
        val alpha = FloatArray(confidence.size) { i ->
            val t = ((confidence[i] - low) / range).coerceIn(0f, 1f)
            // Smoothstep for natural transition without harsh jagged stair-stepping
            t * t * (3f - 2f * t)
        }
        val radius = featherPx.roundToInt().coerceIn(0, 6)
        return if (radius > 0) BitmapProcessor.blurAlphaMask(alpha, width, height, radius) else alpha
    }

    internal fun computeCoveragePercent(confidence: FloatArray, threshold: Float): Int {
        if (confidence.isEmpty()) return 0
        var count = 0
        var total = 0
        val step = (confidence.size / 12_000).coerceAtLeast(1)
        var i = 0
        while (i < confidence.size) {
            if (confidence[i] >= threshold) count++
            total++
            i += step
        }
        return if (total > 0) ((count * 100f) / total).roundToInt() else 0
    }

    private fun composeForegroundCutout(source: Bitmap, alphaMask: FloatArray): Bitmap {
        val w = source.width
        val h = source.height
        val srcPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val outPixels = IntArray(w * h)
        for (i in srcPixels.indices) {
            val a = (alphaMask[i].coerceIn(0f, 1f) * 255f).roundToInt()
            if (a == 0) {
                outPixels[i] = 0x00000000
            } else {
                val rgb = srcPixels[i] and 0x00FFFFFF
                outPixels[i] = (a shl 24) or rgb
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            it.setPixels(outPixels, 0, w, 0, 0, w, h)
        }
    }

    private fun writePngAtomically(bitmap: Bitmap, dest: File): Boolean {
        val temp = File(dest.parentFile, "${dest.name}.tmp")
        return try {
            FileOutputStream(temp).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            if (dest.exists()) dest.delete()
            temp.renameTo(dest)
        } catch (_: Exception) {
            if (temp.exists()) temp.delete()
            false
        }
    }

    private fun buildCacheKey(
        wallpaperId: String,
        mode: SegmentationMode,
        threshold: Float,
        featherPx: Float,
        maxSizePx: Int,
    ): String {
        val tInt = (threshold * 100).roundToInt()
        val fInt = (featherPx * 10).roundToInt()
        return "${wallpaperId}_${mode.name}_${tInt}_${fInt}_$maxSizePx"
    }
}
