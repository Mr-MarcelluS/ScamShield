package org.scamshield.data

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.scamshield.core.Failure
import org.scamshield.core.Outcome

class VaultLockedTest {
    @Test fun processStartsLockedAndCannotCreateOrReadKeys() {
        val vault = DeviceVault(InstrumentationRegistry.getInstrumentation().targetContext)
        val id = "00000000-0000-0000-0000-000000000001"
        assertFalse(vault.isUnlocked())
        assertEquals(Outcome.Error(Failure.VAULT_LOCKED), vault.createIncidentKey(id))
        assertEquals(Outcome.Error(Failure.VAULT_LOCKED), vault.decrypt(id, ByteArray(61), ByteArray(29)))
        vault.background(); vault.foreground()
        assertFalse(vault.isUnlocked())
    }
}
