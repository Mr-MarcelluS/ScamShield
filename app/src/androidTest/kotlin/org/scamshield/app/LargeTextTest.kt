package org.scamshield.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.*

class LargeTextTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private var oldScale: String? = null
    @Before fun configureDisposableEmulator() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("scamshieldDisposableEmulator") == "true" && android.os.Build.HARDWARE in listOf("ranchu", "goldfish"))
        oldScale = device.executeShellCommand("settings get system font_scale").trim().takeIf { it.toFloatOrNull() != null } ?: "1.0"
        device.executeShellCommand("settings put system font_scale 2.0")
    }
    @After fun restoreScale() { oldScale?.let { device.executeShellCommand("settings put system font_scale $it") } }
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
