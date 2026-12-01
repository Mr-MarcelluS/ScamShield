package org.scamshield.app

import android.app.Application
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import org.scamshield.core.*
import org.scamshield.data.*
import java.io.IOException

class ExportViewModel(app: Application) : AndroidViewModel(app) {
    private val exporter = IncidentServices.exporter(app)
    private val evidence = IncidentServices.evidence(app)
    private var operation: Job? = null
    private var generation = 0
    private var uri: Uri? = null
    var incident by mutableStateOf<IncidentSnapshot?>(null); private set
    var summary by mutableStateOf(""); private set
    var selected by mutableStateOf<Set<String>>(emptySet()); private set
    var entries by mutableStateOf<List<EvidenceDescriptor>>(emptyList()); private set
    var prepared by mutableStateOf<ExportPreview?>(null); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<Failure?>(null); private set
    var shared by mutableStateOf(false); private set
    fun clear() {
        operation?.cancel(); generation++
        try { uri?.let { ExportAccess.revoke(getApplication(), it) } } catch (_: IOException) { /* Access revoked; startup retries deletion. */ }
        uri = null; prepared = null; incident = null; summary = ""; selected = emptySet(); entries = emptyList(); busy = false; error = null; shared = false
    }
    fun begin(snapshot: IncidentSnapshot) {
        clear(); incident = snapshot; summary = ReviewedExporter.defaultSummary(snapshot)
        work {
            when (val result = withContext(Dispatchers.IO) { evidence.list(snapshot.id) }) {
                is Outcome.Success -> entries = result.value
                is Outcome.Error -> error = result.failure
            }
        }
    }
    fun edit(value: String) {
        if (busy || prepared != null || (value == summary && error == Failure.TOO_LARGE)) return
        if (value.length > 100_000) { error = Failure.TOO_LARGE; return }
        summary = value; error = null
    }
    fun select(id: String) { if (!busy && prepared == null && entries.any { it.id == id }) selected = if (id in selected) selected - id else selected + id }
    fun prepare() = work {
        val snapshot = incident ?: return@work
        val text = summary; val ids = selected.toSet(); val job = currentCoroutineContext()[Job]!!
        var generated: ExportPreview? = null
        try {
            when (val result = withContext(Dispatchers.IO) { exporter.prepare(snapshot.id, text, ids, System.currentTimeMillis()) { !job.isActive }.also { if (it is Outcome.Success) generated = it.value } }) {
                is Outcome.Error -> error = result.failure
                is Outcome.Success -> {
                    uri = ExportAccess.register(getApplication(), result.value.token)
                    prepared = result.value
                }
            }
        } finally {
            if (generated != null && prepared !== generated) generated!!.archive.parentFile?.deleteRecursively()
        }
    }
    fun share(launch: (Intent) -> Unit) {
        val target = uri ?: return
        if (!ExportAccess.allowed(target)) { error = Failure.NOT_FOUND; return }
        val intent = Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, target)
            .apply { clipData = ClipData.newUri(getApplication<Application>().contentResolver, "Reviewed ScamShield export", target) }
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { launch(Intent.createChooser(intent, "Share reviewed export")); shared = true }
        catch (_: android.content.ActivityNotFoundException) { error = Failure.IO_FAILURE }
        catch (_: SecurityException) { error = Failure.IO_FAILURE }
    }
    private fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null; val token = generation
        operation = viewModelScope.launch {
            try { block() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (generation == token) error = Failure.IO_FAILURE }
            finally { if (generation == token) busy = false }
        }
    }
    override fun onCleared() { clear() }
}
