package org.scamshield.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import org.scamshield.core.*

@Composable
fun VaultContent(model: IncidentViewModel, authenticate: () -> Unit, lock: () -> Unit = model::lock) {
    var confirmDeleteAll by remember { mutableStateOf(false) }
    Text("Local incidents", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text("Cases stay on this installation. Uninstalling, losing the device or losing its encryption key can permanently remove access. No cloud recovery is available.")
    model.error?.let { Text(vaultFailureText(it), color = MaterialTheme.colorScheme.error) }
    if (!model.unlocked) {
        Button(onClick = authenticate, enabled = !model.busy) { Text("Set up or unlock with device credential") }
        Text("A secure device screen lock is required. Unlocking does not save your current draft.")
    } else {
        OutlinedButton(onClick = lock) { Text("Lock vault") }
        val selected = model.selected
        if (selected == null) {
            if (model.cases.isEmpty()) Text("No saved incidents.")
            model.cases.forEach { incident ->
                OutlinedButton(onClick = { model.open(incident.id) }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) { Text(incident.title) }
            }
            if (model.cursor != null) OutlinedButton(onClick = model::more, enabled = !model.busy) { Text("Load more incidents") }
        } else {
            Text(selected.title, style = MaterialTheme.typography.titleLarge)
            Text("Local status: ${selected.status.name.lowercase()}. This is not an official case status.")
            Text("Saved on this device at ${java.time.Instant.ofEpochMilli(selected.createdAt)}. This is not the time the original message was sent.")
            Text("Content source: ${selected.contentSource.name.lowercase()}. OCR text is a user-confirmed derivative, not the original screenshot.")
            Text(selected.text)
            selected.assessment?.let { Text("Saved assessment: ${bandText(it.band)} (${it.rulesVersion})") }
            Text("Exposure: opened link ${selected.exposure.clicked}; shared secret ${selected.exposure.secret}; installed/remote access ${selected.exposure.installed}; paid ${selected.exposure.paid}.")
            key(selected.id, selected.updatedAt) { IncidentEditor(model, selected) }
            OutlinedButton(onClick = model::backToList) { Text("Back to incidents") }
        }
    }
    if (model.busy) Text("Working locally…")
    OutlinedButton(onClick = { confirmDeleteAll = true }, enabled = !model.busy) { Text("Delete all local data") }
    if (confirmDeleteAll) AlertDialog(onDismissRequest = { confirmDeleteAll = false },
        title = { Text("Permanently delete all local incidents?") },
        text = { Text("This destroys the vault encryption key and deletes local records. It cannot recover a lost key or remove copies already exported to other apps. Source screenshots in your gallery are unaffected. This action cannot be undone.") },
        confirmButton = { TextButton(onClick = { confirmDeleteAll = false; model.deleteAll() }) { Text("Destroy key and delete all") } },
        dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } })
}

@Composable
fun SaveIncidentButton(model: IncidentViewModel, review: ReviewViewModel, response: ResponseViewModel) {
    var confirm by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    OutlinedButton(onClick = { confirm = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) { Text("Save as a local incident") }
    if (confirm) AlertDialog(onDismissRequest = { if (!model.busy) { confirm = false; title = "" } },
        title = { Text("Save this draft and exposure answers?") },
        text = {
            Column {
                Text("The message, current assessment and exposure answers will be encrypted on this device. Do not save passwords or OTPs. Device/key loss or uninstall can make cases unrecoverable. Nothing is sent to an authority.")
                if (!model.unlocked) Text("Unlock the Local incidents screen first, then return to this draft. Unlocking alone does not save it.")
                OutlinedTextField(value = title, onValueChange = { if (it.codePointCount(0, it.length) <= 120) title = it }, label = { Text("Incident title (up to 120 characters)") })
                model.error?.let { Text(vaultFailureText(it)) }
            }
        },
        confirmButton = { TextButton(enabled = model.unlocked && !model.busy && title.isNotBlank(), onClick = {
            model.save(title, review.state.text, review.state.review?.analysis, response.answers, review.state.source) {
                confirm = false; title = ""; review.discard(); response.reset(); response.page = Page.VAULT
            }
        }) { Text("Save encrypted incident") } },
        dismissButton = { TextButton(enabled = !model.busy, onClick = { confirm = false; title = "" }) { Text("Cancel") } })
}
fun vaultFailureText(failure: Failure): String = when (failure) {
    Failure.VAULT_LOCKED -> "The vault is locked. Set a secure device lock and authenticate again."
    Failure.KEY_UNAVAILABLE -> "The encryption key is unavailable. Existing data cannot be read; it has not been silently reset."
    Failure.CORRUPT_DATA, Failure.UNSUPPORTED_VERSION -> "This saved record could not be verified or uses an unsupported format. It has not been displayed."
    Failure.CANCELLED -> "Unlock was cancelled. Nothing was saved."
    Failure.CONFLICT -> "This record changed or conflicts with an earlier save. Reopen it before trying again."
    Failure.STORAGE_FULL -> "The device has insufficient storage. No other incident was removed."
    Failure.TOO_LARGE -> "This incident exceeds the supported storage limit."
    else -> "The local operation could not finish. Check your input or storage and try again."
}


@Composable
private fun IncidentEditor(model: IncidentViewModel, incident: IncidentSnapshot) {
    var title by remember { mutableStateOf(incident.title) }
    var notes by remember { mutableStateOf(incident.notes) }
    var reference by remember { mutableStateOf(incident.officialReference) }
    var exposure by remember { mutableStateOf(incident.exposure) }
    var archive by remember { mutableStateOf(incident.status == IncidentStatus.ARCHIVED) }
    var eventNote by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    OutlinedTextField(title, { if (it.codePointCount(0, it.length) <= 120) title = it }, label = { Text("Local incident title") })
    OutlinedTextField(notes, { if (it.length <= 10000) notes = it }, label = { Text("Private local notes") })
    OutlinedTextField(reference, { if (it.length <= 200) reference = it }, label = { Text("Official reference (entered by you; not verified)") })
    Text("Update exposure answers. Each saved change adds a device-timestamped timeline event.")
    listOf("Clicked link" to exposure.clicked, "Shared secret" to exposure.secret,
        "Installed/remote access" to exposure.installed, "Paid" to exposure.paid).forEachIndexed { index, (label, value) ->
        Text(label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Answer.entries.forEach { answer ->
                FilterChip(selected = value == answer, onClick = {
                    exposure = when (index) {
                        0 -> exposure.copy(clicked = answer)
                        1 -> exposure.copy(secret = answer)
                        2 -> exposure.copy(installed = answer)
                        else -> exposure.copy(paid = answer)
                    }
                }, label = { Text(if (answer == Answer.UNKNOWN) "Not sure" else answer.name.lowercase().replaceFirstChar { it.uppercase() }) })
            }
        }
    }
    FilterChip(selected = archive, onClick = { archive = !archive }, label = { Text("Archived locally (keeps this incident)") })
    Button(onClick = { model.updateDetails(title, notes, reference, exposure, archive) }, enabled = !model.busy && title.isNotBlank()) { Text("Save detail changes") }
    Text("Timeline", style = MaterialTheme.typography.titleLarge)
    Text("Times below are when this device recorded an event. Statements in notes are user-reported, not independently verified. The saved assessment version is retained.")
    incident.events.forEach { event -> Text("${java.time.Instant.ofEpochMilli(event.at)} — ${event.type.name.lowercase().replace('_', ' ')}${if (event.note.isEmpty()) "" else ": ${event.note}"}") }
    OutlinedTextField(eventNote, { if (it.length <= 10000) eventNote = it }, label = { Text("Append a user-reported timeline note") })
    OutlinedButton(onClick = { model.appendEvent(eventNote) }, enabled = !model.busy && eventNote.isNotBlank()) { Text("Append note") }
    OutlinedButton(onClick = { confirmDelete = true }, enabled = !model.busy) { Text("Delete this incident") }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this local incident?") },
        text = { Text("Archive keeps the incident; deletion removes its local record and key reference. Exported copies and source screenshots cannot be recalled or removed. Deletion cannot be undone.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; model.deleteSelected() }) { Text("Delete permanently") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
}
