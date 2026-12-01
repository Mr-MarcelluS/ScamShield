package org.scamshield.app

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.scamshield.core.*
import org.scamshield.data.BundledOcr

class BundledOcrTest {
    @Test fun bundledLatinRecognitionWorksWithoutNetworkPermission() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission("android.permission.INTERNET"))
        val bitmap = Bitmap.createBitmap(1200, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap); canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 72f; typeface = android.graphics.Typeface.DEFAULT }
        canvas.drawText("Please send your OTP", 40f, 140f, paint)
        try {
            val result = withTimeout(30_000) { BundledOcr.recognize(bitmap) }
            assertTrue("Bundled OCR should recognize synthetic Latin text", result is Outcome.Success)
            val text = (result as Outcome.Success).value
            assertTrue(text, text.contains("OTP", ignoreCase = true))
            assertTrue(text, text.contains("send", ignoreCase = true))
        } finally { bitmap.recycle() }
    }
    @Test fun emptyImageOffersManualFallback() = runBlocking {
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        try { assertEquals(Outcome.Error(Failure.EMPTY_INPUT), withTimeout(30_000) { BundledOcr.recognize(bitmap) }) }
        finally { bitmap.recycle() }
    }
}
