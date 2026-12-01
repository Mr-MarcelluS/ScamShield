package org.scamshield.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Failures carry no input text, provider exceptions, credentials or file paths. */
enum class Failure {
    EMPTY_INPUT, TOO_LARGE, INVALID_INPUT, UNSUPPORTED_VERSION, INVALID_CONTRACT,
    VAULT_LOCKED, NOT_FOUND, CORRUPT_DATA, KEY_UNAVAILABLE, CONFLICT, STORAGE_FULL,
    IO_FAILURE, CANCELLED
}
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Error(val failure: Failure) : Outcome<Nothing>
}

@Serializable enum class Band { HIGH_CONCERN, CAUTION, NO_SIGNALS, UNASSESSED }
@Serializable enum class Coverage { SUPPORTED, LIMITED, UNSUPPORTED }
@Serializable enum class Category { SECRET_REQUEST, INSTALL_REQUEST, PRESSURE, PAYMENT_REQUEST, URL_STRUCTURE }
@Serializable enum class ContentSource { PASTE, SHARE, OCR }
@Serializable enum class Answer { YES, NO, UNKNOWN }
@Serializable enum class IncidentStatus { OPEN, ARCHIVED }
@Serializable enum class EventType { CREATED, EVIDENCE_ADDED, EXPOSURE_CHANGED, ACTION_RECORDED, NOTE }
@Serializable enum class GuidanceId {
    financial_loss, account_exposure, device_exposure, verify_independently,
    suspected_communication, clarify_exposure, other_cybercrime
}

@Serializable
data class ExposureAnswers(
    val clicked: Answer = Answer.UNKNOWN,
    val secret: Answer = Answer.UNKNOWN,
    val installed: Answer = Answer.UNKNOWN,
    val paid: Answer = Answer.UNKNOWN
) {
    fun hasUnknown(): Boolean = listOf(clicked, secret, installed, paid).any { it == Answer.UNKNOWN }
}

data class AnalysisInput(
    val text: String,
    val declaredLanguage: String = "en",
    val source: ContentSource = ContentSource.PASTE,
    val rulesVersion: String = "rules-1"
) {
    fun failure(): Failure? = when {
        text.isBlank() -> Failure.EMPTY_INPUT
        text.codePointCount(0, text.length) > InputLimits.MAX_TEXT_CODE_POINTS -> Failure.TOO_LARGE
        !validUnicode(text) -> Failure.INVALID_INPUT
        rulesVersion != "rules-1" -> Failure.UNSUPPORTED_VERSION
        else -> null
    }
}

internal fun validUnicode(text: String): Boolean {
    var index = 0
    while (index < text.length) {
        val c = text[index++]
        if (c.isHighSurrogate()) {
            if (index == text.length || !text[index++].isLowSurrogate()) return false
        } else if (c.isLowSurrogate()) return false
    }
    return true
}

@Serializable
data class Indicator(
    val id: String,
    val category: Category,
    val startUtf16: Int,
    val endUtf16: Int,
    val explanationKey: String
) {
    init {
        require(id.isNotBlank() && explanationKey.isNotBlank())
        require(startUtf16 >= 0 && endUtf16 > startUtf16 && endUtf16 <= 40_000)
    }
    fun matchesBounds(text: String): Boolean = endUtf16 <= text.length &&
        (startUtf16 == 0 || !text[startUtf16].isLowSurrogate()) &&
        (endUtf16 == text.length || !text[endUtf16].isLowSurrogate())
}

@Serializable
data class AnalysisResult(
    val schemaVersion: Int,
    val rulesVersion: String,
    val band: Band,
    val coverage: Coverage,
    val indicators: List<Indicator>,
    val limitations: List<String>
) {
    init {
        require(schemaVersion == 1 && rulesVersion.isNotBlank())
        require(indicators.size <= 64 && indicators.map { it.id }.distinct().size == indicators.size)
        require(limitations.isNotEmpty() && limitations.all { it.isNotBlank() })
        require(coverage != Coverage.UNSUPPORTED || (band == Band.UNASSESSED && indicators.isEmpty()))
        require(band != Band.NO_SIGNALS || (coverage == Coverage.SUPPORTED && indicators.isEmpty()))
        require(band !in listOf(Band.HIGH_CONCERN, Band.CAUTION) || indicators.isNotEmpty())
    }
    fun matchesText(text: String): Boolean = validUnicode(text) && indicators.all { it.matchesBounds(text) }
}

/** Strict v1 interchange; parsing failure never returns a raw exception to the caller. */
object ContractJson {
    val format = Json { encodeDefaults = true; ignoreUnknownKeys = false; isLenient = false }
    fun decodeAnalysis(raw: String, reviewedText: String? = null): Outcome<AnalysisResult> {
        if (raw.length > 256_000) return Outcome.Error(Failure.TOO_LARGE)
        return try {
            val element = format.parseToJsonElement(raw)
            val fields = element.jsonObject
            if (fields["schemaVersion"]?.jsonPrimitive?.isString == true) return Outcome.Error(Failure.INVALID_CONTRACT)
            fields["indicators"]?.jsonArray?.forEach { indicator ->
                for (key in listOf("startUtf16", "endUtf16")) {
                    if (indicator.jsonObject[key]?.jsonPrimitive?.isString == true) return Outcome.Error(Failure.INVALID_CONTRACT)
                }
            }
            val version = fields["schemaVersion"]?.jsonPrimitive?.intOrNull
            if (version != null && version != 1) return Outcome.Error(Failure.UNSUPPORTED_VERSION)
            val result = format.decodeFromJsonElement(AnalysisResult.serializer(), element)
            if (reviewedText != null && !result.matchesText(reviewedText)) Outcome.Error(Failure.INVALID_CONTRACT)
            else Outcome.Success(result)
        } catch (_: IllegalArgumentException) {
            Outcome.Error(Failure.INVALID_CONTRACT)
        }
    }
    fun encodeAnalysis(result: AnalysisResult): String = format.encodeToString(AnalysisResult.serializer(), result)
}

private val uuidPattern = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
fun isIncidentId(value: String): Boolean = uuidPattern.matches(value)

@Serializable
data class TimelineEvent(val id: String, val type: EventType, val at: Long, val note: String = "") {
    init { require(isIncidentId(id) && at >= 0 && note.length <= 10_000 && validUnicode(note)) }
}

@Serializable
data class IncidentSnapshot(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val status: IncidentStatus = IncidentStatus.OPEN,
    val text: String = "",
    val assessment: AnalysisResult? = null,
    val exposure: ExposureAnswers = ExposureAnswers(),
    val events: List<TimelineEvent> = emptyList(),
    val notes: String = "",
    val officialReference: String = "",
    val contentSource: ContentSource = ContentSource.PASTE
) {
    init {
        require(isIncidentId(id) && createdAt >= 0 && updatedAt >= createdAt)
        require(title.isNotBlank() && title.codePointCount(0, title.length) <= 120 && validUnicode(title))
        require(text.codePointCount(0, text.length) <= 20_000 && validUnicode(text))
        require(assessment?.matchesText(text) != false)
        require(notes.length <= 10_000 && officialReference.length <= 200)
        require(validUnicode(notes) && validUnicode(officialReference))
        require(events.size <= 1000 && events.map { it.id }.distinct().size == events.size)
    }
}

data class CreateIncidentCommand(val snapshot: IncidentSnapshot)
data class IncidentPage(val incidents: List<IncidentSnapshot>, val nextCursor: String?)
interface IncidentRepository {
    fun create(command: CreateIncidentCommand): Outcome<IncidentSnapshot>
    fun get(id: String): Outcome<IncidentSnapshot>
    fun list(cursor: String? = null, limit: Int = 50): Outcome<IncidentPage>
    fun update(snapshot: IncidentSnapshot): Outcome<IncidentSnapshot>
    fun delete(id: String): Outcome<Unit>
}
