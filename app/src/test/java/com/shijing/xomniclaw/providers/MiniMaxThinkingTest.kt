package com.shijing.xomniclaw.providers

import com.shijing.xomniclaw.config.ThinkingFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniMaxThinkingTest {
    @Test
    fun adaptiveModeTracksTheReasoningSwitch() {
        val enabled = resolveMiniMaxThinkingDirective(
            ThinkingFormat.MINIMAX_ADAPTIVE,
            reasoningEnabled = true
        )
        val disabled = resolveMiniMaxThinkingDirective(
            ThinkingFormat.MINIMAX_ADAPTIVE,
            reasoningEnabled = false
        )

        assertEquals("adaptive", enabled?.type)
        assertTrue(enabled?.splitReasoning == true)
        assertEquals("disabled", disabled?.type)
        assertFalse(disabled?.splitReasoning == true)
    }

    @Test
    fun alwaysOnModeCannotBeDisabled() {
        val directive = resolveMiniMaxThinkingDirective(
            ThinkingFormat.MINIMAX_ALWAYS_ON,
            reasoningEnabled = false
        )

        assertNull(directive?.type)
        assertTrue(directive?.splitReasoning == true)
    }

    @Test
    fun unrelatedModelsUseExistingReasoningBehavior() {
        assertNull(resolveMiniMaxThinkingDirective(null, reasoningEnabled = true))
    }
}
