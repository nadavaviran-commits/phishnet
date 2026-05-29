package com.phishnet.sdk

enum class Action { BLOCK, WARN, ALLOW }

data class Verdict(
    val action: Action,
    val score: Float,
    val reasons: List<String>
) {
    val isUnsafe: Boolean get() = action == Action.BLOCK || action == Action.WARN
}
