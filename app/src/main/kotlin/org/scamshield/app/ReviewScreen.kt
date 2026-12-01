package org.scamshield.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.scamshield.core.*

@Composable
fun ReviewScreen(model: ReviewViewModel, response: ResponseViewModel, incidents: IncidentViewModel, images: ImageViewModel, exports: ExportViewModel, share: (android.content.Intent) -> Unit, authenticate: () -> Unit, pickImage: () -> Unit) {
    LaunchedEffect(incidents.unlocked) { if (!incidents.unlocked) { images.vaultLocked(); exports.clear() } }
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("ScamShield", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                Text("Review locally. Nothing is sent; saving requires your confirmation. Independent project; no government affiliation.")
                OutlinedButton(onClick = { response.page = Page.REVIEW }, modifier = Modifier.fillMaxWidth()) { Text("Review a message") }
                Button(onClick = { response.page = Page.EXPOSURE }, modifier = Modifier.fillMaxWidth()) { Text("I need help now") }
                OutlinedButton(onClick = { response.page = Page.VAULT }, modifier = Modifier.fillMaxWidth()) { Text("Local incidents") }
                OutlinedButton(onClick = { response.page = Page.IMAGE }, modifier = Modifier.fillMaxWidth()) { Text("Screenshot preview") }
                when (response.page) {
                    Page.REVIEW -> {
                        ReviewContent(model) { model.discard(); response.reset() }
                        OutlinedButton(onClick = { response.page = Page.EXPOSURE }, modifier = Modifier.fillMaxWidth()) { Text("What happened next?") }
                    }
                    Page.EXPOSURE -> ExposureContent(response)
                    Page.GUIDANCE -> GuidanceContent(response)
                    Page.VAULT -> {
                        VaultContent(incidents, authenticate) { incidents.lock(); images.clear(); exports.clear(); model.discard(); response.reset() }
                        incidents.selected?.let { selected ->
                            OutlinedButton(onClick = { exports.begin(selected); response.page = Page.EXPORT }) { Text("Review an export of this incident") }
                            ImageContent(images, selected.id, selected.title, pickImage, confirmText = { model.acceptDerived(it); response.page = Page.REVIEW }) { incidents.open(selected.id) } }
                    }
                    Page.EXPORT -> if (incidents.unlocked) ExportContent(exports, share) { response.page = Page.VAULT } else Text("Unlock the vault to prepare an export.")
                    Page.IMAGE -> ImageContent(images, null, null, pickImage, allowSavedPreview = incidents.unlocked, confirmText = { model.acceptDerived(it); response.page = Page.REVIEW }) {}
                }
                if (response.page in listOf(Page.REVIEW, Page.EXPOSURE, Page.GUIDANCE)) SaveIncidentButton(incidents, model, response)
            }
        }
    }
}

@Composable
fun ReviewContent(model: ReviewViewModel, discard: () -> Unit = model::discard) {
    val state = model.state
    Text("Experimental screening can miss paraphrased scams and flag quoted advice. Use exposure guidance regardless of this result.")
    if (state.source == ContentSource.OCR) Text("User-confirmed OCR derivative. Analysis uses this corrected transcription; it does not alter the original screenshot.")
    OutlinedTextField(value = state.text, onValueChange = model::acceptText, label = { Text("Message to review") },
        modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 9,
        supportingText = { Text("Up to 20,000 characters. Do not enter passwords or OTPs. Shared text is previewed before analysis.") })
    Row(Modifier.fillMaxWidth().toggleable(value = state.language == "en", role = Role.Checkbox, onValueChange = model::language)) {
        Checkbox(checked = state.language == "en", onCheckedChange = null)
        Text("This message is in English. Other languages are not assessed.", modifier = Modifier.padding(top = 10.dp))
    }
    state.error?.let { Text(failureText(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
    Button(onClick = model::analyze, enabled = !state.busy && state.error !in listOf(Failure.TOO_LARGE, Failure.INVALID_INPUT), modifier = Modifier.fillMaxWidth()) {
        Text(if (state.busy) "Reviewing…" else "Analyze locally")
    }
    OutlinedButton(onClick = discard, modifier = Modifier.fillMaxWidth()) { Text("Discard draft") }
    state.review?.let { review ->
        Text(bandText(review.analysis.band), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
        Text("Coverage: ${review.analysis.coverage.name.lowercase()}")
        review.analysis.limitations.forEach { Text(it) }
        review.analysis.indicators.forEach { indicator ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(explanationText(indicator.category), style = MaterialTheme.typography.titleMedium)
                    // Plain Text deliberately supplies no URL navigation or link annotation.
                    Text(state.text.substring(indicator.startUtf16, indicator.endUtf16))
                }
            }
        }
        review.urls.findings.forEach { url ->
            Text("Link host: ${url.host ?: "could not be parsed"}", style = MaterialTheme.typography.titleSmall)
            Text(url.defanged)
            Text(if (url.cues.isEmpty()) "No structural cue found. This does not establish safety." else url.cues.joinToString { it.name.lowercase().replace('_', ' ') })
        }
        if (review.urls.candidateLimitReached) Text("Only the first 20 links were inspected.")
    }
}
fun bandText(band: Band): String = when (band) {
    Band.HIGH_CONCERN -> "High concern"
    Band.CAUTION -> "Reasons for caution"
    Band.NO_SIGNALS -> "No supported warning signs found"
    Band.UNASSESSED -> "Not assessed"
}
fun explanationText(category: Category): String = when (category) {
    Category.SECRET_REQUEST -> "A request for an account secret"
    Category.INSTALL_REQUEST -> "A request to install software or allow remote access"
    Category.PRESSURE -> "Pressure or an account threat"
    Category.PAYMENT_REQUEST -> "A request for money or a fee"
    Category.URL_STRUCTURE -> "A link structure that needs care; not proof of fraud"
}
fun failureText(failure: Failure): String = when (failure) {
    Failure.EMPTY_INPUT -> "Add a message before reviewing."
    Failure.TOO_LARGE -> "This input exceeds 20,000 characters and was not accepted. Shorten it or discard the draft."
    Failure.INVALID_INPUT -> "This input could not be accepted. Use plain text and try again."
    else -> "The review could not finish. Discard the draft and try again."
}
