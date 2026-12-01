package org.scamshield.data

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import org.scamshield.core.*
import java.util.concurrent.Executor

object BundledOcr {
    const val ENGINE_VERSION = "mlkit-latin-16.0.1"
    /** Derived Latin-script text only. Always require user correction/confirmation before analysis. */
    suspend fun recognize(preview: Bitmap): Outcome<String> = suspendCancellableCoroutine { continuation ->
        if (preview.isRecycled || preview.width.toLong() * preview.height > 4_000_000) {
            continuation.resume(Outcome.Error(Failure.TOO_LARGE)); return@suspendCancellableCoroutine
        }
        // ML Kit requires both dimensions to be at least 32 pixels; offer manual transcription.
        if (preview.width < 32 || preview.height < 32) {
            continuation.resume(Outcome.Error(Failure.EMPTY_INPUT)); return@suspendCancellableCoroutine
        }
        val bitmap = preview.copy(Bitmap.Config.ARGB_8888, false)
        if (bitmap == null) { continuation.resume(Outcome.Error(Failure.INVALID_INPUT)); return@suspendCancellableCoroutine }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        continuation.invokeOnCancellation { recognizer.close() }
        try {
            recognizer.process(InputImage.fromBitmap(bitmap, 0)).addOnCompleteListener(Executor { it.run() }) { task ->
                try {
                    if (continuation.isActive) {
                        val result = if (!task.isSuccessful) Outcome.Error(Failure.IO_FAILURE)
                        else {
                            val text = task.result.text
                            val failure = AnalysisInput(text, source = ContentSource.OCR).failure()
                            if (failure != null) Outcome.Error(failure) else Outcome.Success(text)
                        }
                        continuation.resume(result)
                    }
                } finally { recognizer.close(); bitmap.recycle() }
            }
        } catch (_: RuntimeException) {
            recognizer.close(); bitmap.recycle()
            if (continuation.isActive) continuation.resume(Outcome.Error(Failure.IO_FAILURE))
        }
    }
}
