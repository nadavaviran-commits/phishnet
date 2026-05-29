package com.phishnet.sdk.engine

data class LinkRisk(
    val url: String,
    val score: Float,
    val reasons: List<String>
)

object LinkAnalyzer {

    private val URL_REGEX = Regex(
        """https?://[^\s<>"{}|\\^`\[\]]+|www\.[^\s<>"{}|\\^`\[\]]+""",
        RegexOption.IGNORE_CASE
    )

    private val SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd",
        "buff.ly", "short.link", "rb.gy", "cutt.ly", "lnk.to"
    )

    private val SUSPICIOUS_TLDS = setOf(
        ".xyz", ".top", ".click", ".link", ".info", ".buzz", ".tk",
        ".ml", ".ga", ".cf", ".gq", ".work", ".rest", ".icu"
    )

    private val TRUSTED_DOMAINS = setOf(
        "leumi.co.il", "bankhapoalim.co.il", "mizrahi-tefahot.co.il",
        "discountbank.co.il", "israpost.co.il", "gov.il",
        "clalit.co.il", "maccabi4u.co.il", "meuhedet.co.il"
    )

    fun extractUrls(message: String): List<String> =
        URL_REGEX.findAll(message).map { it.value }.toList()

    fun analyze(url: String): LinkRisk {
        val reasons = mutableListOf<String>()
        var score = 0f
        val lower = url.lowercase()
        val domain = extractDomain(lower)

        if (TRUSTED_DOMAINS.any { domain.endsWith(it) }) {
            return LinkRisk(url, 0f, listOf("known trusted domain"))
        }

        if (SHORTENERS.any { domain.endsWith(it) }) {
            reasons.add("URL shortener hides real destination")
            score += 0.4f
        }

        if (SUSPICIOUS_TLDS.any { lower.contains(it) }) {
            reasons.add("suspicious top-level domain")
            score += 0.3f
        }

        if (lower.contains("login") || lower.contains("verify") ||
            lower.contains("secure") || lower.contains("account") ||
            lower.contains("update") || lower.contains("confirm")) {
            reasons.add("URL contains credential-harvesting keywords")
            score += 0.3f
        }

        if (domain.count { it == '.' } > 3) {
            reasons.add("excessive subdomains — possible domain spoofing")
            score += 0.2f
        }

        if (Regex("""\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}""").containsMatchIn(domain)) {
            reasons.add("raw IP address instead of domain name")
            score += 0.4f
        }

        if (lower.contains("@")) {
            reasons.add("URL contains @ sign — possible redirect trick")
            score += 0.3f
        }

        val israeliBankTypos = listOf("leumi", "hapoalim", "mizrahi", "discount", "israpost")
        for (bank in israeliBankTypos) {
            if (domain.contains(bank) && !TRUSTED_DOMAINS.any { domain.endsWith(it) }) {
                reasons.add("domain mimics Israeli bank/service: $bank")
                score += 0.5f
            }
        }

        return LinkRisk(url, score.coerceAtMost(1f), reasons)
    }

    fun analyzeAll(message: String): List<LinkRisk> =
        extractUrls(message).map { analyze(it) }

    private fun extractDomain(url: String): String {
        val withoutProtocol = url.removePrefix("https://").removePrefix("http://").removePrefix("www.")
        return withoutProtocol.substringBefore("/").substringBefore("?").substringBefore("#")
    }
}
