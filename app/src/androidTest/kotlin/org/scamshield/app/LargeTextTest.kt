package org.scamshield.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.*

class LargeTextTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private var oldScale: String? = null
    @Before fun configureDisposableEmulator() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("scamshieldDisposableEmulator") == "true" && android.os.Build.HARDWARE in listOf("ranchu", "goldfish"))
        oldScale = device.executeShellCommand("settings get system font_scale").trim().takeIf { it.toFloatOrNull() != null } ?: "1.0"
        device.executeShellCommand("settings put system font_scale 2.0")
        compose.waitUntil(10000) { InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.fontScale >= 1.99f }
        // Launch only after the new configuration is applied; changing it under an active
        // ActivityScenario races Android's asynchronous activity recreation.
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }
    @After fun restoreScale() {
        scenario?.close()
        oldScale?.let {
            device.executeShellCommand("settings put system font_scale $it")
            compose.waitUntil(10000) { kotlin.math.abs(InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.fontScale - it.toFloat()) < 0.01f }
        }
    }
    @Test fun urgentHelpAndUnknownAnswersRemainReachableAtTwoHundredPercent() {
        compose.onNodeWithText("I need help now").performScrollTo().performClick()
        compose.onNodeWithTag("paid_UNKNOWN").performScrollTo().assertIsSelected()
        compose.onNodeWithText("I lost money — urgent help").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("guidance_financial_loss").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Open dialer: 1930").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Change answers").performScrollTo().performClick()
        compose.onNodeWithTag("paid_YES").performScrollTo().assertIsSelected()
    }
}
