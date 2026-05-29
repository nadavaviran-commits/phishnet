package com.phishnet.sdk

import android.content.Context
import com.phishnet.sdk.engine.DetectionEngine
import com.phishnet.sdk.engine.StubEngine
import com.phishnet.sdk.engine.model.ModelEngine

/**
 * Public entry point of the PhishNet SDK — the licensable product surface.
 *
 * Detection is fully on-device. Two interchangeable engines sit behind one API:
 *   - [StubEngine]  : deterministic ensemble (link + content heuristics), always available.
 *   - [ModelEngine] : quantized AlephBERT classifier (INT8 ONNX), loaded from assets.
 *
 * The public contract ([scan]) is identical regardless of which engine runs, so
 * the demo app never needs to know which is active. Flip [useModel] to switch.
 */
object PhishNet {

    /** When true (and a model engine loaded successfully), [scan] uses the neural model. */
    var useModel: Boolean = false

    private val stubEngine: DetectionEngine = StubEngine()
    private var modelEngine: DetectionEngine? = null

    /** Non-null if model initialization failed; useful for honest UI/logging. */
    var modelInitError: String? = null
        private set

    /** True once the quantized model is loaded and ready. */
    val modelAvailable: Boolean get() = modelEngine != null

    /**
     * Initialize the SDK.
     *
     * @param context  pass an Android Context to load the bundled quantized model
     *                 from assets. If omitted (or loading fails), only the stub
     *                 engine is available and [scan] falls back to it.
     * @param engine   optional pre-built engine (used by tests / custom integrations).
     */
    @JvmStatic
    @JvmOverloads
    fun init(context: Context? = null, engine: DetectionEngine? = null) {
        when {
            engine != null -> { modelEngine = engine; modelInitError = null }
            context != null -> {
                modelEngine = try {
                    modelInitError = null
                    ModelEngine.fromAssets(context)
                } catch (t: Throwable) {
                    modelInitError = t.message ?: t.javaClass.simpleName
                    null
                }
            }
        }
    }

    /** Analyze a message and return a [Verdict] (action, score, human-readable reasons). */
    @JvmStatic
    fun scan(message: String): Verdict {
        val engine = if (useModel && modelEngine != null) modelEngine!! else stubEngine
        return engine.analyze(message)
    }
}
