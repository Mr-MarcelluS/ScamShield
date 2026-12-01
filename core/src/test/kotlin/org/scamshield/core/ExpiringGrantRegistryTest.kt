package org.scamshield.core

import org.junit.Test
import kotlin.test.*

class ExpiringGrantRegistryTest {
    @Test fun exactExpiryUnknownAndRevocationFailClosed() {
        var time = 100L; val registry = ExpiringGrantRegistry({ time })
        assertFalse(registry.allows("one")); registry.register("one"); assertTrue(registry.allows("one"))
        time += 899_999; assertTrue(registry.allows("one"))
        time++; assertFalse(registry.allows("one"))
        registry.register("two"); registry.remove("two"); assertFalse(registry.allows("two"))
        registry.register("three"); registry.clear(); assertTrue(registry.keys().isEmpty())
    }
    @Test fun restartedRegistryAndMonotonicResetDoNotResurrectGrants() {
        var time = 100L; val registry = ExpiringGrantRegistry({ time })
        registry.register("one"); time = 99; assertFalse(registry.allows("one"))
        assertFalse(ExpiringGrantRegistry({ time }).allows("one"))
        assertFailsWith<IllegalArgumentException> { ExpiringGrantRegistry({ time }, 900_001) }
    }
}
