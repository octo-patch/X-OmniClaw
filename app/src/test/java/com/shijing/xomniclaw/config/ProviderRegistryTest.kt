package com.shijing.xomniclaw.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderRegistryTest {
    @Test
    fun miniMaxPresetMatchesOfficialModelsAndEndpoints() {
        val provider = ProviderRegistry.MINIMAX
        val models = provider.presetModels.associateBy { it.id }

        assertEquals("https://api.minimax.io/v1", provider.baseUrl)
        assertEquals(listOf("MiniMax-M3", "MiniMax-M2.7"), provider.presetModels.map { it.id })

        val m3 = models.getValue("MiniMax-M3")
        assertEquals(1000000, m3.contextWindow)
        assertEquals(listOf("text", "image", "video"), m3.input)
        assertEquals(0.6, m3.cost?.input ?: 0.0, 0.0)
        assertEquals(2.4, m3.cost?.output ?: 0.0, 0.0)
        assertEquals(0.12, m3.cost?.cacheRead ?: 0.0, 0.0)
        assertNull(m3.cost?.cacheWrite)
        assertEquals(ThinkingFormat.MINIMAX_ADAPTIVE, m3.compat?.thinkingFormat)

        val m27 = models.getValue("MiniMax-M2.7")
        assertEquals(204800, m27.contextWindow)
        assertEquals(listOf("text"), m27.input)
        assertEquals(0.3, m27.cost?.input ?: 0.0, 0.0)
        assertEquals(1.2, m27.cost?.output ?: 0.0, 0.0)
        assertEquals(0.06, m27.cost?.cacheRead ?: 0.0, 0.0)
        assertEquals(0.375, m27.cost?.cacheWrite ?: 0.0, 0.0)
        assertEquals(ThinkingFormat.MINIMAX_ALWAYS_ON, m27.compat?.thinkingFormat)

        val endpointText = provider.tutorialSteps.joinToString("\n")
        assertTrue(endpointText.contains("https://api.minimax.io/v1"))
        assertTrue(endpointText.contains("https://api.minimax.io/anthropic"))
        assertTrue(endpointText.contains("https://api.minimaxi.com/v1"))
        assertTrue(endpointText.contains("https://api.minimaxi.com/anthropic"))
        assertTrue(endpointText.contains("https://platform.minimax.io/docs"))
        assertTrue(endpointText.contains("https://platform.minimaxi.com/docs"))
        assertFalse(ProviderRegistry.ALL.any { it.id == "mimimax" })
    }

    @Test
    fun buildProviderConfigPreservesMiniMaxMetadata() {
        val config = ProviderRegistry.buildProviderConfig(
            definition = ProviderRegistry.MINIMAX,
            apiKey = "test-key"
        )

        val m3 = config.models.first()
        assertEquals(listOf("text", "image", "video"), m3.input)
        assertEquals(0.6, m3.cost?.input ?: 0.0, 0.0)
        assertEquals("max_completion_tokens", m3.compat?.maxTokensField)
        assertEquals(ThinkingFormat.MINIMAX_ADAPTIVE, m3.compat?.thinkingFormat)
    }
}
