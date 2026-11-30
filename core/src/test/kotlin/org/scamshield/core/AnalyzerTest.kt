package org.scamshield.core

import org.junit.Test
import kotlin.test.*

class AnalyzerTest {
    private val analyzer = Analyzer()
    private fun analyze(text: String, language: String = "en") =
        assertIs<Outcome.Success<AnalysisResult>>(analyzer.analyze(AnalysisInput(text, language))).value

    @Test fun explicitRequestsProduceExplanationsWithOriginalSpans() {
        val text = "😀 Please SEND your OTP to confirm."
        val result = analyze(text)
        assertEquals(Band.HIGH_CONCERN, result.band)
        val indicator = result.indicators.single()
        assertEquals("SEND your OTP", text.substring(indicator.startUtf16, indicator.endUtf16))
        assertTrue(result.matchesText(text))
        assertEquals("rules-1", result.rulesVersion)
    }
    @Test fun safetyAdviceIsNotASecretRequest() {
        for (text in listOf("Never share your OTP", "Do not send your password", "Your bank will never ask you to share your OTP", "Don't provide your PIN", "Avoid sharing your password")) {
            assertEquals(Band.NO_SIGNALS, analyze(text).band, text)
        }
    }
    @Test fun warningsDoNotSuppressSeparateMaliciousRequests() {
        assertEquals(Band.HIGH_CONCERN, analyze("Never share your password. Send your OTP now.").band)
        assertEquals(Band.HIGH_CONCERN, analyze("Do not wait: send your OTP now.").band)
        assertEquals(Band.HIGH_CONCERN, analyze("Never share your OTP but send your password.").band)
    }
    @Test fun benignAlertsAndIsolatedPressureRemainDistinct() {
        assertEquals(Band.NO_SIGNALS, analyze("Your payment was received. Meeting at ten.").band)
        assertEquals(Band.CAUTION, analyze("Urgent meeting today.").band)
        assertEquals(Band.HIGH_CONCERN, analyze("Urgent: pay the registration fee.").band)
        assertEquals(Band.CAUTION, analyze("Pay the delivery fee.").band)
    }
    @Test fun apkRequestIsExplainedWithoutExecutingAnything() {
        val result = analyze("Install the attached update.apk")
        assertEquals(Band.HIGH_CONCERN, result.band)
        assertEquals(Category.INSTALL_REQUEST, result.indicators.single().category)
        assertEquals(Band.NO_SIGNALS, analyze("Do not install this APK").band)
    }
    @Test fun unsupportedAndMixedScriptNeverBecomeSafe() {
        assertEquals(Band.UNASSESSED, analyze("నమూనా సందేశం").band)
        assertEquals(Coverage.UNSUPPORTED, analyze("send your password", "es").coverage)
        val mixed = analyze("Meeting नमूना")
        assertEquals(Coverage.LIMITED, mixed.coverage)
        assertEquals(Band.UNASSESSED, mixed.band)
        assertEquals(Band.HIGH_CONCERN, analyze("नमूना send your OTP").band)
    }
    @Test fun hiddenCharactersLimitCoverage() {
        val result = analyze("send your o\u200Btp")
        assertEquals(Coverage.LIMITED, result.coverage)
        assertEquals(Band.UNASSESSED, result.band)
    }
    @Test(timeout = 2000) fun repetitionsAreBoundedAndDoNotAccumulateSeverity() {
        val text = "send your OTP. ".repeat(1000)
        val result = analyze(text)
        assertEquals(1, result.indicators.size)
        assertEquals(result, analyze(text))
        assertEquals(Band.NO_SIGNALS, analyze("x".repeat(20_000)).band)
    }
    @Test fun validationReturnsTypedFailures() {
        assertEquals(Outcome.Error(Failure.EMPTY_INPUT), analyzer.analyze(AnalysisInput("")))
        assertEquals(Outcome.Error(Failure.TOO_LARGE), analyzer.analyze(AnalysisInput("x".repeat(20_001))))
    }
}
