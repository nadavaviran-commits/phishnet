package com.phishnet.sdk.engine

import com.phishnet.sdk.Action
import com.phishnet.sdk.Verdict

class StubEngine : DetectionEngine {

    override fun analyze(message: String): Verdict {
        val linkRisks = LinkAnalyzer.analyzeAll(message)
        val contentSignal = ContentHeuristics.analyze(message)

        val allReasons = mutableListOf<String>()
        var combinedScore = 0f

        if (contentSignal.reasons.isNotEmpty()) {
            allReasons.addAll(contentSignal.reasons)
            combinedScore += contentSignal.score
        }

        for (risk in linkRisks) {
            if (risk.reasons.isNotEmpty()) {
                allReasons.addAll(risk.reasons)
                combinedScore += risk.score
            }
        }

        combinedScore = combinedScore.coerceAtMost(1f)

        val action = when {
            combinedScore >= 0.6f -> Action.BLOCK
            combinedScore >= 0.3f -> Action.WARN
            else -> Action.ALLOW
        }

        if (action == Action.ALLOW && allReasons.isEmpty()) {
            allReasons.add("no suspicious signals detected")
        }

        return Verdict(action, combinedScore, allReasons)
    }
}
