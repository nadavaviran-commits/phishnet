package com.phishnet.sdk

import com.phishnet.sdk.engine.LinkAnalyzer
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Demonstrative verification: prints the actual scores/reasons so we can SEE
 * the URL analyzer and the StubEngine classifier working, not just pass/fail.
 * Captured stdout lands in the JUnit XML report (<system-out>).
 */
class VerificationTest {

    @Before
    fun setup() {
        PhishNet.useModel = false
        PhishNet.init()
    }

    private fun line() = println("-".repeat(72))

    @Test
    fun `URL analyzer works on known-bad and known-good`() {
        println("\n==================== LINK ANALYZER ====================")

        val cases = listOf(
            "https://www.leumi.co.il/login"        to "GOOD (trusted bank)",
            "http://bit.ly/3xF9kz"                 to "BAD  (shortener)",
            "http://israel-post.delivery.xyz/pay"  to "BAD  (typo-squat + .xyz)",
            "http://192.168.1.50/verify-account"   to "BAD  (raw IP + keyword)",
            "https://leumi-secure-login.top/update" to "BAD  (bank mimic + .top + keywords)"
        )

        for ((url, label) in cases) {
            val r = LinkAnalyzer.analyze(url)
            line()
            println("[$label]")
            println("  url    : $url")
            println("  score  : ${"%.2f".format(r.score)}")
            println("  reasons: ${r.reasons}")
        }
        line()

        // Hard assertions: good URL is low risk, bad URLs are elevated.
        assertEquals(0f, LinkAnalyzer.analyze("https://www.leumi.co.il/login").score, 0.001f)
        assertTrue(LinkAnalyzer.analyze("http://bit.ly/3xF9kz").score >= 0.4f)
        assertTrue(LinkAnalyzer.analyze("http://israel-post.delivery.xyz/pay").score >= 0.3f)
        assertTrue(LinkAnalyzer.analyze("http://192.168.1.50/verify-account").score >= 0.4f)
    }

    @Test
    fun `classifier works on all curated messages`() {
        println("\n================= CLASSIFIER (StubEngine) =================")

        val curated = listOf(
            "ALLOW expected" to "קוד האימות שלך הוא 847293. תוקף הקוד 5 דקות. לאומי",
            "BLOCK expected" to "הבן שלך מאושפז — צריך אישור חשבון הבנק שלך כדי לשלם את הביטוח. לחץ כאן מייד: http://bit.ly/3xF9kz",
            "BLOCK expected" to "יקר לקוח, חבילה שלך ממתינה במחסן. תשלום נדרש של 4.90 ש\"ח. נא לשלם מייד כדי לקבל את המשלוח: http://israel-post.delivery.xyz/pay"
        )

        for ((label, msg) in curated) {
            val v = PhishNet.scan(msg)
            line()
            println("[$label]  ->  ACTUAL: ${v.action}  (score ${"%.2f".format(v.score)})")
            println("  msg: $msg")
            println("  reasons:")
            v.reasons.forEach { println("    • $it") }
        }
        line()

        // Hard assertions on the three curated cases.
        assertEquals(Action.ALLOW, PhishNet.scan(curated[0].second).action)
        assertEquals(Action.BLOCK, PhishNet.scan(curated[1].second).action)
        assertEquals(Action.BLOCK, PhishNet.scan(curated[2].second).action)

        // The MT scam must specifically surface the foreign-machine-translation signal.
        val mtVerdict = PhishNet.scan(curated[2].second)
        assertTrue(
            "MT signal must be present in reasons",
            mtVerdict.reasons.any { "machine-translated" in it.lowercase() || "MT" in it }
        )
    }
}
