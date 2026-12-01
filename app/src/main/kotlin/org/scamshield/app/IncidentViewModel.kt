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

private object IncidentServices {
    @Volatile private var repository: EncryptedIncidentRepository? = null
    fun get(app: Application): EncryptedIncidentRepository = repository ?: synchronized(this) {
        repository ?: EncryptedIncidentRepository(IncidentDatabase.open(app), VaultProvider.get(app)).also { repository = it }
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
    fun backToList() { selected = null }
    fun save(title: String, text: String, assessment: AnalysisResult?, exposure: ExposureAnswers, done: () -> Unit) = work {
        val old = pendingCreate?.snapshot
        val snapshot = if (old != null && old.title == title && old.text == text && old.assessment == assessment && old.exposure == exposure) old
        else {
            val now = System.currentTimeMillis()
            try {
                IncidentSnapshot(UUID.randomUUID().toString(), title, now, now, text = text, assessment = assessment, exposure = exposure,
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
