package org.scamshield.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import org.scamshield.core.Failure
import org.scamshield.core.Outcome
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

class ValidatedImage internal constructor(private val original: ByteArray, val mime: String, val width: Int, val height: Int, val sha256: String) : AutoCloseable {
    val size: Int get() = original.size
    internal fun copyBytes(): ByteArray = original.copyOf()
    override fun close() { original.fill(0) }
}

object ImageInput {
    const val MAX_BYTES = 10 * 1024 * 1024
    const val MAX_PIXELS = 20_000_000L
    fun fromUri(context: Context, uri: Uri): Outcome<ValidatedImage> {
        if (uri.scheme != "content") return Outcome.Error(Failure.INVALID_INPUT)
        return try {
            val type = context.contentResolver.getType(uri)
            context.contentResolver.openInputStream(uri)?.use { read(it, type) } ?: Outcome.Error(Failure.IO_FAILURE)
        } catch (_: SecurityException) { Outcome.Error(Failure.IO_FAILURE) }
        catch (_: IOException) { Outcome.Error(Failure.IO_FAILURE) }
        catch (_: IllegalArgumentException) { Outcome.Error(Failure.INVALID_INPUT) }
        catch (_: RuntimeException) { Outcome.Error(Failure.IO_FAILURE) }
    }
    fun read(input: InputStream, declaredMime: String? = null): Outcome<ValidatedImage> {
        val output = object : ByteArrayOutputStream() { override fun close() { buf.fill(0); reset() } }
        val chunk = ByteArray(8192)
        return try {
            var total = 0
            while (true) {
                val count = input.read(chunk)
                if (count < 0) break
                if (count == 0) return Outcome.Error(Failure.IO_FAILURE)
                total += count
                if (total > MAX_BYTES) return Outcome.Error(Failure.TOO_LARGE)
                output.write(chunk, 0, count)
            }
            val raw = output.toByteArray()
            try { validate(raw, declaredMime) } finally { raw.fill(0) }
        } catch (_: IOException) { Outcome.Error(Failure.IO_FAILURE) }
        finally { chunk.fill(0); output.close() }
    }
    fun validate(bytes: ByteArray, declaredMime: String? = null): Outcome<ValidatedImage> {
        if (bytes.size > MAX_BYTES) return Outcome.Error(Failure.TOO_LARGE)
        val png = byteArrayOf(137.toByte(),80,78,71,13,10,26,10)
        val mime = when {
            bytes.size >= 8 && bytes.copyOfRange(0,8).contentEquals(png) -> "image/png"
            bytes.size >= 3 && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() && bytes[2] == 0xff.toByte() -> "image/jpeg"
            else -> return Outcome.Error(Failure.INVALID_INPUT)
        }
        if (mime == "image/jpeg" && (bytes.size < 4 || bytes[bytes.size-2] != 0xff.toByte() || bytes.last() != 0xd9.toByte())) return Outcome.Error(Failure.INVALID_INPUT)
        if (declaredMime != null && declaredMime != mime) return Outcome.Error(Failure.INVALID_INPUT)
        if (mime == "image/png" && !singleFramePng(bytes)) return Outcome.Error(Failure.INVALID_INPUT)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0 || options.outMimeType != mime) return Outcome.Error(Failure.INVALID_INPUT)
        if (options.outWidth.toLong() * options.outHeight > MAX_PIXELS) return Outcome.Error(Failure.TOO_LARGE)
        // Decode a bounded sample to reject files with valid headers but corrupt image data.
        val probe = BitmapFactory.Options().apply { inSampleSize = 1 }
        while (options.outWidth.toLong() * options.outHeight / (probe.inSampleSize.toLong() * probe.inSampleSize) > 1_000_000) probe.inSampleSize *= 2
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, probe) ?: return Outcome.Error(Failure.INVALID_INPUT)
        bitmap.recycle()
        return Outcome.Success(ValidatedImage(bytes.copyOf(), mime, options.outWidth, options.outHeight, digest(bytes)))
    }
    private fun singleFramePng(bytes: ByteArray): Boolean {
        var offset = 8
        var ended = false
        while (offset.toLong() + 12 <= bytes.size) {
            val length = ((bytes[offset].toLong() and 255) shl 24) or ((bytes[offset+1].toLong() and 255) shl 16) or
                ((bytes[offset+2].toLong() and 255) shl 8) or (bytes[offset+3].toLong() and 255)
            if (length > bytes.size - offset - 12) return false
            val type = bytes.copyOfRange(offset + 4, offset + 8).toString(Charsets.US_ASCII)
            if (type == "acTL") return false
            offset += length.toInt() + 12
            if (type == "IEND") { ended = true; break }
        }
        return ended && offset == bytes.size
    }
    internal fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
