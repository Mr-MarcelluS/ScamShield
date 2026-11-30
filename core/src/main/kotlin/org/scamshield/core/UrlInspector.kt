package org.scamshield.core

import java.net.IDN
import java.net.URI
import java.net.URISyntaxException

/** Structural cues only. None proves fraud, reputation or the destination behind a redirect. */
enum class UrlCue { USERINFO, IP_LITERAL, INTERNATIONALIZED_HOST, SHORT_LINK_UNRESOLVED, UNUSUAL_PORT,
    ENCODED_AUTHORITY, MALFORMED, UNSUPPORTED_SCHEME, TOO_LONG }
data class UrlFinding(val original: String, val defanged: String, val host: String?,
    val startUtf16: Int, val endUtf16: Int, val cues: Set<UrlCue>)
data class UrlReport(val findings: List<UrlFinding>, val candidateLimitReached: Boolean)

class UrlInspector {
    private val candidates = Regex("""\b(?:(?:[a-z][a-z0-9+.-]{0,15}://)|www\.|(?:javascript|data|file|intent):)[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val shorteners = setOf("bit.ly", "t.co", "tinyurl.com", "is.gd", "goo.gl")
    fun inspect(text: String): Outcome<UrlReport> {
        AnalysisInput(text).failure()?.let { return Outcome.Error(it) }
        val matches = candidates.findAll(text).take(21).toList()
        val findings = matches.take(20).map { match ->
            val raw = trimPunctuation(match.value)
            inspectCandidate(raw, match.range.first)
        }
        return Outcome.Success(UrlReport(findings, matches.size > 20))
    }
    private fun trimPunctuation(value: String): String {
        val result = value.trimEnd('.', ',', ';', '!', '?')
        var excess = result.count { it == ')' } - result.count { it == '(' }
        var end = result.length
        while (end > 0 && result[end - 1] == ')' && excess > 0) { end--; excess-- }
        return result.substring(0, end)
    }
    private fun inspectCandidate(raw: String, start: Int): UrlFinding {
        val cues = linkedSetOf<UrlCue>()
        var host: String? = null
        if (raw.length > 2048) cues.add(UrlCue.TOO_LONG)
        else try {
            val uri = URI(if (raw.startsWith("www.", true)) "https://$raw" else raw)
            if (uri.scheme?.lowercase() !in setOf("https", "http")) cues.add(UrlCue.UNSUPPORTED_SCHEME)
            else {
                val authority = uri.rawAuthority ?: throw IllegalArgumentException()
                if (authority.contains('@')) cues.add(UrlCue.USERINFO)
                if (authority.contains('%') || authority.contains('\\')) cues.add(UrlCue.ENCODED_AUTHORITY)
                val hostAndPort = authority.substringAfterLast('@')
                val hostPart: String
                val port: String?
                if (hostAndPort.startsWith('[')) {
                    val close = hostAndPort.indexOf(']')
                    require(close > 0)
                    hostPart = hostAndPort.substring(0, close + 1)
                    val tail = hostAndPort.substring(close + 1)
                    require(tail.isEmpty() || tail.startsWith(':'))
                    port = if (tail.isEmpty()) null else tail.substring(1)
                    // java.net.URI validates bracketed IPv6 syntax without resolving it.
                    require(uri.host != null)
                    cues.add(UrlCue.IP_LITERAL)
                    host = hostPart.lowercase()
                } else {
                    require(hostAndPort.count { it == ':' } <= 1)
                    hostPart = hostAndPort.substringBefore(':')
                    port = if (hostAndPort.contains(':')) hostAndPort.substringAfter(':') else null
                    require(hostPart.isNotBlank() && '%' !in hostPart)
                    host = IDN.toASCII(hostPart, IDN.USE_STD3_ASCII_RULES).lowercase().removeSuffix(".")
                    require(host.isNotBlank() && host.length <= 253 && host.split('.').all { it.isNotBlank() && it.length <= 63 })
                    if (hostPart.any { it.code > 127 } || host.split('.').any { it.startsWith("xn--") }) cues.add(UrlCue.INTERNATIONALIZED_HOST)
                    if (host.matches(Regex("[0-9.]+"))) {
                        val octets = host.split('.')
                        require(octets.size == 4 && octets.all { it.toIntOrNull() in 0..255 })
                        cues.add(UrlCue.IP_LITERAL)
                    }
                    if (host in shorteners) cues.add(UrlCue.SHORT_LINK_UNRESOLVED)
                }
                if (port != null) {
                    require(port.isNotEmpty() && port.all { it in '0'..'9' } && port.toIntOrNull() in 1..65535)
                    if (port.toInt() != if (uri.scheme.equals("https", true)) 443 else 80) cues.add(UrlCue.UNUSUAL_PORT)
                }
            }
        } catch (_: URISyntaxException) { cues.add(UrlCue.MALFORMED) }
        catch (_: IllegalArgumentException) { cues.add(UrlCue.MALFORMED) }
        return UrlFinding(raw, raw.replace(":", "[:]").replace(".", "[.]"), host, start, start + raw.length, cues)
    }
}

data class Review(val analysis: AnalysisResult, val urls: UrlReport)
class ReviewService(private val analyzer: Analyzer = Analyzer(), private val inspector: UrlInspector = UrlInspector()) {
    fun review(input: AnalysisInput): Outcome<Review> {
        val analysis = when (val value = analyzer.analyze(input)) {
            is Outcome.Error -> return value
            is Outcome.Success -> value.value
        }
        val urls = when (val value = inspector.inspect(input.text)) {
            is Outcome.Error -> return value
            is Outcome.Success -> value.value
        }
        val additions = if (analysis.coverage == Coverage.UNSUPPORTED) emptyList() else urls.findings
            .filter { it.cues.isNotEmpty() }.mapIndexed { index, url ->
                Indicator("url.structure.$index", Category.URL_STRUCTURE, url.startUtf16, url.endUtf16, "url_structure_not_reputation")
            }
        val combined = if (additions.isEmpty()) analysis else analysis.copy(
            band = if (analysis.band == Band.HIGH_CONCERN) Band.HIGH_CONCERN else Band.CAUTION,
            indicators = (analysis.indicators + additions).sortedBy { it.startUtf16 },
            limitations = analysis.limitations.filterNot { it.startsWith("No supported warning") } +
                "URL structure does not establish reputation; redirects and destinations were not visited."
        )
        return Outcome.Success(Review(combined, urls))
    }
}
