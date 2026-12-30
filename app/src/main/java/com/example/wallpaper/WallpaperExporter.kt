package com.example.wallpaper

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.depth.BitmapProcessor
import com.example.data.model.ClockAlign
import com.example.data.model.ClockColorMode
import com.example.data.model.ClockFontFamily
import com.example.data.model.ClockStylePreset
import com.example.data.model.DepthConfig
import com.example.data.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Off-screen high-resolution 3-layer compositor that produces exported wallpapers
 * faithfully matching the live Compose Depth Preview (Layer 1 bg + filters + blur,
 * Layer 2 real bundled TTF clock + date + optional weather, Layer 3 foreground cutout).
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
    ): Bitmap = withContext(Dispatchers.Default) {
        val outW = targetWidthPx.coerceIn(540, 1800)
        val outH = targetHeightPx.coerceIn(960, 3400)
        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.rgb(5, 11, 22))

        // ── Layer 1: Background with blur & color adjustments ──────────────────
        val bgToDraw = if (config.backgroundBlurRadius >= 1f) {
            BitmapProcessor.createFrostedBlurBitmap(backgroundBitmap, config.backgroundBlurRadius)
        } else {
            backgroundBitmap
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            val cm = buildAdjustmentColorMatrix(
                brightness = config.bgBrightness,
                contrast = config.bgContrast,
                saturation = config.bgSaturation,
                temperature = config.bgTemperature,
            )
            colorFilter = ColorMatrixColorFilter(cm)
        }
        drawCenterCrop(canvas, bgToDraw, outW.toFloat(), outH.toFloat(), 1f, 0f, 0f, bgPaint)
        if (bgToDraw !== backgroundBitmap) bgToDraw.recycle()

        // Dimming scrim
        if (config.backgroundDimAlpha > 0.005f) {
            val dimPaint = Paint().apply {
                color = Color.argb((config.backgroundDimAlpha * 255f).roundToInt().coerceIn(0, 220), 0, 0, 0)
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), dimPaint)
        }

        // Top subtle atmospheric vignette for crisp typography contrast
        val isDarkInk = resolveClockColor(config, autoClockDark) == Color.rgb(11, 22, 44)
        val vignettePaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, outH * 0.28f,
                Color.argb(if (isDarkInk) 36 else 78, 0, 0, 0),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH * 0.28f, vignettePaint)

        // ── Layer 2: Clock, Date & Optional Weather (behind subject) ──────────
        if (includeClockOverlay) {
            drawClockLayer(canvas, context, config, autoClockDark, weather, outW.toFloat(), outH.toFloat())
        }

        // ── Layer 3: Extracted foreground subject cutout (in front of clock) ───
        if (config.depthEffectEnabled && foregroundBitmap != null) {
            val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            drawCenterCrop(
                canvas = canvas,
                bitmap = foregroundBitmap,
                outW = outW.toFloat(),
                outH = outH.toFloat(),
                scale = config.subjectScale,
                offsetXFrac = config.subjectOffsetX,
                offsetYFrac = config.subjectOffsetY,
                paint = fgPaint,
            )
        }

        // Optional personal caption chip bottom-left if enabled
        if (config.showCaptionTag && config.captionText.isNotBlank()) {
            drawCaptionChip(canvas, config, outW.toFloat(), outH.toFloat())
        }

        result
    }

    private fun drawClockLayer(
        canvas: Canvas,
        context: Context,
        config: DepthConfig,
        autoClockDark: Boolean,
        weather: WeatherSnapshot?,
        outW: Float,
        outH: Float,
    ) {
        val now = Date()
        val timePattern = when {
            config.use24HourFormat && config.showSeconds -> "HH:mm:ss"
            config.use24HourFormat -> "HH:mm"
            config.showSeconds -> "h:mm:ss"
            else -> "h:mm"
        }
        val hourPattern = if (config.use24HourFormat) "HH" else "hh"
        val timeStr = SimpleDateFormat(timePattern, Locale.getDefault()).format(now)
        val hourStr = SimpleDateFormat(hourPattern, Locale.getDefault()).format(now)
        val minStr = SimpleDateFormat("mm", Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat(config.dateFormat.pattern, Locale.getDefault()).format(now)

        val baseColor = resolveClockColor(config, autoClockDark)
        val isDarkInk = baseColor == Color.rgb(11, 22, 44)
        val alphaInt = (config.clockOpacity * 255f).roundToInt().coerceIn(40, 255)
        val clockColorWithAlpha = Color.argb(
            alphaInt,
            Color.red(baseColor),
            Color.green(baseColor),
            Color.blue(baseColor),
        )
        val shadowColor = if (isDarkInk) Color.argb(65, 255, 255, 255) else Color.argb(95, 0, 0, 0)

        // Match Compose reference scaling (~390dp phone width)
        val scaleFactor = outW / 390f
        val tf = loadBundledTypeface(context, config.clockFont, config.clockWeightValue)

        val textAlign = when (config.clockAlign) {
            ClockAlign.START -> Paint.Align.LEFT
            ClockAlign.CENTER -> Paint.Align.CENTER
            ClockAlign.END -> Paint.Align.RIGHT
        }
        val anchorX = when (config.clockAlign) {
            ClockAlign.START -> outW * 0.08f + outW * config.clockOffsetX
            ClockAlign.CENTER -> outW * 0.5f + outW * config.clockOffsetX
            ClockAlign.END -> outW * 0.92f + outW * config.clockOffsetX
        }
        var cursorY = outH * (0.135f + config.clockOffsetY)

        if (config.showDate) {
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tf
                textSize = 19f * scaleFactor
                color = Color.argb((alphaInt * 0.92f).roundToInt(), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                this.textAlign = textAlign
                setShadowLayer(12f * scaleFactor * 0.35f, 0f, 2f * scaleFactor * 0.5f, shadowColor)
            }
            cursorY += datePaint.textSize
            canvas.drawText(dateStr, anchorX, cursorY, datePaint)
            cursorY += 8f * scaleFactor
        }

        if (config.showWeatherWidget && weather != null && !weather.isError && !weather.temperatureC.isNaN()) {
            val tempText = "${weather.temperatureC.roundToInt()}°C · ${weather.conditionLabel}"
            val wPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tf
                textSize = 15f * scaleFactor
                color = Color.argb((alphaInt * 0.88f).roundToInt(), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                this.textAlign = textAlign
                setShadowLayer(10f * scaleFactor * 0.35f, 0f, 2f * scaleFactor * 0.4f, shadowColor)
            }
            cursorY += wPaint.textSize
            canvas.drawText(tempText, anchorX, cursorY, wPaint)
            cursorY += 10f * scaleFactor
        }

        val clockSizePx = when (config.clockStyle) {
            ClockStylePreset.SPORT_TALL -> config.clockSizeSp * 1.15f * scaleFactor
            ClockStylePreset.EDITORIAL_SERIF -> config.clockSizeSp * 0.92f * scaleFactor
            ClockStylePreset.MINIMAL_GLASS -> config.clockSizeSp * 0.90f * scaleFactor
            else -> config.clockSizeSp * scaleFactor
        }

        val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = when (config.clockStyle) {
                ClockStylePreset.EDITORIAL_SERIF -> loadBundledTypeface(context, ClockFontFamily.PLAYFAIR, 700)
                ClockStylePreset.SPORT_TALL -> loadBundledTypeface(context, ClockFontFamily.BEBAS_NEUE, 400)
                else -> tf
            }
            textSize = clockSizePx
            textScaleX = config.clockWidthScale.coerceIn(0.75f, 1.25f)
            letterSpacing = (config.clockLetterSpacingSp / config.clockSizeSp.coerceAtLeast(1f)).coerceIn(-0.18f, 0.28f)
            color = clockColorWithAlpha
            this.textAlign = textAlign
            setShadowLayer(18f * scaleFactor * 0.35f, 0f, 4f * scaleFactor * 0.35f, shadowColor)
        }

        if (config.clockStyle == ClockStylePreset.STACKED_BOLD) {
            val lineStep = clockSizePx * config.clockLineHeightFactor.coerceIn(0.72f, 1.15f)
            cursorY += clockSizePx * 0.80f
            canvas.drawText(hourStr, anchorX, cursorY, clockPaint)
            cursorY += lineStep
            canvas.drawText(minStr, anchorX, cursorY, clockPaint)
        } else {
            cursorY += clockSizePx * 0.82f
            canvas.drawText(timeStr, anchorX, cursorY, clockPaint)
        }
    }

    private fun drawCaptionChip(canvas: Canvas, config: DepthConfig, outW: Float, outH: Float) {
        val scale = outW / 390f
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 13f * scale
            color = Color.argb(235, 255, 255, 255)
        }
        val tw = textPaint.measureText(config.captionText)
        val padH = 14f * scale
        val padV = 8f * scale
        val left = 24f * scale
        val bottom = outH - 54f * scale
        val rect = RectF(left, bottom - textPaint.textSize - padV * 2, left + tw + padH * 2, bottom)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 0, 0, 0) }
        canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, bgPaint)
        canvas.drawText(config.captionText, left + padH, rect.bottom - padV - 2f * scale, textPaint)
    }

    private fun drawCenterCrop(
        canvas: Canvas,
        bitmap: Bitmap,
        outW: Float,
        outH: Float,
        scale: Float,
        offsetXFrac: Float,
        offsetYFrac: Float,
        paint: Paint,
    ) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val baseScale = max(outW / bw, outH / bh) * scale
        val drawW = bw * baseScale
        val drawH = bh * baseScale
        val left = (outW - drawW) * 0.5f + (outW * offsetXFrac)
        val top = (outH - drawH) * 0.5f + (outH * offsetYFrac)
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)
    }

    fun buildAdjustmentColorMatrix(
        brightness: Float,
        contrast: Float,
        saturation: Float,
        temperature: Float,
    ): ColorMatrix {
        val result = ColorMatrix()
        // Saturation
        val satMatrix = ColorMatrix().apply { setSaturation(saturation.coerceIn(0f, 2f)) }
        result.postConcat(satMatrix)

        // Contrast + Brightness
        val c = contrast.coerceIn(0.5f, 1.8f)
        val translate = (-0.5f * c + 0.5f) * 255f + (brightness.coerceIn(-0.5f, 0.5f) * 255f)
        val cbMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        result.postConcat(cbMatrix)

        // Temperature shift (cool blue vs warm amber)
        val t = temperature.coerceIn(-1f, 1f) * 28f
        val tempMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, t,
                0f, 1f, 0f, 0f, t * 0.2f,
                0f, 0f, 1f, 0f, -t,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        result.postConcat(tempMatrix)
        return result
    }

    fun resolveClockColor(config: DepthConfig, autoClockDark: Boolean): Int = when (config.clockColorMode) {
        ClockColorMode.AUTO_CONTRAST -> if (autoClockDark) Color.rgb(11, 22, 44) else Color.WHITE
        ClockColorMode.WHITE -> Color.WHITE
        ClockColorMode.BLUSH_ROSE -> Color.rgb(255, 220, 232)
        ClockColorMode.ICE_BLUE -> Color.rgb(204, 231, 255)
        ClockColorMode.SOFT_GOLD -> Color.rgb(255, 230, 184)
        ClockColorMode.MINT_FROST -> Color.rgb(204, 245, 232)
        ClockColorMode.ACCENT -> config.themePalette.accentHex.toInt()
        ClockColorMode.OBSIDIAN -> Color.rgb(11, 22, 44)
    }

    private fun loadBundledTypeface(context: Context, family: ClockFontFamily, weight: Int): Typeface {
        val resId = when (family) {
            ClockFontFamily.INTER -> R.font.inter
            ClockFontFamily.MANROPE -> R.font.manrope
            ClockFontFamily.NUNITO -> R.font.nunito
            ClockFontFamily.OUTFIT -> R.font.outfit
            ClockFontFamily.PLUS_JAKARTA -> R.font.plus_jakarta_sans
            ClockFontFamily.DM_SANS -> R.font.dm_sans
            ClockFontFamily.MONTSERRAT -> R.font.montserrat
            ClockFontFamily.POPPINS -> R.font.poppins
            ClockFontFamily.SPACE_GROTESK -> R.font.space_grotesk
            ClockFontFamily.PLAYFAIR -> R.font.playfair_display
            ClockFontFamily.LORA -> R.font.lora
            ClockFontFamily.BEBAS_NEUE -> R.font.bebas_neue
            ClockFontFamily.JETBRAINS_MONO -> R.font.jetbrains_mono
        }
        val base = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, weight.coerceIn(200, 900), false)
        } else {
            Typeface.create(base, if (weight >= 600) Typeface.BOLD else Typeface.NORMAL)
        }
    }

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
