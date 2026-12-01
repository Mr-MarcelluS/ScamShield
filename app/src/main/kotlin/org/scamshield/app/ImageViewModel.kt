package org.scamshield.app

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import org.scamshield.core.*
import org.scamshield.data.*
import java.util.UUID

class ImageViewModel(app: Application) : AndroidViewModel(app) {
    private val store = IncidentServices.evidence(app)
    private var candidate: ValidatedImage? = null
    private var evidenceId: String? = null
    private var operation: Job? = null
    private var generation = 0
    private var recovered = false
    var preview by mutableStateOf<Bitmap?>(null); private set
    var draft by mutableStateOf(false); private set
    var description by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<Failure?>(null); private set
    var ocrText by mutableStateOf(""); private set
    var ocrAttempted by mutableStateOf(false); private set
    var entries by mutableStateOf<List<EvidenceDescriptor>>(emptyList()); private set
    fun clear() {
        operation?.cancel(); generation++
        candidate?.close(); candidate = null; evidenceId = null
        preview = null; draft = false; description = ""; busy = false; error = null; ocrText = ""; ocrAttempted = false; entries = emptyList()
    }
    fun discardPreview() {
        operation?.cancel(); generation++
        candidate?.close(); candidate = null; evidenceId = null
        preview = null; draft = false; description = ""; busy = false; error = null; ocrText = ""; ocrAttempted = false
    }
    fun correctOcr(text: String) {
        if (text.codePointCount(0, text.length) > 20_000) { error = Failure.TOO_LARGE; return }
        ocrText = text; error = null
    }
    fun recognize() = work {
        val bitmap = preview ?: return@work
        ocrAttempted = true
        when (val result = BundledOcr.recognize(bitmap)) {
            is Outcome.Error -> error = result.failure
            is Outcome.Success -> ocrText = result.value
        }
    }
    fun vaultLocked() { if (!draft) discardPreview(); entries = emptyList() }
    fun reject() { discardPreview(); error = Failure.INVALID_INPUT }
    fun accept(uri: Uri) {
        discardPreview()
        work {
            var loaded: ValidatedImage? = null
            try {
                val result = withContext(Dispatchers.IO) { ImageInput.fromUri(getApplication(), uri).also { if (it is Outcome.Success) loaded = it.value } }
                when (result) {
                    is Outcome.Error -> error = result.failure
                    is Outcome.Success -> show(result.value, true)
                }
            } finally { if (loaded !== candidate) loaded?.close() }
        }
    }
    private suspend fun show(image: ValidatedImage, isDraft: Boolean) {
        when (val result = withContext(Dispatchers.Default) { ImagePreview.decode(image) }) {
            is Outcome.Error -> error = result.failure
            is Outcome.Success -> {
                candidate?.close()
                candidate = if (isDraft) image else null
                evidenceId = if (isDraft) UUID.randomUUID().toString() else null
                preview = result.value; draft = isDraft
                description = "${image.mime}; ${image.width} × ${image.height}; ${image.size} bytes"
            }
        }
    }
    private suspend fun recover(): Boolean {
        if (recovered) return true
        return when (val result = withContext(Dispatchers.IO) { store.reconcileStaging() }) {
            is Outcome.Error -> { error = result.failure; false }
            is Outcome.Success -> { recovered = true; true }
        }
    }
    fun load(incidentId: String) = work {
        entries = emptyList()
        if (!recover()) return@work
        when (val result = withContext(Dispatchers.IO) { store.list(incidentId) }) {
            is Outcome.Error -> error = result.failure
            is Outcome.Success -> entries = result.value
        }
    }
    fun save(incidentId: String, done: () -> Unit) = work {
        val image = candidate ?: return@work
        val id = evidenceId ?: return@work
        if (!recover()) return@work
        when (val result = withContext(Dispatchers.IO) { store.save(incidentId, id, image, System.currentTimeMillis()) }) {
            is Outcome.Error -> { error = result.failure; recovered = false }
            is Outcome.Success -> {
                candidate?.close(); candidate = null; evidenceId = null; preview = null; draft = false; description = ""
                entries = (storeList(incidentId) ?: entries)
                done()
            }
        }
    }
    private suspend fun storeList(id: String): List<EvidenceDescriptor>? = when (val result = withContext(Dispatchers.IO) { store.list(id) }) {
        is Outcome.Success -> result.value
        is Outcome.Error -> { error = result.failure; null }
    }
    fun view(incidentId: String, id: String) {
        discardPreview()
        work {
            when (val result = withContext(Dispatchers.IO) { store.original(incidentId, id) }) {
                is Outcome.Error -> error = result.failure
                is Outcome.Success -> {
                    val bytes = result.value
                    try {
                        when (val image = withContext(Dispatchers.Default) { ImageInput.validate(bytes) }) {
                            is Outcome.Error -> error = image.failure
                            is Outcome.Success -> image.value.use { show(it, false) }
                        }
                    } finally { bytes.fill(0) }
                }
            }
        }
    }
    private fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        val token = generation
        operation = viewModelScope.launch {
            try { block() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (generation == token) error = Failure.IO_FAILURE }
            finally { if (generation == token) busy = false }
        }
    }
    override fun onCleared() { clear() }
}
