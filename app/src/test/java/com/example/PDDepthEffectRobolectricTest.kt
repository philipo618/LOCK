package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.example.data.depth.BitmapProcessor
import com.example.data.depth.DepthSegmentationEngine
import com.example.data.depth.SaliencySegmenter
import com.example.data.model.AspectRatioPreset
import com.example.data.model.ClockColorMode
import com.example.data.model.ClockFontFamily
import com.example.data.model.DepthConfig
import com.example.data.model.DepthProject
import com.example.data.model.SceneEffectMode
import com.example.data.model.WallpaperItem
import com.example.data.model.WeatherSnapshot
import com.example.data.preferences.DepthPreferencesRepository
import com.example.data.wallpaper.WallpaperRepository
import com.example.data.weather.WeatherRepository
import com.example.ui.components.renderCroppedPortraitBitmap
import com.example.wallpaper.DepthCompositionEngine
import com.example.wallpaper.WallpaperExporter
import com.example.wallpaper.WallpaperHelper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import java.util.Date
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PDDepthEffectRobolectricTest {

    @Test
    fun appNameMatchesPDDepthEffect() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("PD Depth Effect", context.getString(R.string.app_name))
    }

    @Test
    fun clockContrastDetectsBrightAndDarkBackdrops() {
        val bright = Bitmap.createBitmap(120, 200, Bitmap.Config.ARGB_8888)
        bright.eraseColor(Color.rgb(240, 244, 250))
        assertTrue(BitmapProcessor.shouldUseDarkClockText(bright))

        val dark = Bitmap.createBitmap(120, 200, Bitmap.Config.ARGB_8888)
        dark.eraseColor(Color.rgb(12, 24, 48))
        assertFalse(BitmapProcessor.shouldUseDarkClockText(dark))
    }

    @Test
    fun saliencySegmenterIsolatesCenteredSubjectAgainstNavyBackdrop() {
        val bm = Bitmap.createBitmap(120, 200, Bitmap.Config.ARGB_8888)
        bm.eraseColor(Color.rgb(10, 22, 46))
        for (y in 80..170) {
            for (x in 30..90) {
                val dx = x - 60
                val dy = y - 125
                if (dx * dx + dy * dy <= 28 * 28) {
                    bm.setPixel(x, y, Color.rgb(235, 65, 130))
                }
            }
        }
        val mask = SaliencySegmenter.extractConfidenceMask(bm)
        assertTrue(mask[10 * 120 + 60] < 0.25f)
        assertTrue(mask[125 * 120 + 60] > 0.65f)
    }

    @Test
    fun inSampleSizeRespectsMaxDimension() {
        assertEquals(1, BitmapProcessor.calculateInSampleSize(1080, 1920, 1920))
        assertEquals(2, BitmapProcessor.calculateInSampleSize(2160, 4000, 1080))
        assertEquals(4, BitmapProcessor.calculateInSampleSize(4000, 8000, 1080))
    }

    @Test
    fun composeForegroundCutoutSuppressesLowAlphaAndDecontaminatesEdges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = DepthSegmentationEngine(
            context,
            WallpaperRepository(context, DepthPreferencesRepository(context)),
        )

        val w = 5
        val h = 5
        val src = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(255, 255, 255))
        src.setPixel(2, 2, Color.rgb(200, 20, 40))

        val mask = FloatArray(w * h) { 0.04f }
        mask[2 * w + 2] = 1.0f
        mask[2 * w + 1] = 0.40f

        val dehalo = engine.composeForegroundCutout(src, mask, decontaminateEdges = true)
        val raw = engine.composeForegroundCutout(src, mask, decontaminateEdges = false)

        assertEquals(0, Color.alpha(dehalo.getPixel(0, 0)))
        assertEquals(255, Color.green(raw.getPixel(1, 2)))
        val cleanEdge = dehalo.getPixel(1, 2)
        assertTrue(Color.green(cleanEdge) < 255)
        assertTrue(Color.red(cleanEdge) > Color.green(cleanEdge))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun renderCroppedPortraitBitmapProducesExpectedNineByEighteenOutput() {
        val source = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.rgb(32, 96, 200))

        val cropped = renderCroppedPortraitBitmap(
            source = source,
            scale = 1.2f,
            offset = Offset.Zero,
            viewportW = 450f,
            viewportH = 900f,
        )

        assertEquals(900, cropped.width)
        assertEquals(1800, cropped.height)
        val center = cropped.getPixel(450, 900)
        assertEquals(255, Color.alpha(center))
        assertEquals(32, Color.red(center))
        assertEquals(96, Color.green(center))
        assertEquals(200, Color.blue(center))
    }

    @Test
    fun wallpaperItemAndDepthProjectRoundTripSerialization() {
        val item = WallpaperItem(
            id = "user_test_1",
            title = "Portrait Test",
            subtitle = "Gallery import",
            isBundled = false,
            localFilePath = "/data/user/0/com.example/files/wallpapers/user_test_1.jpg",
            sourceUriString = "content://com.android.providers.media.documents/document/image%3A42",
            widthPx = 900,
            heightPx = 1800,
        )
        assertEquals(item, Json.decodeFromString<WallpaperItem>(Json.encodeToString(item)))

        val project = DepthProject(
            id = "proj_1",
            name = "Evening Rose",
            wallpaperId = item.id,
            createdAtEpochMs = 1735500000000L,
            config = DepthConfig(
                clockFont = ClockFontFamily.INTER,
                clockColorMode = ClockColorMode.BLUSH_ROSE,
                sceneEffectMode = SceneEffectMode.DYNAMIC_3D,
                sceneIntensity = 0.85f,
            ),
        )
        assertEquals(project, Json.decodeFromString<DepthProject>(Json.encodeToString(project)))
    }

    @Test
    fun weatherCodesAndStaleDetectionWorkAccurately() {
        assertEquals("Clear", WeatherRepository.mapWmoCodeToLabel(0))
        assertEquals("Partly Cloudy", WeatherRepository.mapWmoCodeToLabel(2))
        assertEquals("Rain", WeatherRepository.mapWmoCodeToLabel(63))
        assertEquals("Thunderstorm", WeatherRepository.mapWmoCodeToLabel(95))

        val fresh = WeatherSnapshot("Dar es Salaam", 29.0, 1, "Mostly Clear", updatedAtEpochMs = 10_000_000L)
        assertFalse(fresh.isStale(nowMs = 10_000_000L + 30 * 60 * 1000L))
        assertTrue(fresh.isStale(nowMs = 10_000_000L + 120 * 60 * 1000L))
    }

    @Test
    fun exporterClockColorAndColorMatrixAdjustmentsWork() {
        assertEquals(
            Color.rgb(255, 220, 232),
            WallpaperExporter.resolveClockColor(DepthConfig(clockColorMode = ClockColorMode.BLUSH_ROSE), autoClockDark = false)
        )
        assertEquals(
            Color.rgb(11, 22, 44),
            WallpaperExporter.resolveClockColor(DepthConfig(clockColorMode = ClockColorMode.AUTO_CONTRAST), autoClockDark = true)
        )
        assertEquals(
            Color.WHITE,
            WallpaperExporter.resolveClockColor(DepthConfig(clockColorMode = ClockColorMode.AUTO_CONTRAST), autoClockDark = false)
        )

        val neutral = WallpaperExporter.buildAdjustmentColorMatrix(0f, 1f, 1f, 0f).array
        val warm = WallpaperExporter.buildAdjustmentColorMatrix(0.1f, 1.2f, 1.1f, 0.5f).array
        assertNotEquals(neutral[0], warm[0], 0.001f)
        assertNotEquals(neutral[4], warm[4], 0.001f)
    }

    @Test
    fun wallpaperCapabilitiesInspectSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val caps = WallpaperHelper.inspectCapabilities(context)
        assertTrue(caps.supportsSeparateLockScreen) // Robolectric runs SDK 36 (>= 24)
    }

    @Test
    fun thirteenBundledFontsAreConfigured() {
        assertEquals(13, ClockFontFamily.entries.size)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun previewAndExportProduceIdenticalNormalizedClockBounds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cfg = DepthConfig(
            clockOffsetX = 0.05f,
            clockOffsetY = 0.08f,
            clockSizeSp = 112f,
            clockHeightScale = 1.15f,
            bgScale = 1.1f,
            subjectScale = 1.05f,
            showDate = true,
        )
        val fixedDate = Date(1767013200000L) // Fixed timestamp so text matches identically
        val bg = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.DKGRAY) }
        val fg = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888)

        val previewBm = Bitmap.createBitmap(360, 780, Bitmap.Config.ARGB_8888)
        val previewMetrics = DepthCompositionEngine.renderFullComposition(
            canvas = Canvas(previewBm),
            frameW = 360f,
            frameH = 780f,
            context = context,
            config = cfg,
            backgroundBitmap = bg,
            foregroundBitmap = fg,
            autoClockDark = false,
            weather = null,
            nowDate = fixedDate,
        )

        val exportBm = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888)
        val exportMetrics = DepthCompositionEngine.renderFullComposition(
            canvas = Canvas(exportBm),
            frameW = 1080f,
            frameH = 2340f,
            context = context,
            config = cfg,
            backgroundBitmap = bg,
            foregroundBitmap = fg,
            autoClockDark = false,
            weather = null,
            nowDate = fixedDate,
        )

        assertEquals(previewMetrics.clockBounds.left / 360f, exportMetrics.clockBounds.left / 1080f, 0.01f)
        assertEquals(previewMetrics.clockBounds.top / 780f, exportMetrics.clockBounds.top / 2340f, 0.01f)
        assertEquals(previewMetrics.clockBounds.right / 360f, exportMetrics.clockBounds.right / 1080f, 0.01f)
        assertEquals(previewMetrics.clockBounds.bottom / 780f, exportMetrics.clockBounds.bottom / 2340f, 0.01f)
    }

    @Test
    fun buildLayerMatrixUsesUniformScaleWithoutStretching() {
        val portraitM = DepthCompositionEngine.buildLayerMatrix(
            bitmapW = 1000, bitmapH = 2000,
            frameW = 360f, frameH = 780f,
            scale = 1.2f, offsetXFrac = 0.05f, offsetYFrac = -0.04f, rotationDeg = 0f,
        )
        val pv = FloatArray(9)
        portraitM.getValues(pv)
        assertEquals(pv[Matrix.MSCALE_X], pv[Matrix.MSCALE_Y], 0.0001f)

        val landscapeM = DepthCompositionEngine.buildLayerMatrix(
            bitmapW = 2400, bitmapH = 1200,
            frameW = 360f, frameH = 780f,
            scale = 1.0f, offsetXFrac = 0f, offsetYFrac = 0f, rotationDeg = 0f,
        )
        val lv = FloatArray(9)
        landscapeM.getValues(lv)
        assertEquals(lv[Matrix.MSCALE_X], lv[Matrix.MSCALE_Y], 0.0001f)
    }

    @Test
    fun resolveTargetMetricsHandlesTallAndPortraitPresets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tall = DepthCompositionEngine.resolveTargetMetrics(context, AspectRatioPreset.TALL_9_195, maxExportHeightPx = 2340)
        assertEquals(9f / 19.5f, tall.aspectRatio, 0.001f)
        assertEquals(1080, tall.widthPx)
        assertEquals(2340, tall.heightPx)

        val wide = DepthCompositionEngine.resolveTargetMetrics(context, AspectRatioPreset.PORTRAIT_3_4, maxExportHeightPx = 2000)
        assertEquals(0.75f, wide.aspectRatio, 0.001f)
        assertEquals(1500, wide.widthPx)
        assertEquals(2000, wide.heightPx)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun backgroundAndForegroundTransformsAreStrictlyIndependent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bg = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888)
        val fg = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888)
        val baseCfg = DepthConfig(bgOffsetX = 0f, bgScale = 1f, subjectOffsetX = 0f, subjectScale = 1f)
        val movedBgCfg = baseCfg.copy(bgOffsetX = 0.2f, bgScale = 1.4f, bgRotationDeg = 12f)

        val m1 = DepthCompositionEngine.renderFullComposition(
            Canvas(Bitmap.createBitmap(360, 780, Bitmap.Config.ARGB_8888)),
            360f, 780f, context, baseCfg, bg, fg, autoClockDark = false, weather = null,
        )
        val m2 = DepthCompositionEngine.renderFullComposition(
            Canvas(Bitmap.createBitmap(360, 780, Bitmap.Config.ARGB_8888)),
            360f, 780f, context, movedBgCfg, bg, fg, autoClockDark = false, weather = null,
        )

        val v1 = FloatArray(9)
        val v2 = FloatArray(9)
        m1.fgMatrix.getValues(v1)
        m2.fgMatrix.getValues(v2)
        for (i in 0 until 9) {
            assertEquals(v1[i], v2[i], 0.0001f)
        }
        m1.bgMatrix.getValues(v1)
        m2.bgMatrix.getValues(v2)
        assertNotEquals(v1[Matrix.MTRANS_X], v2[Matrix.MTRANS_X], 1f)
    }

    @Test
    fun clockOverlapDetectionReportsRealOcclusionAndZeroWhenMissingOrClear() {
        val fg = Bitmap.createBitmap(360, 780, Bitmap.Config.ARGB_8888)
        // Paint opaque subject across bottom half of the clock region (y=160..320)
        for (y in 160..320) {
            for (x in 80..280) {
                fg.setPixel(x, y, Color.argb(255, 220, 40, 80))
            }
        }
        val identity = Matrix()
        val overlappingBounds = RectF(100f, 120f, 260f, 240f)
        val overlap = DepthCompositionEngine.computeClockOverlapPercent(overlappingBounds, identity, fg)
        assertTrue("Expected real overlap > 25%, got $overlap", overlap > 25)

        val clearBounds = RectF(100f, 10f, 260f, 80f)
        assertEquals(0, DepthCompositionEngine.computeClockOverlapPercent(clearBounds, identity, fg))
        assertEquals(0, DepthCompositionEngine.computeClockOverlapPercent(overlappingBounds, identity, null))
    }

    @Test
    fun depthConfigRoundTripsNewTransformFields() {
        val cfg = DepthConfig(
            bgScale = 1.35f,
            bgOffsetX = -0.12f,
            bgOffsetY = 0.08f,
            bgRotationDeg = -15f,
            subjectScale = 1.12f,
            subjectOffsetX = 0.04f,
            subjectOffsetY = -0.06f,
            subjectRotationDeg = 8f,
            targetAspectRatio = AspectRatioPreset.CLASSIC_9_16,
            showSafeAreaGuides = false,
            clockHeightScale = 1.25f,
        )
        assertEquals(cfg, Json.decodeFromString<DepthConfig>(Json.encodeToString(cfg)))
    }

    @Test
    fun redesignConfigFavoritesShortcutsAndFontCategoriesWork() {
        val cfg = DepthConfig(
            showLockScreenShortcuts = false,
            favoriteWallpaperIds = setOf("builtin_woman", "builtin_flower"),
            themePalette = com.example.data.model.AppThemePalette.RED,
        )
        val decoded = Json.decodeFromString<DepthConfig>(Json.encodeToString(cfg))
        assertEquals(cfg, decoded)
        assertFalse(decoded.showLockScreenShortcuts)
        assertTrue("builtin_woman" in decoded.favoriteWallpaperIds)

        val modern = ClockFontFamily.entries.filter { it.category == com.example.data.model.FontCategory.MODERN }
        val classic = ClockFontFamily.entries.filter { it.category == com.example.data.model.FontCategory.CLASSIC }
        val elegant = ClockFontFamily.entries.filter { it.category == com.example.data.model.FontCategory.ELEGANT }
        assertEquals(13, modern.size + classic.size + elegant.size)
        assertTrue(elegant.isNotEmpty())
        assertTrue(modern.isNotEmpty())
        assertTrue(classic.isNotEmpty())
    }
}
