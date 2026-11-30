package org.scamshield.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Real device harness for subsequent Room/crypto migration and crash-recovery tests. */
@RunWith(AndroidJUnit4::class)
class SandboxTest {
    @Test fun privateStorageIsDistinctFromShareableCache() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(context.noBackupFilesDir.exists())
        assertFalse(context.noBackupFilesDir.canonicalPath == context.cacheDir.canonicalPath)
    }
}
