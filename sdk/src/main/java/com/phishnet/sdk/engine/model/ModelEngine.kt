package com.phishnet.sdk.engine.model

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.phishnet.sdk.Action
import com.phishnet.sdk.Verdict
import com.phishnet.sdk.engine.ContentHeuristics
import com.phishnet.sdk.engine.DetectionEngine
import com.phishnet.sdk.engine.LinkAnalyzer
import java.nio.LongBuffer
import kotlin.math.exp

/**
 * Real on-device detection engine.
 *
 * The quantized AlephBERT classifier (INT8 ONNX) produces the phishing
 * probability that drives the verdict; the deterministic [LinkAnalyzer] and
 * [ContentHeuristics] are layered on purely for *explainability* — they supply
 * the human-readable reasons (including the foreign machine-translation signal)
 * that the neural score alone cannot articulate.
 *
 * Everything runs locally on the CPU execution provider. No network.
 */
class ModelEngine private constructor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
    private val tokenizer: WordPieceTokenizer
) : DetectionEngine {

    override fun analyze(message: String): Verdict {
        val pPhish = classify(message)

        val reasons = mutableListOf<String>()
        reasons.add("🧠 on-device classifier (AlephBERT INT8): ${pct(pPhish)} phishing")

        // Layer the deterministic explainers on top for transparency.
        val content = ContentHeuristics.analyze(message)
        reasons.addAll(content.reasons)
        for (risk in LinkAnalyzer.analyzeAll(message)) {
            reasons.addAll(risk.reasons)
        }

        val action = when {
            pPhish >= 0.6f -> Action.BLOCK
            pPhish >= 0.3f -> Action.WARN
            else -> Action.ALLOW
        }
        if (action == Action.ALLOW && reasons.size == 1) {
            reasons.add("no suspicious signals detected")
        }
        return Verdict(action, pPhish, reasons)
    }

    /** Returns P(phishing) in [0,1] from the model's two logits via softmax. */
    private fun classify(message: String): Float {
        val cleaned = WordPieceTokenizer.cleanText(message)
        val ids = tokenizer.encode(cleaned)
        val seq = ids.size

        val idBuf = LongBuffer.allocate(seq)
        val maskBuf = LongBuffer.allocate(seq)
        val typeBuf = LongBuffer.allocate(seq)
        for (v in ids) { idBuf.put(v.toLong()); maskBuf.put(1L); typeBuf.put(0L) }
        idBuf.rewind(); maskBuf.rewind(); typeBuf.rewind()

        val shape = longArrayOf(1, seq.toLong())
        val inputIds = OnnxTensor.createTensor(env, idBuf, shape)
        val attentionMask = OnnxTensor.createTensor(env, maskBuf, shape)
        val tokenTypeIds = OnnxTensor.createTensor(env, typeBuf, shape)

        try {
            val inputs = mapOf(
                "input_ids" to inputIds,
                "attention_mask" to attentionMask,
                "token_type_ids" to tokenTypeIds
            )
            session.run(inputs).use { results ->
                @Suppress("UNCHECKED_CAST")
                val logits = (results[0].value as Array<FloatArray>)[0]
                return softmaxLabel1(logits[0], logits[1])
            }
        } finally {
            inputIds.close(); attentionMask.close(); tokenTypeIds.close()
        }
    }

    private fun softmaxLabel1(legit: Float, phish: Float): Float {
        val m = maxOf(legit, phish)
        val a = exp((legit - m).toDouble())
        val b = exp((phish - m).toDouble())
        return (b / (a + b)).toFloat()
    }

    private fun pct(p: Float): String = "${(p * 100f).toInt()}%"

    fun close() {
        session.close()
        // env is a process-wide singleton; do not close it here.
    }

    companion object {
        private const val MODEL_ASSET = "phishnet_alephbert_int8.onnx"
        private const val VOCAB_ASSET = "vocab.txt"

        /**
         * Loads the bundled model + vocab from app assets. Throws if either asset
         * is missing or the runtime fails to initialize — callers should catch and
         * fall back to the stub engine.
         */
        fun fromAssets(context: Context): ModelEngine {
            val ctx = context.applicationContext
            val tokenizer = ctx.assets.open(VOCAB_ASSET).use {
                WordPieceTokenizer.fromVocabStream(it)
            }

            // Copy the model to internal storage on first launch so we can load
            // it from a file path (memory-mapped) instead of a byte array,
            // avoiding a ~120 MB heap allocation that OOMs small devices.
            val modelFile = java.io.File(ctx.filesDir, MODEL_ASSET)
            if (!modelFile.exists()) {
                ctx.assets.open(MODEL_ASSET).use { inp ->
                    modelFile.outputStream().use { out -> inp.copyTo(out) }
                }
            }

            val env = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val session = env.createSession(modelFile.absolutePath, opts)
            return ModelEngine(env, session, tokenizer)
        }
    }
}
