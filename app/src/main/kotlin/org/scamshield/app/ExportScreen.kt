package org.scamshield.app

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.scamshield.data.ReviewedExporter

@Composable
fun ExportContent(model: ExportViewModel, launch: (Intent) -> Unit, close: () -> Unit) {
    var acknowledged by remember(model.prepared?.token) { mutableStateOf(false) }
    Text("Review an export", style = MaterialTheme.typography.headlineSmall)
    Text(ReviewedExporter.WARNING)
    model.error?.let { Text(if (it == org.scamshield.core.Failure.NOT_FOUND) "This export expired or its selection is no longer available. Cancel and prepare a new preview." else vaultFailureText(it), color = MaterialTheme.colorScheme.error) }
    val snapshot = model.incident
    if (snapshot == null) { Text("Unlock and select an incident first."); return }
    val prepared = model.prepared
    if (prepared == null) {
        Text("Default: summary and manifest only. Private fields and original images require your explicit selection. Edit/redact the summary below before preparing it.")
        OutlinedTextField(value = model.summary, onValueChange = model::edit, enabled = !model.busy,
            label = { Text("Exact summary text to include") }, modifier = Modifier.fillMaxWidth(), minLines = 6)
        OutlinedButton(onClick = { model.edit(model.summary + "\n\nUser-selected message/transcription:\n" + snapshot.text) }, enabled = !model.busy) { Text("Add message text for editing") }
        OutlinedButton(onClick = { model.edit(model.summary + "\n\nUser-selected private notes:\n" + snapshot.notes) }, enabled = !model.busy) { Text("Add notes for editing") }
        OutlinedButton(onClick = { model.edit(model.summary + "\n\nUser-entered official reference (unverified):\n" + snapshot.officialReference) }, enabled = !model.busy) { Text("Add reference for editing") }
        Text("Originals are NOT redacted. Omit an image if it contains information you do not want to disclose.")
        model.entries.forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = item.id in model.selected,
                enabled = !model.busy, role = Role.Checkbox, onValueChange = { model.select(item.id) })) {
                Checkbox(checked = item.id in model.selected, onCheckedChange = null)
                Text("Include original ${index + 1}: ${item.mime}, ${item.size} bytes, imported ${java.time.Instant.ofEpochMilli(item.importedAt)}")
            }
        }
        Button(onClick = model::prepare, enabled = !model.busy && model.summary.isNotBlank() && model.error != org.scamshield.core.Failure.TOO_LARGE) { Text("Prepare exact export preview") }
    } else {
        Text("Exact included summary (derived):")
        Text(prepared.summaryText)
        Text("summary.txt — ${prepared.manifest.summary.bytes} bytes; SHA-256 ${prepared.manifest.summary.sha256}")
        Text("manifest.json — schema ${prepared.manifest.schemaVersion}; incident ${prepared.manifest.incidentId}; assessment versions ${prepared.manifest.assessmentVersions.joinToString()}")
        if (prepared.manifest.evidence.isEmpty()) Text("No original images included.")
        prepared.manifest.evidence.forEach { file -> Text("${file.filename} — ORIGINAL, unredacted; ${file.bytes} bytes; SHA-256 ${file.sha256}") }
        Text("A temporary private ZIP is ready. New reads expire after at most 15 minutes or earlier on cancellation, locking or restart. Recipient copies and already-open files cannot be recalled.")
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(acknowledged, role = Role.Checkbox, onValueChange = { acknowledged = it })) {
            Checkbox(checked = acknowledged, onCheckedChange = null)
            Text("I reviewed the exact contents and understand the disclosure warning.")
        }
        Button(onClick = { model.share(launch) }, enabled = acknowledged && !model.busy) { Text("Open share chooser") }
        if (model.shared) Text("Share chooser opened. Delivery to a recipient has not been verified.")
    }
    if (model.busy) Text("Preparing locally…")
    OutlinedButton(onClick = { model.clear(); close() }) { Text("Cancel and remove temporary export") }
}
