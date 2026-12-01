package org.scamshield.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class ExposureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun urgentFinancialHelpNeedsNoMessage() {
        compose.onNodeWithText("I need help now").performScrollTo().performClick()
        compose.onNodeWithText("I lost money — urgent help").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("guidance_financial_loss").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Open dialer: 1930").assertExists()
        compose.onNodeWithTag("guidance_suspected_communication").assertDoesNotExist()
    }
    @Test fun answersStartUnknownAndCanBeChanged() {
        compose.onNodeWithText("I need help now").performScrollTo().performClick()
        compose.onNodeWithTag("paid_UNKNOWN").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("paid_YES").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("paid_UNKNOWN").assertIsNotSelected()
    }
    @Test fun privateOrHostileDestinationsAreRejectedWithoutLaunch() {
        assertFalse(ExternalRoute.open(compose.activity, "https://cybercrime.gov.in/?text=private"))
        assertFalse(ExternalRoute.open(compose.activity, "javascript:alert(1)"))
    }
}
