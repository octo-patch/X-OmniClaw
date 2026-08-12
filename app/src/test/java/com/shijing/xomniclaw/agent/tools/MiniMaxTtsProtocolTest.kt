package com.shijing.xomniclaw.agent.tools

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MiniMaxTtsProtocolTest {
    @Test
    fun exposesCurrentModelsAndAudioFormats() {
        assertEquals("speech-2.8-hd", MiniMaxTtsProtocol.DEFAULT_MODEL)
        assertEquals(
            listOf(
                "speech-2.8-hd",
                "speech-2.8-turbo",
                "speech-2.6-hd",
                "speech-2.6-turbo",
                "speech-02-hd",
                "speech-02-turbo",
                "speech-01-hd",
                "speech-01-turbo"
            ),
            MiniMaxTtsProtocol.MODELS
        )
        assertEquals(listOf("mp3", "wav", "flac", "pcm"), MiniMaxTtsProtocol.AUDIO_FORMATS)
    }

    @Test
    fun selectsGlobalEndpointExplicitly() {
        assertEquals(
            MiniMaxTtsProtocol.GLOBAL_ENDPOINT,
            MiniMaxTtsProtocol.endpoint("global", "https://api.minimaxi.com/v1")
        )
    }

    @Test
    fun selectsChinaEndpointExplicitly() {
        assertEquals(
            MiniMaxTtsProtocol.CHINA_ENDPOINT,
            MiniMaxTtsProtocol.endpoint("china", "https://api.minimax.io/v1")
        )
    }

    @Test
    fun infersEndpointFromConfiguredBaseUrl() {
        assertEquals(
            MiniMaxTtsProtocol.GLOBAL_ENDPOINT,
            MiniMaxTtsProtocol.endpoint(null, "https://api.minimax.io/v1")
        )
        assertEquals(
            MiniMaxTtsProtocol.CHINA_ENDPOINT,
            MiniMaxTtsProtocol.endpoint(null, "https://api.minimaxi.com/v1")
        )
    }

    @Test
    fun decodesHexAudio() {
        assertArrayEquals(byteArrayOf(0x00, 0x7f, 0xff.toByte()), MiniMaxTtsProtocol.decodeHex("007fff"))
    }

    @Test
    fun rejectsInvalidHexAudio() {
        assertThrows(IllegalArgumentException::class.java) {
            MiniMaxTtsProtocol.decodeHex("not-hex")
        }
    }
}
