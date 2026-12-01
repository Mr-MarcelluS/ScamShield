package org.scamshield.data

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import org.scamshield.core.*

object BundledGuidance {
    fun load(context: Context, today: LocalDate): Outcome<GuidanceCatalog> = try {
        context.assets.open("guidance.json").use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > 256_000) return Outcome.Error(Failure.TOO_LARGE)
                output.write(buffer, 0, count)
            }
            GuidanceCatalog.decode(output.toString("UTF-8"), today)
        }
    } catch (_: IOException) { Outcome.Error(Failure.IO_FAILURE) }
}
