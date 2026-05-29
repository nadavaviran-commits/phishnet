package com.phishnet.sdk

import com.phishnet.sdk.engine.model.WordPieceTokenizer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Token-ID parity: the Kotlin BERT tokenizer must reproduce, byte-for-byte, the
 * input_ids produced by HuggingFace's `onlplab/alephbert-base` tokenizer in
 * tools/export_onnx.py. Expected IDs are the Python reference fixtures (see
 * build_model/parity.json / the export run). vocab.txt is loaded from test
 * resources (identical to the file bundled in app assets).
 */
class WordPieceTokenizerTest {

    private val tokenizer: WordPieceTokenizer by lazy {
        val stream = javaClass.classLoader!!.getResourceAsStream("vocab.txt")
        assertNotNull("vocab.txt must be on the test classpath", stream)
        WordPieceTokenizer.fromVocabStream(stream!!)
    }

    /** raw SMS (pre clean_text) -> expected [CLS]..[SEP] ids from the Python reference. */
    private val cases = listOf(
        "קוד האימות שלך הוא 847293. תוקף הקוד 5 דקות. לאומי" to
            intArrayOf(2, 4998, 29549, 1803, 2278, 1884, 11660, 18744, 25319, 18, 8257, 5141, 25, 3136, 18, 4748, 3),
        "הבן שלך מאושפז — צריך אישור חשבון הבנק שלך כדי לשלם את הביטוח. לחץ כאן מייד: http://bit.ly/3xF9kz" to
            intArrayOf(2, 5067, 2278, 38946, 351, 2298, 5687, 4750, 6152, 2278, 2147, 4876, 1810, 6150, 18, 4818, 2511, 11936, 30, 37, 18457, 39, 3),
        "יקר לקוח, חבילה שלך ממתינה במחסן. תשלום נדרש של 4.90 ש\"ח. נא לשלם מייד כדי לקבל את המשלוח: http://israel-post.delivery.xyz/pay" to
            intArrayOf(2, 5236, 8526, 16, 18685, 2278, 33087, 35052, 18, 6078, 8646, 1806, 24, 18, 4423, 201, 6, 183, 18, 2528, 4876, 11936, 2147, 2758, 1810, 21595, 30, 37, 18457, 39, 3),
        "[BANK] חשבונך הוקפא. אשר פרטים: [LINK]" to
            intArrayOf(2, 37, 35067, 39, 6979, 6057, 4950, 3134, 18, 2302, 5433, 30, 37, 18457, 39, 3),
        "שלום משה, חבילתך הגיעה לסניף." to
            intArrayOf(2, 2802, 3209, 16, 14205, 1064, 6091, 30097, 18, 3)
    )

    @Test
    fun `kotlin tokenizer matches python reference token ids`() {
        println("\n============ TOKENIZER PARITY (Kotlin vs Python) ============")
        for ((raw, expected) in cases) {
            val cleaned = WordPieceTokenizer.cleanText(raw)
            val actual = tokenizer.encode(cleaned)
            println("-".repeat(60))
            println("raw     : $raw")
            println("cleaned : $cleaned")
            println("expected: ${expected.toList()}")
            println("actual  : ${actual.toList()}")
            assertArrayEquals("token id mismatch for: $raw", expected, actual)
        }
        println("-".repeat(60))
        println("ALL ${cases.size} CASES MATCH ✓")
    }
}
