package org.scamshield.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import org.scamshield.core.Failure

@Composable
fun ImageContent(model: ImageViewModel, incidentId: String?, incidentTitle: String?, pick: () -> Unit, allowSavedPreview: Boolean = true, confirmText: (String) -> Unit, refresh: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Text("Selected screenshot", style = MaterialTheme.typography.titleLarge)
    Text("Choose one PNG/JPEG. Up to 10MiB and 20 megapixels; no broad gallery permission. Previewing does not save an original.")
    OutlinedButton(onClick = pick, enabled = !model.busy) { Text("Choose screenshot") }
    model.error?.let { error -> Text(when (error) {
        Failure.TOO_LARGE -> "Image or vault limit reached: 10MiB/20MP per image, 25 items per case, 250MiB encrypted originals in total."
        Failure.EMPTY_INPUT -> "No readable Latin text was found. Type a corrected transcription or use manual message entry."
        Failure.INVALID_INPUT -> "Use one valid, non-animated PNG or JPEG from the system picker. This image was not accepted."
        Failure.IO_FAILURE -> "The selected image could not be read or stored. Its provider may have revoked access. Try selecting it again."
        else -> vaultFailureText(error)
    }, color = MaterialTheme.colorScheme.error) }
    if (model.busy) Text("Processing locally…")
    model.preview?.takeIf { model.draft || allowSavedPreview }?.let { bitmap ->
        Text(if (model.draft) "Unsaved preview — original bytes are kept only in memory." else "Saved original — displayed as a reduced preview; stored bytes are unchanged.")
        Text(model.description)
        Image(bitmap.asImageBitmap(), contentDescription = "Selected screenshot preview; may contain private information", modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp))
        OutlinedButton(onClick = model::recognize, enabled = !model.busy) { Text("Extract Latin text offline") }
        if (model.ocrAttempted) {
            Text("Derived text from bundled Latin OCR. It may omit words, mix scripts or misread numbers. Check and correct it against the original before confirming. This never changes stored original bytes.")
            OutlinedTextField(value = model.ocrText, onValueChange = model::correctOcr, enabled = !model.busy, label = { Text("Corrected OCR transcription") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Button(onClick = { confirmText(model.ocrText) }, enabled = !model.busy && model.ocrText.isNotBlank() && model.error != Failure.TOO_LARGE) { Text("Confirm transcription for local review") }
        }
        OutlinedButton(onClick = model::discardPreview, enabled = !model.busy) { Text("Discard preview") }
        if (model.draft) {
            if (incidentId == null) Text("Open or explicitly save an incident under Local incidents, then attach this preview there.")
            else Button(onClick = { confirm = true }, enabled = !model.busy) { Text("Attach original to $incidentTitle") }
        }
    }
    if (incidentId != null) {
        LaunchedEffect(incidentId) { model.load(incidentId) }
        OutlinedButton(onClick = { model.load(incidentId) }, enabled = !model.busy) { Text("Refresh saved originals") }
        Text("Saved originals: ${model.entries.size}")
        model.entries.forEachIndexed { index, item ->
            OutlinedButton(onClick = { model.view(incidentId, item.id) }, enabled = !model.busy) { Text("View original ${index + 1} (${item.mime}, ${item.size} bytes)") }
            Text("SHA-256: ${item.originalSha256}", style = MaterialTheme.typography.bodySmall)
        }
    }
    if (confirm && incidentId != null) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("Keep the original screenshot in this incident?") },
        text = { Text("The exact original bytes, including any embedded metadata or visible secrets, will be encrypted in ‘$incidentTitle’. Corrections do not change this original. The source image stays in its original app or gallery. A digest proves byte equality, not authenticity.") },
        confirmButton = { TextButton(onClick = { confirm = false; model.save(incidentId, refresh) }, enabled = !model.busy) { Text("Save original encrypted") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}
