package org.scamshield.app

import android.app.Application
import android.app.KeyguardManager
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.security.KeyStore

/** Changes credentials ONLY on an explicitly opted-in, disposable CI emulator. Never on a user's phone. */
class VaultCredentialJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context get() = instrumentation.targetContext
    private var configured = false
    private val syntheticPin = "246810"
    private val canary = "SYNTHETIC_VAULT_CANARY_65"
    @Before fun disposableEmulatorOnly() {
        Assume.assumeTrue("Requires disposable emulator opt-in", InstrumentationRegistry.getArguments().getString("scamshieldDisposableEmulator") == "true" && Build.HARDWARE in listOf("ranchu", "goldfish"))
        assertFalse("Refuse to change an existing credential", context.getSystemService(KeyguardManager::class.java).isDeviceSecure)
        assertTrue("Could not configure disposable emulator credential", device.executeShellCommand("locksettings set-pin $syntheticPin").contains("Pin set", ignoreCase = true))
        configured = true
        device.executeShellCommand("logcat -c")
    }
    @After fun removeSyntheticState() {
        if (configured) {
            IncidentServices.get(context.applicationContext as Application).deleteAllConfirmed()
            device.executeShellCommand("locksettings clear --old $syntheticPin")
        }
    }
    private fun authenticate() {
        compose.onNodeWithText("Set up or unlock with device credential").performScrollTo().performClick()
        val entry = device.wait(Until.findObject(By.res("com.android.settings", "password_entry")), 10_000)
            ?: device.wait(Until.findObject(By.clazz("android.widget.EditText")), 5_000)
        assertNotNull("Device credential input did not appear", entry)
        entry!!.text = syntheticPin
        device.pressEnter()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Lock vault").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun realCredentialEncryptsReopensAndDeletesSyntheticIncident() {
        assertTrue(compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
        compose.onNode(hasText("Local incidents") and hasClickAction()).performScrollTo().performClick()
        authenticate()
        compose.onNodeWithText("Review a message").performScrollTo().performClick()
        compose.onNodeWithText("Message to review").performTextInput("Please send your OTP.")
        compose.onNodeWithText("Analyze locally").performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("High concern").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Save as a local incident").performScrollTo().performClick()
        compose.onNodeWithText("Incident title (up to 120 characters)").performTextInput(canary)
        compose.onNodeWithText("Save encrypted incident").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Local status: open. This is not an official case status.").fetchSemanticsNodes().isNotEmpty() }
        for (suffix in listOf("", "-wal", "-shm")) {
            val file = File(context.getDatabasePath("incidents.db").path + suffix)
            if (file.exists()) assertFalse("Plaintext canary in raw database", file.readBytes().toString(Charsets.ISO_8859_1).contains(canary))
        }
        val logs = device.executeShellCommand("logcat -d --pid=${android.os.Process.myPid()} -v brief")
        assertFalse("Private canary appeared in app logs", logs.contains(canary))
        compose.onNodeWithText("Lock vault").performScrollTo().performClick()
        compose.onNodeWithText(canary).assertDoesNotExist()
        compose.onNode(hasText("Local incidents") and hasClickAction()).performScrollTo().performClick()
        authenticate()
        compose.onNodeWithText(canary).performScrollTo().performClick()
        compose.onNodeWithText("Saved assessment: High concern (rules-1)").assertExists()
        compose.onNodeWithText("Delete all local data").performScrollTo().performClick()
        compose.onNodeWithText("Destroy key and delete all").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Set up or unlock with device credential").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.containsAlias("scamshield.vault.wrap.v1"))
        assertFalse(File(context.noBackupFilesDir, "vault-initialized-v1").exists())
    }
}
