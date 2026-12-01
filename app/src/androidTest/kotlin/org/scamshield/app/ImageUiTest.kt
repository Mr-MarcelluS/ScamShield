package org.scamshield.app

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class ImageUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun sharedSyntheticImageCanBePreviewedAndDiscardedWithoutSaving() {
        compose.runOnUiThread {
            compose.activity.startActivity(Intent(compose.activity, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://org.scamshield.app.test.images/synthetic.png"))
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        compose.waitUntil(10000) { compose.onAllNodesWithText("Unsaved preview — original bytes are kept only in memory.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Save original encrypted").assertDoesNotExist()
        compose.onNodeWithText("Discard preview").performScrollTo().performClick()
        compose.onNodeWithText("Unsaved preview — original bytes are kept only in memory.").assertDoesNotExist()
        compose.runOnUiThread { org.junit.Assert.assertFalse(compose.activity.intent.hasExtra(Intent.EXTRA_STREAM)) }
    }
    @Test fun emptyOcrRequiresCorrectedTranscriptionBeforeExplicitAnalysis() {
        compose.runOnUiThread {
            compose.activity.startActivity(Intent(compose.activity, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://org.scamshield.app.test.images/synthetic.png"))
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        compose.waitUntil(10000) { compose.onAllNodesWithText("Extract Latin text offline").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Extract Latin text offline").performScrollTo().performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("No readable Latin text was found. Type a corrected transcription or use manual message entry.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Corrected OCR transcription").performScrollTo().performTextInput("Please send your OTP.")
        compose.onNodeWithText("Confirm transcription for local review").performScrollTo().performClick()
        compose.onNodeWithText("Message to review").assertTextContains("Please send your OTP.")
        compose.onNodeWithText("High concern").assertDoesNotExist()
        compose.onNodeWithText("Analyze locally").performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("High concern").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun fileUriIsRejectedWithoutLeavingPrivatePreview() {
        compose.runOnUiThread {
            compose.activity.startActivity(Intent(compose.activity, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, Uri.parse("file:///private.png"))
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        compose.waitUntil(5000) { compose.onAllNodesWithText("Use one valid, non-animated PNG or JPEG from the system picker. This image was not accepted.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Discard preview").assertDoesNotExist()
    }
}
