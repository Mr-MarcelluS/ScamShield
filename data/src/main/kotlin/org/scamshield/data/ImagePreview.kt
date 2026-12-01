package org.scamshield.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.IOException
import org.scamshield.core.Failure
import org.scamshield.core.Outcome

object ImagePreview {
    fun decode(image: ValidatedImage): Outcome<Bitmap> {
        val bytes = image.copyBytes()
        return try {
            val options = BitmapFactory.Options().apply { inSampleSize = 1 }
            while (image.width.toLong() * image.height / (options.inSampleSize.toLong() * options.inSampleSize) > 1_000_000) options.inSampleSize *= 2
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return Outcome.Error(Failure.INVALID_INPUT)
            val orientation = try { ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) } catch (_: IOException) { 1 }
            val matrix = Matrix().apply {
                when (orientation) {
                    2 -> setScale(-1f, 1f)
                    3 -> setRotate(180f)
                    4 -> setScale(1f, -1f)
                    5 -> { setRotate(90f); postScale(-1f, 1f) }
                    6 -> setRotate(90f)
                    7 -> { setRotate(-90f); postScale(-1f, 1f) }
                    8 -> setRotate(270f)
                }
            }
            val result = if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also { if (it !== bitmap) bitmap.recycle() }
            Outcome.Success(result)
        } catch (_: IllegalArgumentException) { Outcome.Error(Failure.INVALID_INPUT) }
        finally { bytes.fill(0) }
    }
}
