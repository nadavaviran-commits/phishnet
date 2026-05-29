package com.phishnet.sdk.engine

data class ContentSignal(
    val score: Float,
    val reasons: List<String>
)

object ContentHeuristics {

    private val URGENCY_PATTERNS_HE = listOf(
        "מייד" to "urgent action demanded (מייד)",
        "דחוף" to "urgency pressure (דחוף)",
        "עכשיו" to "immediate action demanded (עכשיו)",
        "בהקדם" to "urgency pressure (בהקדם)",
        "תוך 24 שעות" to "time-limit pressure",
        "אחרת החשבון" to "account-threat pressure",
    )

    private val BANK_ACCOUNT_PATTERNS_HE = listOf(
        "חשבון הבנק" to "requests bank account access",
        "פרטי אשראי" to "requests credit card details",
        "מספר כרטיס" to "requests card number",
        "אישור חשבון" to "requests account authorization",
        "העבר כסף" to "requests money transfer",
        "פרטי חשבון" to "requests account details",
    )

    private val FAMILY_EMERGENCY_PATTERNS_HE = listOf(
        "הבן שלך" to "references your son",
        "הבת שלך" to "references your daughter",
        "הנכד שלך" to "references your grandchild",
        "הנכדה שלך" to "references your granddaughter",
        "מאושפז" to "claims hospitalization",
        "בבית חולים" to "claims hospital admission",
        "תאונה" to "claims accident",
        "פצוע" to "claims injury",
    )

    private val FOREIGN_MT_SIGNALS = listOf(
        Regex("""של אתה""") to "unnatural possessive (של אתה)",
        Regex("""אנא (לשלם|להעביר|ללחוץ)""") to "formal + infinitive — MT pattern (אנא + infinitive)",
        Regex("""יקר (לקוח|משתמש|אזרח)""") to "foreign-style salutation (יקר לקוח)",
        Regex("""חשבון שלך הוא""") to "awkward copula — MT artifact",
        Regex("""אנחנו (מודיעים|מיידעים) (אותך|לך)""") to "stilted formal register — MT style",
        Regex("""נא (לאשר|ללחוץ|לשלם|להזין)""") to "imperative + infinitive — MT pattern",
        Regex("""תשלום (ממתין|נדרש)""") to "impersonal payment demand — common in MT scams",
        Regex("""חבילה שלך""") to "possessive + package — delivery scam pattern",
    )

    fun analyze(message: String): ContentSignal {
        val reasons = mutableListOf<String>()
        var score = 0f

        for ((pattern, reason) in URGENCY_PATTERNS_HE) {
            if (message.contains(pattern)) {
                reasons.add(reason)
                score += 0.15f
            }
        }

        for ((pattern, reason) in BANK_ACCOUNT_PATTERNS_HE) {
            if (message.contains(pattern)) {
                reasons.add(reason)
                score += 0.25f
            }
        }

        for ((pattern, reason) in FAMILY_EMERGENCY_PATTERNS_HE) {
            if (message.contains(pattern)) {
                reasons.add(reason)
                score += 0.2f
            }
        }

        var mtSignals = 0
        for ((regex, reason) in FOREIGN_MT_SIGNALS) {
            if (regex.containsMatchIn(message)) {
                reasons.add(reason)
                mtSignals++
                score += 0.2f
            }
        }
        if (mtSignals >= 2) {
            reasons.add(0, "⚠ foreign machine-translated Hebrew detected ($mtSignals signals)")
            score += 0.15f
        }

        return ContentSignal(score.coerceAtMost(1f), reasons)
    }
}
