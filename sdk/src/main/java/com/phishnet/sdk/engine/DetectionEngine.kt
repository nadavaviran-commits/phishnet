package com.phishnet.sdk.engine

import com.phishnet.sdk.Verdict

interface DetectionEngine {
    fun analyze(message: String): Verdict
}
