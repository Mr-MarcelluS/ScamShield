package org.scamshield.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class VaultUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun savingRequiresExplicitConsentAndUnlockedVault() {
        compose.onNodeWithText("Message to review").performTextInput("Synthetic message only.")
        compose.onNodeWithText("Save as a local incident").performScrollTo().performClick()
        compose.onNodeWithText("Save this draft and exposure answers?").assertExists()
        compose.onNodeWithText("Incident title (up to 120 characters)").performTextInput("Synthetic test")
        compose.onNodeWithText("Save encrypted incident").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Save this draft and exposure answers?").assertDoesNotExist()
        compose.onNodeWithText("Message to review").assertTextContains("Synthetic message only.")
    }
    @Test fun destructiveResetRequiresSeparateConfirmationAndCanBeCancelled() {
        compose.onNode(hasText("Local incidents") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Destroy key and delete all").assertDoesNotExist()
        compose.onNodeWithText("Delete all local data").performScrollTo().performClick()
        compose.onNodeWithText("Permanently delete all local incidents?").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Destroy key and delete all").assertDoesNotExist()
    }
    @Test fun lockedVaultShowsRecoveryLimitsAndNoSavedContent() {
        compose.onNode(hasText("Local incidents") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Set up or unlock with device credential").assertExists()
        compose.onNodeWithText("A secure device screen lock is required. Unlocking does not save your current draft.").assertExists()
        compose.onNodeWithText("Lock vault").assertDoesNotExist()
    }
}
