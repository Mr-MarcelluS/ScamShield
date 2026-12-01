package org.scamshield.app

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import org.scamshield.core.*
import org.scamshield.data.*

internal object IncidentServices {
    @Volatile private var database: IncidentDatabase? = null
    @Volatile private var evidenceStore: EvidenceStore? = null
    private fun root(app: Application) = java.io.File(app.noBackupFilesDir, "evidence-v1")
    private fun database(app: Application) = database ?: IncidentDatabase.open(app).also { database = it }
    fun exporter(app: Application) = ReviewedExporter(get(app), evidence(app), VaultProvider.get(app), ExportAccess.root(app))
    fun evidence(app: Application): EvidenceStore = evidenceStore ?: synchronized(this) {
        evidenceStore ?: EvidenceStore(database(app), VaultProvider.get(app), get(app), root(app)).also { evidenceStore = it }
    }
    @Volatile private var repository: EncryptedIncidentRepository? = null
    fun get(app: Application): EncryptedIncidentRepository = repository ?: synchronized(this) {
        repository ?: EncryptedIncidentRepository(database(app), VaultProvider.get(app),
            removeIncidentFiles = { EvidenceStore.removeIncident(root(app), it); ExportAccess.clear(app) }, removeAllFiles = { EvidenceStore.removeAll(root(app)); ExportAccess.clear(app) }).also { repository = it }
    }
}

class IncidentViewModel(app: Application) : AndroidViewModel(app) {
    private val vault = VaultProvider.get(app)
    private val repository = IncidentServices.get(app)
    var unlocked by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<Failure?>(null); private set
    var cases by mutableStateOf<List<IncidentSnapshot>>(emptyList()); private set
    var selected by mutableStateOf<IncidentSnapshot?>(null); private set
    var cursor by mutableStateOf<String?>(null); private set
    private var generation = 0
    private var operation: Job? = null
    private var pendingCreate: CreateIncidentCommand? = null
    fun clear() {
        operation?.cancel()
        generation++
        unlocked = false; busy = false; error = null; cases = emptyList(); selected = null; cursor = null; pendingCreate = null
    }
    fun cancelAuthentication() { error = Failure.CANCELLED }
    fun authenticate(launch: (Intent) -> Unit) = work {
        val prepared = withContext(Dispatchers.IO) { vault.prepare() }
        when (prepared) {
            is Outcome.Error -> error = prepared.failure
            is Outcome.Success -> {
                val intent = vault.authenticationIntent()
                if (intent == null) error = Failure.VAULT_LOCKED else launch(intent)
            }
        }
    }
    fun authenticated() = work {
        when (val result = withContext(Dispatchers.IO) { vault.unlock() }) {
            is Outcome.Error -> error = result.failure
            is Outcome.Success -> { unlocked = true; load(false) }
        }
    }
    fun lock() { vault.lock(); clear() }
    fun refresh() = work { load(false) }
    fun more() = work { load(true) }
    fun open(id: String) = work {
        when (val result = withContext(Dispatchers.IO) { repository.get(id) }) {
            is Outcome.Success -> selected = result.value
            is Outcome.Error -> failed(result.failure)
        }
    }
    fun updateDetails(title: String, notes: String, reference: String, exposure: ExposureAnswers, archive: Boolean) = work {
        val current = selected ?: return@work
        val now = maxOf(System.currentTimeMillis(), current.updatedAt + 1)
        val next = try {
            current.copy(title = title, notes = notes, officialReference = reference, exposure = exposure,
                status = if (archive) IncidentStatus.ARCHIVED else IncidentStatus.OPEN, updatedAt = now,
                events = current.events + TimelineEvent(UUID.randomUUID().toString(), EventType.NOTE, now,
                    "User updated local incident details."))
        } catch (_: IllegalArgumentException) { error = Failure.INVALID_INPUT; return@work }
        when (val result = withContext(Dispatchers.IO) { repository.update(next) }) {
            is Outcome.Error -> failed(result.failure)
            is Outcome.Success -> { selected = result.value; load(false) }
        }
    }
    fun appendEvent(note: String) = work {
        val current = selected ?: return@work
        if (note.isBlank() || note.length > 10000 || current.events.size >= 1000) { error = Failure.INVALID_INPUT; return@work }
        val now = maxOf(System.currentTimeMillis(), current.updatedAt + 1)
        val next = try { current.copy(updatedAt = now,
            events = current.events + TimelineEvent(UUID.randomUUID().toString(), EventType.NOTE, now, note)) }
        catch (_: IllegalArgumentException) { error = Failure.INVALID_INPUT; return@work }
        when (val result = withContext(Dispatchers.IO) { repository.update(next) }) {
            is Outcome.Error -> failed(result.failure)
            is Outcome.Success -> { selected = result.value; load(false) }
        }
    }
    fun deleteSelected() = work {
        val id = selected?.id ?: return@work
        when (val result = withContext(Dispatchers.IO) { repository.delete(id) }) {
            is Outcome.Error -> failed(result.failure)
            is Outcome.Success -> { selected = null; load(false) }
        }
    }
    fun deleteAll() = work {
        when (val result = withContext(Dispatchers.IO) { repository.deleteAllConfirmed() }) {
            is Outcome.Error -> { vault.lock(); clear(); error = result.failure }
            is Outcome.Success -> clear()
        }
    }
    fun backToList() { selected = null }
    fun save(title: String, text: String, assessment: AnalysisResult?, exposure: ExposureAnswers, source: ContentSource, done: () -> Unit) = work {
        val old = pendingCreate?.snapshot
        val snapshot = if (old != null && old.title == title && old.text == text && old.assessment == assessment && old.exposure == exposure && old.contentSource == source) old
        else {
            val now = System.currentTimeMillis()
            try {
                IncidentSnapshot(UUID.randomUUID().toString(), title, now, now, text = text, assessment = assessment, exposure = exposure, contentSource = source,
                    events = listOf(TimelineEvent(UUID.randomUUID().toString(), EventType.CREATED, now)))
            } catch (_: IllegalArgumentException) { error = Failure.INVALID_INPUT; return@work }
        }
        val command = CreateIncidentCommand(snapshot)
        pendingCreate = command
        when (val result = withContext(Dispatchers.IO) { repository.create(command) }) {
            is Outcome.Error -> failed(result.failure)
            is Outcome.Success -> {
                pendingCreate = null
                load(false)
                if (unlocked) { selected = result.value; done() }
            }
        }
    }
    private suspend fun load(append: Boolean) {
        when (val recovery = withContext(Dispatchers.IO) { repository.reconcileDeletions() }) {
            is Outcome.Error -> { failed(recovery.failure); return }
            is Outcome.Success -> Unit
        }
        val after = if (append) cursor ?: return else null
        when (val result = withContext(Dispatchers.IO) { repository.list(after, 20) }) {
            is Outcome.Error -> failed(result.failure)
            is Outcome.Success -> {
                cases = if (append) cases + result.value.incidents else result.value.incidents
                cursor = result.value.nextCursor
            }
        }
    }
    private fun failed(failure: Failure) {
        if (failure in listOf(Failure.VAULT_LOCKED, Failure.KEY_UNAVAILABLE)) {
            vault.lock(); clear()
        }
        error = failure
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
}
