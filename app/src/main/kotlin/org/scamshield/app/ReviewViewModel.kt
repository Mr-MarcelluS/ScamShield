package org.scamshield.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.scamshield.core.*

data class ReviewState(val text: String = "", val language: String = "en", val review: Review? = null,
    val busy: Boolean = false, val error: Failure? = null, val source: ContentSource = ContentSource.PASTE)

/** Memory only. Never put private text into SavedStateHandle, preferences or logs. */
class ReviewViewModel(private val service: ReviewService = ReviewService()) : ViewModel() {
    var state by mutableStateOf(ReviewState())
        private set
    private var operation: Job? = null
    private var generation = 0
    fun reject(failure: Failure) { discard(); state = state.copy(error = failure) }
    fun acceptText(text: String) {
        // Compose may echo the unchanged value after a rejected edit; keep its error latched.
        if (text == state.text && state.error in listOf(Failure.TOO_LARGE, Failure.INVALID_INPUT)) return
        operation?.cancel(); generation++
        val failure = AnalysisInput(text).failure()
        if (failure == Failure.TOO_LARGE || failure == Failure.INVALID_INPUT) {
            state = state.copy(review = null, busy = false, error = failure)
        } else state = state.copy(text = text, review = null, busy = false, error = null)
    }
    fun acceptDerived(text: String) { discard(); acceptText(text); state = state.copy(source = ContentSource.OCR) }
    fun acceptShared(text: String) { discard(); acceptText(text); state = state.copy(source = ContentSource.SHARE) }
    fun language(english: Boolean) {
        operation?.cancel(); generation++
        state = state.copy(language = if (english) "en" else "other", review = null, busy = false)
    }
    fun discard() { operation?.cancel(); generation++; state = ReviewState() }
    fun analyze() {
        if (state.error == Failure.TOO_LARGE || state.error == Failure.INVALID_INPUT) return
        operation?.cancel()
        val current = ++generation
        val input = AnalysisInput(state.text, state.language, state.source)
        state = state.copy(busy = true, error = null, review = null)
        operation = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.Default) { service.review(input) }
                if (generation == current) state = when (result) {
                    is Outcome.Success -> state.copy(review = result.value, busy = false)
                    is Outcome.Error -> state.copy(error = result.failure, busy = false)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (generation == current) state = state.copy(error = Failure.INVALID_CONTRACT, busy = false) }
        }
    }
    override fun onCleared() { discard() }
}
