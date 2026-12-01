package org.scamshield.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import org.scamshield.core.Failure

class MainActivity : ComponentActivity() {
    private lateinit var review: ReviewViewModel
    private lateinit var response: ResponseViewModel
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        review = ViewModelProvider(this)[ReviewViewModel::class.java]
        response = ViewModelProvider(this)[ResponseViewModel::class.java]
        response.initialize(applicationContext)
        // Restored activities must not reload private content from an old share intent.
        if (savedInstanceState == null) acceptIntent(intent)
        else intent = sanitizedIntent(intent)
        setContent { ReviewScreen(review, response) }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        acceptIntent(intent)
    }
    private fun sanitizedIntent(source: Intent): Intent = Intent(source).apply {
        replaceExtras(null as Bundle?)
        clipData = null
    }
    private fun acceptIntent(incoming: Intent) {
        if (incoming.action == Intent.ACTION_SEND) {
            review.discard()
            response.reset()
            try {
                if (incoming.type != "text/plain") review.reject(Failure.INVALID_INPUT)
                else {
                    val text = incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)
                    if (text == null) review.reject(Failure.EMPTY_INPUT)
                    else if (text.length > 40_000) review.reject(Failure.TOO_LARGE)
                    else review.acceptText(text.toString())
                }
            } catch (_: RuntimeException) { review.reject(Failure.INVALID_INPUT) }
        } else if (incoming.action != Intent.ACTION_MAIN) review.reject(Failure.INVALID_INPUT)
        // Retain no original private extras in the activity's current intent.
        intent = sanitizedIntent(intent)
        incoming.replaceExtras(null as Bundle?)
        incoming.clipData = null
    }
}
