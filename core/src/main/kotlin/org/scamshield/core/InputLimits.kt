package org.scamshield.core

object InputLimits {
    const val MAX_TEXT_CODE_POINTS = 20_000
    fun accepts(text: String): Boolean = text.isNotBlank() &&
        text.codePointCount(0, text.length) <= MAX_TEXT_CODE_POINTS
}
