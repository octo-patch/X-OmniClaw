package com.shijing.xomniclaw.providers

import com.shijing.xomniclaw.config.ThinkingFormat

internal data class MiniMaxThinkingDirective(
    val type: String?,
    val splitReasoning: Boolean
)

internal fun resolveMiniMaxThinkingDirective(
    thinkingFormat: String?,
    reasoningEnabled: Boolean
): MiniMaxThinkingDirective? {
    return when (thinkingFormat) {
        ThinkingFormat.MINIMAX_ADAPTIVE -> MiniMaxThinkingDirective(
            type = if (reasoningEnabled) "adaptive" else "disabled",
            splitReasoning = reasoningEnabled
        )
        ThinkingFormat.MINIMAX_ALWAYS_ON -> MiniMaxThinkingDirective(
            type = null,
            splitReasoning = true
        )
        else -> null
    }
}
