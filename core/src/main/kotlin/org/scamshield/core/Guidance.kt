package org.scamshield.core

import java.time.DateTimeException
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class GuidanceAction(val id: GuidanceId, val trigger: String, val priority: Int,
    val title: String, val steps: List<String>, val destinations: List<String>, val sources: List<String>,
    val editorialNote: String? = null)
@Serializable
data class GuidanceCatalog(val schemaVersion: Int, val version: String, val reviewedAt: String,
    val status: String, val actions: List<GuidanceAction>, val reviewer: String? = null, val liveCheckedAt: String? = null) {
    fun validate(today: LocalDate) {
        require(schemaVersion == 1 && version.isNotBlank())
        val reviewed = LocalDate.parse(reviewedAt)
        require(!reviewed.isAfter(today))
        require(status in setOf("reviewed", "draft-requires-team-review-and-live-route-check"))
        if (status == "reviewed") {
            require(!reviewer.isNullOrBlank() && liveCheckedAt != null)
            require(!LocalDate.parse(liveCheckedAt).isAfter(reviewed))
        }
        require(actions.size == GuidanceId.entries.size && actions.map { it.id }.toSet() == GuidanceId.entries.toSet())
        val expected = mapOf(GuidanceId.financial_loss to "paid_yes", GuidanceId.account_exposure to "secret_yes",
            GuidanceId.device_exposure to "installed_yes", GuidanceId.verify_independently to "always",
            GuidanceId.suspected_communication to "paid_not_yes", GuidanceId.clarify_exposure to "any_unknown",
            GuidanceId.other_cybercrime to "always")
        actions.forEach {
            require(it.trigger == expected[it.id] && it.title.isNotBlank() && it.steps.isNotEmpty() && it.steps.all(String::isNotBlank))
            require(it.destinations.all { destination -> destination in allowedDestinations })
            require(it.priority in 0..10)
            require(if (it.id == GuidanceId.financial_loss) it.priority == 0 else it.priority > 0)
        }
        require(actions.first { it.id == GuidanceId.financial_loss }.destinations.toSet() == setOf("tel:1930", "https://cybercrime.gov.in/"))
    }
    fun route(answers: ExposureAnswers, today: LocalDate): GuidancePlan {
        validate(today)
        val stale = ChronoUnit.DAYS.between(LocalDate.parse(reviewedAt), today) > 90 ||
            (liveCheckedAt != null && ChronoUnit.DAYS.between(LocalDate.parse(liveCheckedAt), today) > 90)
        val limited = status != "reviewed" || stale
        val selected = actions.filter { action -> when (action.trigger) {
            "paid_yes" -> answers.paid == Answer.YES
            "paid_not_yes" -> answers.paid != Answer.YES
            "secret_yes" -> answers.secret == Answer.YES
            "installed_yes" -> answers.installed == Answer.YES
            "any_unknown" -> answers.hasUnknown()
            "always" -> true
            else -> false
        } }.sortedWith(compareBy<GuidanceAction> { it.priority }.thenBy { it.id.name })
        return GuidancePlan(version, selected.map { if (limited) it.copy(steps = broadSteps.getValue(it.id)) else it },
            when {
                status != "reviewed" -> "Guidance is awaiting independent review. Broad urgent help remains available."
                stale -> "Guidance was last checked over 90 days ago. Check current official procedures; broad urgent help remains available."
                else -> null
            }, reviewedAt)
    }
    companion object {
        val allowedDestinations = setOf("tel:1930", "https://cybercrime.gov.in/", "https://sancharsaathi.gov.in/")
        fun decode(raw: String, today: LocalDate): Outcome<GuidanceCatalog> {
            if (raw.length > 256_000) return Outcome.Error(Failure.TOO_LARGE)
            return try {
                val element = ContractJson.format.parseToJsonElement(raw)
                if (element.jsonObject["schemaVersion"]?.jsonPrimitive?.isString == true) return Outcome.Error(Failure.INVALID_CONTRACT)
                element.jsonObject["actions"]?.jsonArray?.forEach {
                    if (it.jsonObject["priority"]?.jsonPrimitive?.isString == true) return Outcome.Error(Failure.INVALID_CONTRACT)
                }
                val catalog = ContractJson.format.decodeFromJsonElement(serializer(), element)
                if (catalog.schemaVersion != 1) return Outcome.Error(Failure.UNSUPPORTED_VERSION)
                catalog.validate(today)
                Outcome.Success(catalog)
            } catch (_: IllegalArgumentException) { Outcome.Error(Failure.INVALID_CONTRACT) }
            catch (_: DateTimeException) { Outcome.Error(Failure.INVALID_CONTRACT) }
        }
        /** A bad optional replacement cannot overwrite a known-good bundled catalog. */
        fun select(bundled: GuidanceCatalog, replacement: String?, today: LocalDate): GuidanceCatalog {
            bundled.validate(today)
            return when (val parsed = replacement?.let { decode(it, today) }) {
                is Outcome.Success -> parsed.value
                else -> bundled
            }
        }
        private val broadSteps = mapOf(
            GuidanceId.financial_loss to listOf("Contact your bank through independently verified channels promptly.",
                "For financial cyber fraud, call 1930 or use the National Cyber Crime Reporting Portal. Do not wait to finish collecting evidence. Recovery is not guaranteed."),
            GuidanceId.account_exposure to listOf("Do not share more secrets. Contact the account provider through its official app or website, using a trusted device if needed."),
            GuidanceId.device_exposure to listOf("Avoid banking or account recovery on the affected device; use a trusted device for official help. This app cannot certify a device is clean."),
            GuidanceId.verify_independently to listOf("Verify through a separate official channel, not contact details in the suspicious message."),
            GuidanceId.suspected_communication to listOf("For suspected communications, consult the current Sanchar Saathi/Chakshu categories. Financial loss and cybercrime need the cybercrime pathway instead."),
            GuidanceId.clarify_exposure to listOf("If you are unsure, check whether money, secrets or device access were involved. Urgent help need not wait for analysis."),
            GuidanceId.other_cybercrime to listOf("For cybercrime concerns use the official National Cyber Crime Reporting Portal. This app does not submit a report for you.")
        )
    }
}
data class GuidancePlan(val version: String, val actions: List<GuidanceAction>, val notice: String?, val reviewedAt: String)
