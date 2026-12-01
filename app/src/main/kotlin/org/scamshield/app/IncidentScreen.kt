package org.scamshield.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import org.scamshield.core.*

@Composable
fun VaultContent(model: IncidentViewModel, authenticate: () -> Unit) {
    Text("Local incidents", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text("Cases stay on this installation. Uninstalling, losing the device or losing its encryption key can permanently remove access. No cloud recovery is available.")
    model.error?.let { Text(vaultFailureText(it), color = MaterialTheme.colorScheme.error) }
    if (!model.unlocked) {
        Button(onClick = authenticate, enabled = !model.busy) { Text("Set up or unlock with device credential") }
        Text("A secure device screen lock is required. Unlocking does not save your current draft.")
    } else {
        OutlinedButton(onClick = model::lock) { Text("Lock vault") }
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
            Text(selected.text)
            selected.assessment?.let { Text("Saved assessment: ${bandText(it.band)} (${it.rulesVersion})") }
            Text("Exposure: opened link ${selected.exposure.clicked}; shared secret ${selected.exposure.secret}; installed/remote access ${selected.exposure.installed}; paid ${selected.exposure.paid}.")
            OutlinedButton(onClick = model::backToList) { Text("Back to incidents") }
        }
    }
    if (model.busy) Text("Working locally…")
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
            model.save(title, review.state.text, review.state.review?.analysis, response.answers) {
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
