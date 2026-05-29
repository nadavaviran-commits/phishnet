package com.phishnet.sdk

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class PhishNetTest {

    @Before
    fun setup() {
        PhishNet.useModel = false
        PhishNet.init()
    }

    @Test
    fun `legit bank OTP is ALLOW`() {
        val msg = "קוד האימות שלך הוא 847293. תוקף הקוד 5 דקות. לאומי"
        val verdict = PhishNet.scan(msg)
        assertEquals(Action.ALLOW, verdict.action)
    }

    @Test
    fun `family emergency scam is BLOCK`() {
        val msg = "הבן שלך מאושפז — צריך אישור חשבון הבנק שלך כדי לשלם את הביטוח. לחץ כאן מייד: http://bit.ly/3xF9kz"
        val verdict = PhishNet.scan(msg)
        assertEquals(Action.BLOCK, verdict.action)
        assertTrue(verdict.reasons.any { "bank" in it.lowercase() || "חשבון" in it || "account" in it.lowercase() })
        assertTrue(verdict.reasons.any { "son" in it.lowercase() || "הבן" in it })
    }

    @Test
    fun `MT delivery scam is BLOCK`() {
        val msg = "יקר לקוח, חבילה שלך ממתינה במחסן. תשלום נדרש של 4.90 ש\"ח. נא לשלם מייד כדי לקבל את המשלוח: http://israel-post.delivery.xyz/pay"
        val verdict = PhishNet.scan(msg)
        assertEquals(Action.BLOCK, verdict.action)
        assertTrue(verdict.reasons.any { "machine-translated" in it.lowercase() || "MT" in it })
    }

    @Test
    fun `trusted URL gets low link score`() {
        val msg = "הכנס לאתר לאומי https://www.leumi.co.il/login"
        val verdict = PhishNet.scan(msg)
        assertEquals(Action.ALLOW, verdict.action)
    }

    @Test
    fun `shortener URL flagged`() {
        val msg = "לחץ כאן: http://bit.ly/scamlink"
        val verdict = PhishNet.scan(msg)
        assertTrue(verdict.score > 0.2f)
        assertTrue(verdict.reasons.any { "shortener" in it.lowercase() })
    }
}
