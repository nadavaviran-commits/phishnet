package com.phishnet.sdk.engine.model

import java.io.BufferedReader
import java.io.InputStream
import java.text.Normalizer

/**
 * Faithful Kotlin port of HuggingFace's BERT tokenizer (BasicTokenizer +
 * WordPiece) configured exactly like `onlplab/alephbert-base`:
 *   do_lower_case = true, strip_accents = null, tokenize_chinese_chars = true,
 *   do_basic_tokenize = true, unk = [UNK], cls = [CLS], sep = [SEP], pad = [PAD].
 *
 * Token-ID parity against the Python reference is enforced by
 * WordPieceTokenizerTest using the fixture produced by tools/export_onnx.py.
 */
class WordPieceTokenizer(private val vocab: Map<String, Int>) {

    private val unkId = vocab["[UNK]"] ?: 1
    val clsId = vocab["[CLS]"] ?: 2
    val sepId = vocab["[SEP]"] ?: 3
    val padId = vocab["[PAD]"] ?: 0

    /** Token IDs for a single sentence: [CLS] + wordpieces + [SEP]. No padding. */
    fun encode(text: String): IntArray {
        val pieces = tokenize(text)
        val ids = IntArray(pieces.size + 2)
        ids[0] = clsId
        for (i in pieces.indices) ids[i + 1] = vocab[pieces[i]] ?: unkId
        ids[ids.size - 1] = sepId
        return ids
    }

    /** Full WordPiece token strings (no special tokens). */
    fun tokenize(text: String): List<String> {
        val out = ArrayList<String>()
        for (token in basicTokenize(text)) {
            out.addAll(wordpiece(token))
        }
        return out
    }

    // ---- BasicTokenizer -----------------------------------------------------

    private fun basicTokenize(text: String): List<String> {
        val cleaned = cleanText(text)
        val withCjk = tokenizeChineseChars(cleaned)
        val tokens = whitespaceSplit(withCjk)
        val out = ArrayList<String>()
        for (tok in tokens) {
            // do_lower_case = true -> lowercase then strip accents (strip_accents=null)
            var t = tok.lowercase()
            t = stripAccents(t)
            out.addAll(splitOnPunctuation(t))
        }
        // re-split on whitespace (splitOnPunctuation may emit empties already filtered)
        return out
    }

    /** Remove invalid/control chars and normalize whitespace runs to single spaces. */
    private fun cleanText(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val cc = Character.charCount(cp)
            if (cp == 0 || cp == 0xFFFD || isControl(cp)) {
                // drop
            } else if (isWhitespace(cp)) {
                sb.append(' ')
            } else {
                sb.appendCodePoint(cp)
            }
            i += cc
        }
        return sb.toString()
    }

    private fun tokenizeChineseChars(text: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val cc = Character.charCount(cp)
            if (isChineseChar(cp)) {
                sb.append(' ').appendCodePoint(cp).append(' ')
            } else {
                sb.appendCodePoint(cp)
            }
            i += cc
        }
        return sb.toString()
    }

    private fun whitespaceSplit(text: String): List<String> =
        text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    private fun stripAccents(text: String): String {
        val nfd = Normalizer.normalize(text, Normalizer.Form.NFD)
        val sb = StringBuilder(nfd.length)
        for (ch in nfd) {
            if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) sb.append(ch)
        }
        return sb.toString()
    }

    private fun splitOnPunctuation(text: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val cc = Character.charCount(cp)
            if (isPunctuation(cp)) {
                if (cur.isNotEmpty()) { out.add(cur.toString()); cur.setLength(0) }
                out.add(String(Character.toChars(cp)))
            } else {
                cur.appendCodePoint(cp)
            }
            i += cc
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    // ---- WordPiece ----------------------------------------------------------

    private fun wordpiece(token: String, maxChars: Int = 100): List<String> {
        if (token.length > maxChars) return listOf("[UNK]")
        val output = ArrayList<String>()
        val chars = token
        var start = 0
        var bad = false
        while (start < chars.length) {
            var end = chars.length
            var found: String? = null
            while (start < end) {
                var sub = chars.substring(start, end)
                if (start > 0) sub = "##$sub"
                if (vocab.containsKey(sub)) { found = sub; break }
                end--
            }
            if (found == null) { bad = true; break }
            output.add(found)
            start = end
        }
        return if (bad) listOf("[UNK]") else output
    }

    // ---- char classification (mirrors HF helpers) ---------------------------

    private fun isWhitespace(cp: Int): Boolean {
        if (cp == ' '.code || cp == '\t'.code || cp == '\n'.code || cp == '\r'.code) return true
        return Character.getType(cp) == Character.SPACE_SEPARATOR.toInt()
    }

    private fun isControl(cp: Int): Boolean {
        if (cp == '\t'.code || cp == '\n'.code || cp == '\r'.code) return false
        val t = Character.getType(cp)
        return t == Character.CONTROL.toInt() ||
            t == Character.FORMAT.toInt() ||
            t == Character.LINE_SEPARATOR.toInt() ||
            t == Character.PARAGRAPH_SEPARATOR.toInt() ||
            t == Character.PRIVATE_USE.toInt() ||
            t == Character.SURROGATE.toInt() ||
            t == Character.UNASSIGNED.toInt()
    }

    private fun isPunctuation(cp: Int): Boolean {
        if ((cp in 33..47) || (cp in 58..64) || (cp in 91..96) || (cp in 123..126)) return true
        val t = Character.getType(cp)
        return t == Character.CONNECTOR_PUNCTUATION.toInt() ||
            t == Character.DASH_PUNCTUATION.toInt() ||
            t == Character.START_PUNCTUATION.toInt() ||
            t == Character.END_PUNCTUATION.toInt() ||
            t == Character.INITIAL_QUOTE_PUNCTUATION.toInt() ||
            t == Character.FINAL_QUOTE_PUNCTUATION.toInt() ||
            t == Character.OTHER_PUNCTUATION.toInt()
    }

    private fun isChineseChar(cp: Int): Boolean =
        (cp in 0x4E00..0x9FFF) || (cp in 0x3400..0x4DBF) || (cp in 0x20000..0x2A6DF) ||
        (cp in 0x2A700..0x2B73F) || (cp in 0x2B740..0x2B81F) || (cp in 0x2B820..0x2CEAF) ||
        (cp in 0xF900..0xFAFF) || (cp in 0x2F800..0x2FA1F)

    companion object {
        private val URL_RE = Regex("https?://\\S+")
        private val WS_RE = Regex("\\s+")

        /**
         * EXACT replica of the training notebook's `clean_text`: mask real URLs
         * with the literal `[LINK]` token, then collapse whitespace runs.
         * Must run before [encode] so token IDs match the Python pipeline.
         */
        fun cleanText(text: String): String =
            WS_RE.replace(URL_RE.replace(text, "[LINK]").trim(), " ")

        /** Build a tokenizer from a vocab.txt stream (one token per line; line == id). */
        fun fromVocabStream(input: InputStream): WordPieceTokenizer {
            val vocab = HashMap<String, Int>(60000)
            input.bufferedReader(Charsets.UTF_8).use { br: BufferedReader ->
                var idx = 0
                var line = br.readLine()
                while (line != null) {
                    // vocab tokens are not whitespace-trimmed beyond the trailing newline
                    vocab[line] = idx
                    idx++
                    line = br.readLine()
                }
            }
            return WordPieceTokenizer(vocab)
        }
    }
}
