package org.scamshield.app

import android.content.Intent
import android.content.Context
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import org.scamshield.core.Failure

class MainActivity : ComponentActivity() {
    private lateinit var review: ReviewViewModel
    private lateinit var response: ResponseViewModel
    private lateinit var incidents: IncidentViewModel
    private val credentialLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) incidents.authenticated() else incidents.cancelAuthentication()
    }
    private var backgroundAt: Long? = null
    private val privacyHandler = Handler(Looper.getMainLooper())
    private val clearPrivateState = Runnable {
        VaultProvider.get(this).lock()
        review.discard()
        response.reset()
        incidents.clear()
    }
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) clearPrivateState.run()
        }
    }
    override fun onStart() {
        super.onStart()
        privacyHandler.removeCallbacks(clearPrivateState)
        if (backgroundAt?.let { android.os.SystemClock.elapsedRealtime() - it >= 60_000 } == true) clearPrivateState.run()
        backgroundAt = null
        VaultProvider.get(this).foreground()
    }
    override fun onStop() {
        backgroundAt = android.os.SystemClock.elapsedRealtime()
        VaultProvider.get(this).background()
        privacyHandler.postDelayed(clearPrivateState, 60_000)
        super.onStop()
    }
    override fun onDestroy() {
        privacyHandler.removeCallbacks(clearPrivateState)
        unregisterReceiver(screenOff)
        super.onDestroy()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        review = ViewModelProvider(this)[ReviewViewModel::class.java]
        response = ViewModelProvider(this)[ResponseViewModel::class.java]
        incidents = ViewModelProvider(this)[IncidentViewModel::class.java]
        response.initialize(applicationContext)
        ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
        // Restored activities must not reload private content from an old share intent.
        if (savedInstanceState == null) acceptIntent(intent)
        else intent = sanitizedIntent(intent)
        setContent { ReviewScreen(review, response, incidents) { incidents.authenticate { credentialLauncher.launch(it) } } }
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
