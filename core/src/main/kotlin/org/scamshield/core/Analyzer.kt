package org.scamshield.core

/** Bounded, deterministic English indicators. This is not a probability or sender verification. */
class Analyzer {
    private data class Rule(val id: String, val category: Category, val explanation: String, val pattern: Regex)
    private val options = setOf(RegexOption.IGNORE_CASE)
    private val rules = listOf(
        Rule("request.secret", Category.SECRET_REQUEST, "explicit_secret_request",
            Regex("""\b(?:send|share|provide|enter|confirm|verify|tell|submit|reply with)\b[^.!?;\n]{0,48}?\b(?:otp|password|pin|verification code|one.time code)\b""", options)),
        Rule("request.install", Category.INSTALL_REQUEST, "apk_or_remote_access_request",
            Regex("""\b(?:install|download|run|open|enable|allow)\b[^!?;\n]{0,48}?\b(?:apk|remote access|anydesk|teamviewer)\b""", options)),
        Rule("request.payment", Category.PAYMENT_REQUEST, "payment_request",
            Regex("""\b(?:pay|send|transfer|deposit)\b[^.!?;\n]{0,48}?\b(?:money|fee|payment|deposit|rupees|rs|inr|advance)\b""", options)),
        Rule("pressure", Category.PRESSURE, "pressure_or_account_threat",
            Regex("""\b(?:urgent|urgently|immediately|act now|account (?:will be |is |gets )?(?:blocked|closed|suspended)|within [0-9]{1,3} (?:minutes|hours))\b""", options))
    )
    private val negation = Regex("""(?:\bnever\b|\bdo\s+not\b|\bdon['’]?t\b|\bmust\s+not\b|\bshould\s+not\b|\bavoid\b)(?:\s+\w+){0,6}\s*$""", options)

    fun analyze(input: AnalysisInput): Outcome<AnalysisResult> {
        input.failure()?.let { return Outcome.Error(it) }
        val text = input.text
        val letters = text.filter { it.isLetter() }
        val hasBasicLatin = letters.any { it in 'a'..'z' || it in 'A'..'Z' }
        val coverage = when {
            !input.declaredLanguage.equals("en", ignoreCase = true) || !hasBasicLatin -> Coverage.UNSUPPORTED
            letters.any { it !in 'a'..'z' && it !in 'A'..'Z' } || text.any { Character.getType(it) == Character.FORMAT.toInt() } -> Coverage.LIMITED
            else -> Coverage.SUPPORTED
        }
        if (coverage == Coverage.UNSUPPORTED) return Outcome.Success(AnalysisResult(1, input.rulesVersion,
            Band.UNASSESSED, coverage, emptyList(), listOf("This language or input is not covered by the current English rules. Exposure guidance is still available.")))
        val findings = rules.mapNotNull { rule ->
            rule.pattern.findAll(text).firstOrNull { !isNegated(text, it.range.first) }?.let { match ->
                Indicator(rule.id, rule.category, match.range.first, match.range.last + 1, rule.explanation)
            }
        }.sortedBy { it.startUtf16 }
        val categories = findings.map { it.category }.toSet()
        val band = when {
            Category.SECRET_REQUEST in categories || Category.INSTALL_REQUEST in categories -> Band.HIGH_CONCERN
            Category.PRESSURE in categories && Category.PAYMENT_REQUEST in categories -> Band.HIGH_CONCERN
            findings.isNotEmpty() -> Band.CAUTION
            coverage != Coverage.SUPPORTED -> Band.UNASSESSED
            else -> Band.NO_SIGNALS
        }
        val limitations = mutableListOf("Text cannot establish sender identity or confirm safety. These are limited English rules, not a scam probability.")
        if (coverage == Coverage.LIMITED) limitations.add("Mixed scripts, non-basic Latin letters or hidden formatting limit this assessment; obfuscated requests may be missed.")
        if (band == Band.NO_SIGNALS) limitations.add("No supported warning signs found. This does not confirm safety.")
        return Outcome.Success(AnalysisResult(1, input.rulesVersion, band, coverage, findings, limitations))
    }

    private fun isNegated(text: String, start: Int): Boolean {
        val prefix = text.substring((start - 96).coerceAtLeast(0), start)
        val boundary = prefix.indexOfLast { it in ".!?;\n,:" }
        val clause = prefix.substring(boundary + 1).lowercase().substringAfterLast(" but ")
        return negation.containsMatchIn(clause)
    }
}
