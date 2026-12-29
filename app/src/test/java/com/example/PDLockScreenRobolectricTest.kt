package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.depth.BitmapProcessor
import com.example.data.depth.SaliencySegmenter
import com.example.data.model.AuthVerificationResult
import com.example.data.model.UnlockMethod
import com.example.data.security.AuthCredentialVault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
