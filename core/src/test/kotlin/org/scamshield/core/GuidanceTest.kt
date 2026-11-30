package org.scamshield.core

import java.io.File
import java.time.LocalDate
import org.junit.Test
import kotlin.test.*

class GuidanceTest {
    private val today = LocalDate.of(2026, 11, 30)
    private val raw = File("../contracts/guidance.json").readText()
    private val catalog get() = assertIs<Outcome.Success<GuidanceCatalog>>(GuidanceCatalog.decode(raw, today)).value
    @Test fun all81CombinationsKeepUrgencyIndependentOfAnalysis() {
        var count = 0
        for (clicked in Answer.entries) for (secret in Answer.entries) for (installed in Answer.entries) for (paid in Answer.entries) {
            val answers = ExposureAnswers(clicked, secret, installed, paid)
            val result = catalog.route(answers, today)
            val ids = result.actions.map { it.id }
            assertEquals(paid == Answer.YES, GuidanceId.financial_loss in ids)
            if (paid == Answer.YES) {
                assertEquals(GuidanceId.financial_loss, ids.first())
                assertTrue(result.actions.first().destinations.containsAll(listOf("tel:1930", "https://cybercrime.gov.in/")))
            }
            assertEquals(secret == Answer.YES, GuidanceId.account_exposure in ids)
            assertEquals(installed == Answer.YES, GuidanceId.device_exposure in ids)
            assertEquals(answers.hasUnknown(), GuidanceId.clarify_exposure in ids)
            assertEquals(paid != Answer.YES, GuidanceId.suspected_communication in ids)
            assertTrue(ids.containsAll(listOf(GuidanceId.verify_independently, GuidanceId.other_cybercrime)))
            count++
        }
        assertEquals(81, count)
    }
    @Test fun staleAndDraftCatalogSuppressProceduralCopyButRetainUrgentHelp() {
        val action = catalog.actions.first { it.id == GuidanceId.financial_loss }
        val reviewed = catalog.copy(status = "reviewed", reviewer = "Independent test reviewer", reviewedAt = today.toString(), liveCheckedAt = today.toString(),
            actions = catalog.actions.map { if (it.id == action.id) it.copy(steps = listOf("Synthetic procedure must not survive stale review")) else it })
        assertNull(reviewed.route(ExposureAnswers(paid = Answer.YES), today.plusDays(90)).notice)
        val stale = reviewed.route(ExposureAnswers(paid = Answer.YES), today.plusDays(91))
        assertNotNull(stale.notice)
        assertFalse(stale.actions.first().steps.any { it.contains("Synthetic procedure") })
        assertTrue(stale.actions.first().steps.any { it.contains("1930") })
        assertNotNull(catalog.route(ExposureAnswers(), today).notice)
    }
    @Test fun malformedUpdateFallsBackToBundledCatalog() {
        assertEquals(catalog, GuidanceCatalog.select(catalog, "{}", today))
        assertEquals(catalog, GuidanceCatalog.select(catalog, raw.replace("tel:1930", "tel:1930,1234"), today))
    }
    @Test fun alteredTriggersDestinationsAndPrioritiesAreRejected() {
        for (changed in listOf(raw.replace("paid_yes", "always"), raw.replace("https://cybercrime.gov.in/", "https://cybercrime.gov.in/?message=private"), raw.replace("\"priority\": 0", "\"priority\": 9"))) {
            assertIs<Outcome.Error>(GuidanceCatalog.decode(changed, today))
        }
    }
    @Test fun malformedDateAndQuotedPriorityFailClosed() {
        assertIs<Outcome.Error>(GuidanceCatalog.decode(raw.replace("2026-11-25", "2026-02-30"), today))
        assertIs<Outcome.Error>(GuidanceCatalog.decode(raw.replace("\"priority\": 0", "\"priority\": \"0\""), today))
    }
    @Test fun datesAndReviewEvidenceAreValidated() {
        assertIs<Outcome.Error>(GuidanceCatalog.decode(raw.replace("2026-11-25", "2027-01-01"), today))
        assertIs<Outcome.Error>(GuidanceCatalog.decode(raw.replace("draft-requires-team-review-and-live-route-check", "reviewed"), today))
        val oldLive = catalog.copy(status = "reviewed", reviewer = "Test reviewer", reviewedAt = today.toString(), liveCheckedAt = "2026-01-01")
        assertNotNull(oldLive.route(ExposureAnswers(), today).notice)
    }
}
