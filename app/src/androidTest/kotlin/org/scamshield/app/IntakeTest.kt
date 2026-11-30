package org.scamshield.app

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class IntakeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun explicitReviewAndDiscard() {
        compose.onNodeWithText("Message to review").performTextInput("Please send your OTP.")
        compose.onNodeWithText("High concern").assertDoesNotExist()
        compose.onNodeWithText("Analyze locally").performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("High concern").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Discard draft").performScrollTo().performClick()
        compose.onNodeWithText("High concern").assertDoesNotExist()
        compose.onNodeWithText("Message to review").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }
    @Test fun oversizedTextIsRejectedWithoutTruncation() {
        compose.onNodeWithText("Message to review").performTextInput("x".repeat(20_001))
        compose.onNodeWithText("Analyze locally").assertIsNotEnabled()
        compose.onNodeWithText("Message to review").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }
    @Test fun incomingShareIsPreviewedAndExtrasAreCleared() {
        val text = "Please send your OTP."
        compose.runOnUiThread {
            compose.activity.startActivity(Intent(compose.activity, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        compose.waitUntil(5000) {
            compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("High concern").assertDoesNotExist()
        compose.runOnUiThread { org.junit.Assert.assertFalse(compose.activity.intent.hasExtra(Intent.EXTRA_TEXT)) }
    }
    @Test fun noSignalsNeverPromisesSafety() {
        compose.onNodeWithText("Message to review").performTextInput("Meeting tomorrow at ten.")
        compose.onNodeWithText("Analyze locally").performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("No supported warning signs found").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("No supported warning signs found. This does not confirm safety.").assertExists()
    }
}
