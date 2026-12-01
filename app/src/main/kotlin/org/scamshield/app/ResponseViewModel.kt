package org.scamshield.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import org.scamshield.core.*
import org.scamshield.data.BundledGuidance

enum class Page { REVIEW, EXPOSURE, GUIDANCE, VAULT, IMAGE, EXPORT }
class ResponseViewModel : ViewModel() {
    var page by mutableStateOf(Page.REVIEW)
    var answers by mutableStateOf(ExposureAnswers())
        private set
    var completedActions by mutableStateOf(emptySet<GuidanceId>())
        private set
    var catalog by mutableStateOf<GuidanceCatalog?>(null)
        private set
    var loadFailed by mutableStateOf(false)
        private set
    private var initialized = false
    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val app = context.applicationContext
        viewModelScope.launch {
            when (val result = withContext(Dispatchers.IO) { BundledGuidance.load(app, LocalDate.now()) }) {
                is Outcome.Success -> catalog = result.value
                is Outcome.Error -> loadFailed = true
            }
        }
    }
    fun answer(kind: String, value: Answer) {
        answers = when (kind) {
            "clicked" -> answers.copy(clicked = value)
            "secret" -> answers.copy(secret = value)
            "installed" -> answers.copy(installed = value)
            "paid" -> answers.copy(paid = value)
            else -> answers
        }
        completedActions = emptySet()
    }
    fun financialHelp() { answer("paid", Answer.YES); page = Page.GUIDANCE }
    fun markDone(id: GuidanceId) { completedActions = if (id in completedActions) completedActions - id else completedActions + id }
    fun plan(): GuidancePlan? = try { catalog?.route(answers, LocalDate.now()) } catch (_: RuntimeException) { null }
    fun reset() { answers = ExposureAnswers(); completedActions = emptySet(); page = Page.REVIEW }
}
