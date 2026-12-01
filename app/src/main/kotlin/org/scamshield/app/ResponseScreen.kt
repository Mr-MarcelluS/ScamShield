package org.scamshield.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.scamshield.core.*

object ExternalRoute {
    fun open(context: Context, destination: String): Boolean {
        if (destination !in GuidanceCatalog.allowedDestinations) return false
        return try {
            val action = if (destination == "tel:1930") Intent.ACTION_DIAL else Intent.ACTION_VIEW
            context.startActivity(Intent(action, Uri.parse(destination)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) { false }
        catch (_: SecurityException) { false }
    }
}

@Composable
fun ExposureContent(model: ResponseViewModel) {
    Text("What happened?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text("You can get help without reviewing or saving a message. Answer only what happened; never enter an actual password or OTP.")
    Button(onClick = model::financialHelp, modifier = Modifier.fillMaxWidth()) { Text("I lost money — urgent help") }
    val questions = listOf(
        Triple("clicked", "Did you open a link?", model.answers.clicked),
        Triple("secret", "Did you share an OTP, password or account secret?", model.answers.secret),
        Triple("installed", "Did you install an app or allow remote access?", model.answers.installed),
        Triple("paid", "Did you send or lose money?", model.answers.paid)
    )
    questions.forEach { (kind, question, current) ->
        Text(question, style = MaterialTheme.typography.titleMedium)
        Column(Modifier.selectableGroup()) {
            Answer.entries.forEach { answer ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("${kind}_${answer.name}")
                    .selectable(current == answer, role = Role.RadioButton, onClick = { model.answer(kind, answer) })) {
                    RadioButton(selected = current == answer, onClick = null)
                    Text(when (answer) { Answer.YES -> "Yes"; Answer.NO -> "No"; Answer.UNKNOWN -> "Not sure" }, Modifier.padding(top = 12.dp))
                }
            }
        }
    }
    Text("Answers are kept only in memory until an explicit incident save. Changing answers resets session step progress.")
    Button(onClick = { model.page = Page.GUIDANCE }, modifier = Modifier.fillMaxWidth()) { Text("Show next steps") }
}

@Composable
fun GuidanceContent(model: ResponseViewModel) {
    val context = LocalContext.current
    var externalError by remember { mutableStateOf(false) }
    val plan = model.plan()
    Text("Next steps", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    if (plan == null) {
        Text(if (model.loadFailed) "The guidance catalog could not be validated. Check your device date or use the broad urgent routes below." else "Loading guidance. Urgent help is available below.")
        Text("For financial cyber fraud, contact your bank through independently verified channels and call 1930 or use the official cybercrime portal. Do not wait to collect evidence; recovery is not guaranteed.")
        listOf("tel:1930", "https://cybercrime.gov.in/").forEach { destination ->
            DestinationButton(destination) { externalError = !ExternalRoute.open(context, destination) }
        }
    } else {
        plan.notice?.let { Text(it) }
        Text("Catalog ${plan.version}; review date ${plan.reviewedAt}. Steps marked done are your own session records, not official case status.")
        plan.actions.forEach { action ->
            Card(Modifier.fillMaxWidth().testTag("guidance_${action.id.name}")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(action.title, style = MaterialTheme.typography.titleLarge)
                    action.steps.forEach { Text(it) }
                    action.destinations.forEach { destination ->
                        DestinationButton(destination) { externalError = !ExternalRoute.open(context, destination) }
                    }
                    action.sources.forEach { Text("Source: $it", style = MaterialTheme.typography.bodySmall) }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = action.id in model.completedActions,
                        role = Role.Checkbox, onValueChange = { model.markDone(action.id) })) {
                        Checkbox(checked = action.id in model.completedActions, onCheckedChange = null)
                        Text("I completed this step (session only)", Modifier.padding(top = 10.dp))
                    }
                }
            }
        }
    }
    if (externalError) Text("An external app could not be opened. Use independently verified official channels.", color = MaterialTheme.colorScheme.error)
    OutlinedButton(onClick = { model.page = Page.EXPOSURE }, modifier = Modifier.fillMaxWidth()) { Text("Change answers") }
}

@Composable
private fun DestinationButton(destination: String, open: () -> Unit) {
    OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth()) {
        Text(when (destination) {
            "tel:1930" -> "Open dialer: 1930"
            "https://cybercrime.gov.in/" -> "Open official cybercrime portal"
            else -> "Open Sanchar Saathi"
        })
    }
}
