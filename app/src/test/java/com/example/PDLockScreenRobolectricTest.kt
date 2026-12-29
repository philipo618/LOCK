package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.example.data.depth.BitmapProcessor
import com.example.data.depth.DepthSegmentationEngine
import com.example.data.depth.SaliencySegmenter
import com.example.data.model.AuthVerificationResult
import com.example.data.model.IntegrationHealth
import com.example.data.model.IntegrationStatusSnapshot
import com.example.data.model.UnlockMethod
import com.example.data.model.WallpaperItem
import com.example.data.preferences.LockScreenPreferencesRepository
import com.example.data.security.AuthCredentialVault
import com.example.data.wallpaper.WallpaperRepository
import com.example.ui.components.renderCroppedPortraitBitmap
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PDLockScreenRobolectricTest {

    @Test
    fun appNameMatchesPDLockScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("PD Lock Screen", context.getString(R.string.app_name))
    }

    @Test
    fun pinCredentialVaultHashesAndEnforcesLockout() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = AuthCredentialVault(context)
        vault.clearAll()

        assertFalse(vault.isConfigured(UnlockMethod.PIN))
        assertTrue(vault.saveCredential(UnlockMethod.PIN, "2580".toCharArray()))
        assertTrue(vault.isConfigured(UnlockMethod.PIN))

        // Correct PIN succeeds
        assertEquals(
            AuthVerificationResult.Success,
            vault.verifyCredential(UnlockMethod.PIN, "2580".toCharArray())
        )

        // Wrong PIN decrements remaining attempts and locks out on 5th failure
        repeat(4) { attempt ->
            val res = vault.verifyCredential(UnlockMethod.PIN, "1111".toCharArray())
            assertTrue(res is AuthVerificationResult.Failed)
            assertEquals(4 - attempt, (res as AuthVerificationResult.Failed).remainingAttempts)
        }
        val fifth = vault.verifyCredential(UnlockMethod.PIN, "1111".toCharArray())
        assertTrue(fifth is AuthVerificationResult.LockedOut)
        vault.clearAll()
    }

    @Test
    fun patternCredentialRoundTripWorks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = AuthCredentialVault(context)
        vault.clearAll()
        assertTrue(vault.saveCredential(UnlockMethod.PATTERN, "03678".toCharArray()))
        assertEquals(
            AuthVerificationResult.Success,
            vault.verifyCredential(UnlockMethod.PATTERN, "03678".toCharArray())
        )
        assertTrue(vault.verifyCredential(UnlockMethod.PATTERN, "01258".toCharArray()) is AuthVerificationResult.Failed)
        vault.clearAll()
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
        // Draw bright magenta subject circle in center/lower-middle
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
        val skyAlpha = mask[10 * 120 + 60]
        val subjectAlpha = mask[125 * 120 + 60]
        assertTrue("Expected top sky mask low ($skyAlpha)", skyAlpha < 0.25f)
        assertTrue("Expected center subject mask high ($subjectAlpha)", subjectAlpha > 0.65f)
    }

    @Test
    fun inSampleSizeRespectsMaxDimension() {
        assertEquals(1, BitmapProcessor.calculateInSampleSize(1080, 1920, 1920))
        assertEquals(2, BitmapProcessor.calculateInSampleSize(2160, 4000, 1080))
        assertEquals(4, BitmapProcessor.calculateInSampleSize(4000, 8000, 1080))
    }

    @Test
    fun integrationStatusHealthTransitionsAccurately() {
        val disabled = IntegrationStatusSnapshot(
            userEnabled = false,
            isServiceActuallyRunning = true,
            areNotificationsAllowed = false,
            canUseFullScreenIntent = false,
        )
        assertEquals(IntegrationHealth.DISABLED, disabled.health)

        val needsNotif = IntegrationStatusSnapshot(
            userEnabled = true,
            isServiceActuallyRunning = true,
            areNotificationsAllowed = false,
            canUseFullScreenIntent = true,
        )
        assertEquals(IntegrationHealth.NEEDS_SETUP, needsNotif.health)

        val needsFsi = IntegrationStatusSnapshot(
            userEnabled = true,
            isServiceActuallyRunning = true,
            areNotificationsAllowed = true,
            canUseFullScreenIntent = false,
        )
        assertEquals(IntegrationHealth.NEEDS_SETUP, needsFsi.health)

        val running = IntegrationStatusSnapshot(
            userEnabled = true,
            isServiceActuallyRunning = true,
            areNotificationsAllowed = true,
            canUseFullScreenIntent = true,
        )
        assertEquals(IntegrationHealth.ENABLED_RUNNING, running.health)

        val stopped = IntegrationStatusSnapshot(
            userEnabled = true,
            isServiceActuallyRunning = false,
            areNotificationsAllowed = true,
            canUseFullScreenIntent = true,
        )
        assertEquals(IntegrationHealth.ENABLED_STOPPED, stopped.health)
    }

    @Test
    fun composeForegroundCutoutSuppressesLowAlphaAndDecontaminatesEdges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = DepthSegmentationEngine(
            context,
            WallpaperRepository(context, LockScreenPreferencesRepository(context)),
        )

        val w = 5
        val h = 5
        val src = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        // Bright white sky background fringe
        src.eraseColor(Color.rgb(255, 255, 255))
        // Solid red subject pixel at center (2, 2)
        src.setPixel(2, 2, Color.rgb(200, 20, 40))

        val mask = FloatArray(w * h) { 0.04f } // below 6% threshold -> suppressed to alpha 0
        mask[2 * w + 2] = 1.0f // solid subject neighbor
        mask[2 * w + 1] = 0.40f // translucent fringe pixel next to solid red subject

        val dehalo = engine.composeForegroundCutout(src, mask, decontaminateEdges = true)
        val raw = engine.composeForegroundCutout(src, mask, decontaminateEdges = false)

        // Pixel below 6% alpha must become fully transparent
        assertEquals(0, Color.alpha(dehalo.getPixel(0, 0)))

        // Without de-halo, edge pixel keeps original white RGB
        val rawEdge = raw.getPixel(1, 2)
        assertEquals(255, Color.green(rawEdge))
        assertEquals(255, Color.blue(rawEdge))

        // With de-halo, edge pixel pulls away from white sky toward solid red neighbor
        val cleanEdge = dehalo.getPixel(1, 2)
        assertTrue("Expected edge green channel lowered (<255), got ${Color.green(cleanEdge)}", Color.green(cleanEdge) < 255)
        assertTrue("Expected edge blue channel lowered (<255), got ${Color.blue(cleanEdge)}", Color.blue(cleanEdge) < 255)
        assertTrue("Expected edge red > green after decontamination", Color.red(cleanEdge) > Color.green(cleanEdge))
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
    fun wallpaperItemSerializationRoundTripPreservesMetadata() {
        val original = WallpaperItem(
            id = "user_test_1",
            title = "Portrait Test",
            subtitle = "Gallery import",
            isBundled = false,
            drawableName = null,
            localFilePath = "/data/user/0/com.example/files/wallpapers/user_test_1.jpg",
            sourceUriString = "content://com.android.providers.media.documents/document/image%3A42",
            widthPx = 900,
            heightPx = 1800,
        )
        val json = Json.encodeToString(original)
        val decoded = Json.decodeFromString<WallpaperItem>(json)
        assertEquals(original, decoded)
    }
}
