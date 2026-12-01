package org.scamshield.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import org.junit.Test
import java.io.File
import kotlin.test.*

class ContractsTest {
    private fun fixtures(): JsonArray = Json.parseToJsonElement(File("../contracts/analysis.examples.json").readText()).jsonArray

    @Test fun allSharedFixturesRoundTrip() {
        for (fixture in fixtures()) {
            val parsed = assertIs<Outcome.Success<AnalysisResult>>(ContractJson.decodeAnalysis(fixture.toString())).value
            assertEquals(fixture, Json.parseToJsonElement(ContractJson.encodeAnalysis(parsed)))
        }
    }
    @Test fun unknownVersionAndMissingFieldsAreDifferentFailures() {
        val raw = fixtures()[1].toString()
        assertEquals(Outcome.Error(Failure.UNSUPPORTED_VERSION), ContractJson.decodeAnalysis(raw.replace("\"schemaVersion\":1", "\"schemaVersion\":2")))
        assertEquals(Outcome.Error(Failure.INVALID_CONTRACT), ContractJson.decodeAnalysis("{}"))
        assertEquals(Outcome.Error(Failure.INVALID_CONTRACT), ContractJson.decodeAnalysis("[]"))
        assertEquals(Outcome.Error(Failure.INVALID_CONTRACT), ContractJson.decodeAnalysis(raw.replace("NO_SIGNALS", "SAFE")))
    }
    @Test fun unsupportedAndNoSignalsInvariantsAreEnforced() {
        val raw = fixtures()[1].toString().replace("SUPPORTED", "UNSUPPORTED")
        assertEquals(Outcome.Error(Failure.INVALID_CONTRACT), ContractJson.decodeAnalysis(raw))
        assertFailsWith<IllegalArgumentException> { AnalysisResult(1, "v1", Band.HIGH_CONCERN, Coverage.SUPPORTED, emptyList(), listOf("limits")) }
    }
    @Test fun spansCannotSplitEmojiOrExceedReviewedText() {
        val result = AnalysisResult(1, "v1", Band.CAUTION, Coverage.SUPPORTED,
            listOf(Indicator("i", Category.PRESSURE, 1, 3, "pressure")), listOf("limits"))
        assertFalse(result.matchesText("😀abc"))
        assertFalse(result.matchesText("a"))
        assertTrue(result.copy(indicators = listOf(Indicator("i", Category.PRESSURE, 2, 5, "pressure"))).matchesText("😀abc"))
    }
    @Test fun malformedUnicodeAndCodePointBoundaries() {
        assertEquals(Failure.INVALID_INPUT, AnalysisInput("x\uD800").failure())
        assertEquals(Failure.EMPTY_INPUT, AnalysisInput(" \n").failure())
        assertNull(AnalysisInput("😀".repeat(20_000)).failure())
        assertEquals(Failure.TOO_LARGE, AnalysisInput("😀".repeat(20_001)).failure())
        assertEquals(Failure.UNSUPPORTED_VERSION, AnalysisInput("text", rulesVersion = "future").failure())
    }
    @Test fun defaultsPreserveUnknownExposure() {
        assertEquals(Answer.UNKNOWN, ExposureAnswers().paid)
        assertTrue(ExposureAnswers().hasUnknown())
    }
    @Test fun incidentSourceRoundTripsAndOlderPayloadDefaultsRemainReadable() {
        val snapshot = IncidentSnapshot("00000000-0000-0000-0000-000000000001", "derived", 1, 1, contentSource = ContentSource.OCR)
        val raw = ContractJson.format.encodeToString(IncidentSnapshot.serializer(), snapshot)
        assertEquals(ContentSource.OCR, ContractJson.format.decodeFromString(IncidentSnapshot.serializer(), raw).contentSource)
        val older = raw.replace(",\"contentSource\":\"OCR\"", "")
        assertEquals(ContentSource.PASTE, ContractJson.format.decodeFromString(IncidentSnapshot.serializer(), older).contentSource)
    }
    @Test fun incidentRejectsBadIdentityTimeAndAssessment() {
        assertFailsWith<IllegalArgumentException> { IncidentSnapshot("../other", "title", 0, 0) }
        assertFailsWith<IllegalArgumentException> { IncidentSnapshot("00000000-0000-0000-0000-000000000001", "title", 2, 1) }
        assertFailsWith<IllegalArgumentException> { IncidentSnapshot("00000000-0000-0000-0000-000000000001", " ", 0, 0) }
    }
    @Test fun quotedNumbersDoNotBypassSchemaTypes() {
        val raw = fixtures()[0].toString()
        assertEquals(Outcome.Error(Failure.INVALID_CONTRACT), ContractJson.decodeAnalysis(raw.replace("\"schemaVersion\":1", "\"schemaVersion\":\"1\"")))
        assertEquals(Outcome.Error(Failure.INVALID_CONTRACT), ContractJson.decodeAnalysis(raw.replace("\"startUtf16\":0", "\"startUtf16\":\"0\"")))
    }
    @Test fun parserBoundsAndUnknownProperties() {
        assertEquals(Outcome.Error(Failure.TOO_LARGE), ContractJson.decodeAnalysis(" ".repeat(256_001)))
        val raw = fixtures()[1].toString().replaceFirst("{", "{\"private\":\"secret\",")
        assertEquals(Outcome.Error(Failure.INVALID_CONTRACT), ContractJson.decodeAnalysis(raw))
    }
}
