package org.scamshield.core

import org.junit.Test
import kotlin.test.*

class UrlInspectorTest {
    private val inspector = UrlInspector()
    private fun inspect(text: String) = assertIs<Outcome.Success<UrlReport>>(inspector.inspect(text)).value
    private fun one(text: String) = inspect(text).findings.single()
    @Test fun hostIsActualAuthorityNotTheClaimedSuffixOrUserinfo() {
        val url = one("https://bank.example@attacker.invalid/login")
        assertEquals("attacker.invalid", url.host)
        assertTrue(UrlCue.USERINFO in url.cues)
        assertEquals("bank.example.attacker.invalid", one("https://bank.example.attacker.invalid/").host)
    }
    @Test fun punctuationAndEmojiPreserveOriginalSpans() {
        val text = "😀 Visit (https://example.invalid/a_(b))."
        val url = one(text)
        assertEquals("https://example.invalid/a_(b)", url.original)
        assertEquals(url.original, text.substring(url.startUtf16, url.endUtf16))
        assertFalse(url.defanged.contains("https:"))
        assertTrue(url.defanged.contains("[.]"))
    }
    @Test fun ipLiteralsAndPortsAreCuesNotReputation() {
        assertTrue(UrlCue.IP_LITERAL in one("http://127.0.0.1:8080/").cues)
        assertTrue(UrlCue.IP_LITERAL in one("https://[2001:db8::1]/").cues)
        assertTrue(UrlCue.UNUSUAL_PORT in one("https://example.invalid:8443").cues)
        for (raw in listOf("https://example.invalid:0", "https://example.invalid:65536", "https://example.invalid:", "http://999.0.0.1")) {
            assertTrue(UrlCue.MALFORMED in one(raw).cues, raw)
        }
    }
    @Test fun unicodeAndPunycodeAreExplicit() {
        assertTrue(UrlCue.INTERNATIONALIZED_HOST in one("https://bücher.example/").cues)
        assertEquals("xn--bcher-kva.example", one("https://bücher.example/").host)
        assertTrue(UrlCue.INTERNATIONALIZED_HOST in one("https://xn--bcher-kva.example/").cues)
    }
    @Test fun encodedSeparatorsAndExecutableSchemesAreNotNavigable() {
        assertTrue(UrlCue.ENCODED_AUTHORITY in one("https://bank.example%2F.attacker.invalid/").cues)
        for (raw in listOf("javascript:alert(1)", "file:///tmp/example", "intent://example", "data:text/plain,example")) {
            assertTrue(UrlCue.UNSUPPORTED_SCHEME in one(raw).cues, raw)
        }
    }
    @Test fun shortLinksRemainUnresolvedAndHttpsDoesNotMeanSafe() {
        assertEquals(setOf(UrlCue.SHORT_LINK_UNRESOLVED), one("https://bit.ly/fictional").cues)
        assertTrue(one("https://example.invalid/").cues.isEmpty())
    }
    @Test(timeout = 2000) fun boundedCandidatesAndLengths() {
        val report = inspect((1..25).joinToString(" ") { "https://example.invalid/$it" })
        assertEquals(20, report.findings.size)
        assertTrue(report.candidateLimitReached)
        assertTrue(UrlCue.TOO_LONG in one("https://example.invalid/" + "x".repeat(2100)).cues)
        assertTrue(inspect("x".repeat(20_000)).findings.isEmpty())
        assertEquals("https://example.invalid/", one("https://example.invalid/" + ")".repeat(19_000)).original)
    }
    @Test fun structuralCuesJoinAnalysisWithoutOverridingUnsupportedCoverage() {
        val review = assertIs<Outcome.Success<Review>>(ReviewService().review(AnalysisInput("Visit https://127.0.0.1/"))).value
        assertEquals(Band.CAUTION, review.analysis.band)
        assertEquals(Category.URL_STRUCTURE, review.analysis.indicators.single().category)
        val unsupported = assertIs<Outcome.Success<Review>>(ReviewService().review(AnalysisInput("https://127.0.0.1/", "es"))).value
        assertEquals(Band.UNASSESSED, unsupported.analysis.band)
        assertTrue(unsupported.analysis.indicators.isEmpty())
        assertEquals(1, unsupported.urls.findings.size)
    }
    @Test fun bareWwwAndMalformedHosts() {
        assertEquals("www.example.invalid", one("www.example.invalid").host)
        assertTrue(UrlCue.MALFORMED in one("https://bad..example/").cues)
        assertTrue(UrlCue.MALFORMED in one("https://[::::]/").cues)
    }
}
