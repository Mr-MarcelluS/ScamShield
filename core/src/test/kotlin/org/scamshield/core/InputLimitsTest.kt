package org.scamshield.core

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InputLimitsTest {
    @Test fun unicodeLimitCountsCodePointsNotUtf16Units() {
        assertTrue(InputLimits.accepts("😀".repeat(20_000)))
        assertFalse(InputLimits.accepts("😀".repeat(20_001)))
        assertFalse(InputLimits.accepts(" \n\t"))
    }
}
