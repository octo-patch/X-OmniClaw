package com.shijing.xomniclaw.agent.tools

import android.content.Context
import com.shijing.xomniclaw.config.ConfigLoader
import com.shijing.xomniclaw.providers.FunctionDefinition
import com.shijing.xomniclaw.providers.ParametersSchema
import com.shijing.xomniclaw.providers.PropertySchema
import com.shijing.xomniclaw.providers.ToolDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

internal object MiniMaxTtsProtocol {
    const val DEFAULT_MODEL = "speech-2.8-hd"
    const val GLOBAL_ENDPOINT = "https://api.minimax.io/v1/t2a_v2"
    const val CHINA_ENDPOINT = "https://api.minimaxi.com/v1/t2a_v2"

    val MODELS = listOf(
        "speech-2.8-hd",
        "speech-2.8-turbo",
        "speech-2.6-hd",
        "speech-2.6-turbo",
        "speech-02-hd",
        "speech-02-turbo",
        "speech-01-hd",
        "speech-01-turbo"
    )
    val AUDIO_FORMATS = listOf("mp3", "wav", "flac", "pcm")

    fun endpoint(region: String?, configuredBaseUrl: String): String {
        return when (region?.lowercase()) {
            "global" -> GLOBAL_ENDPOINT
            "china" -> CHINA_ENDPOINT
            else -> if (configuredBaseUrl.contains("minimax.io", ignoreCase = true)) {
                GLOBAL_ENDPOINT
            } else {
                CHINA_ENDPOINT
            }
        }
    }

    fun decodeHex(value: String): ByteArray {
        require(value.length % 2 == 0 && value.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) {
            "The service returned invalid hex audio data"
        }
        return ByteArray(value.length / 2) { index ->
            value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}

class MiniMaxTtsTool(
    context: Context,
    private val workspace: File,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) : Tool {
    private val configLoader = ConfigLoader(context.applicationContext)

    override val name = "text_to_speech"
    override val description = "Generate speech audio with the configured MiniMax API credentials"

    override fun getToolDefinition(): ToolDefinition {
        return ToolDefinition(
            type = "function",
            function = FunctionDefinition(
                name = name,
                description = description,
                parameters = ParametersSchema(
                    type = "object",
                    properties = mapOf(
                        "text" to PropertySchema("string", "Text to convert to speech"),
                        "model" to PropertySchema(
                            "string",
                            "Speech synthesis model",
                            enum = MiniMaxTtsProtocol.MODELS
                        ),
                        "region" to PropertySchema(
                            "string",
                            "API region; defaults to the configured endpoint region",
                            enum = listOf("global", "china")
                        ),
                        "output_format" to PropertySchema(
                            "string",
                            "Return audio as a saved file or a temporary URL",
                            enum = listOf("hex", "url")
                        ),
                        "language_boost" to PropertySchema(
                            "string",
                            "Language or dialect enhancement, such as auto, English, or Chinese"
                        ),
                        "voice_setting" to PropertySchema(
                            type = "object",
                            description = "Voice settings",
                            properties = mapOf(
                                "voice_id" to PropertySchema("string", "Voice identifier"),
                                "speed" to PropertySchema("number", "Speech speed"),
                                "vol" to PropertySchema("number", "Speech volume"),
                                "pitch" to PropertySchema("integer", "Voice pitch"),
                                "emotion" to PropertySchema("string", "Voice emotion")
                            )
                        ),
                        "audio_setting" to PropertySchema(
                            type = "object",
                            description = "Audio encoding settings",
                            properties = mapOf(
                                "sample_rate" to PropertySchema("integer", "Audio sample rate"),
                                "bitrate" to PropertySchema("integer", "Audio bitrate"),
                                "format" to PropertySchema(
                                    "string",
                                    "Audio format",
                                    enum = MiniMaxTtsProtocol.AUDIO_FORMATS
                                ),
                                "channel" to PropertySchema("integer", "Audio channel count")
                            )
                        ),
                        "pronunciation_dict" to PropertySchema(
                            type = "object",
                            description = "Pronunciation replacements",
                            properties = mapOf(
                                "tone" to PropertySchema(
                                    type = "array",
                                    description = "Pronunciation replacement entries",
                                    items = PropertySchema("string", "Replacement entry")
                                )
                            )
                        ),
                        "voice_modify" to PropertySchema(
                            type = "object",
                            description = "Optional voice effects",
                            properties = mapOf(
                                "pitch" to PropertySchema("integer", "Pitch adjustment"),
                                "intensity" to PropertySchema("integer", "Intensity adjustment"),
                                "timbre" to PropertySchema("integer", "Timbre adjustment"),
                                "sound_effects" to PropertySchema("string", "Sound effect name")
                            )
                        ),
                        "subtitle_enable" to PropertySchema("boolean", "Generate subtitle metadata")
                    ),
                    required = listOf("text")
                )
            )
        )
    }

    override suspend fun execute(args: Map<String, Any?>): ToolResult = withContext(Dispatchers.IO) {
        val text = (args["text"] as? String)?.trim().orEmpty()
        if (text.isEmpty()) return@withContext ToolResult.error("Missing required parameter: text")
        if (text.length >= 10_000) {
            return@withContext ToolResult.error("Text must be shorter than 10,000 characters")
        }

        val model = (args["model"] as? String)?.trim().orEmpty().ifEmpty {
            MiniMaxTtsProtocol.DEFAULT_MODEL
        }
        if (model !in MiniMaxTtsProtocol.MODELS) {
            return@withContext ToolResult.error("Unsupported speech model: $model")
        }

        val provider = runCatching { configLoader.getProviderConfig("minimax") }.getOrNull()
            ?: return@withContext ToolResult.error("MiniMax provider configuration is missing")
        val apiKey = provider.apiKey?.trim().orEmpty()
        if (apiKey.isEmpty()) {
            return@withContext ToolResult.error("MiniMax API credentials are missing")
        }

        val region = (args["region"] as? String)?.trim()?.lowercase()
        if (region != null && region !in setOf("global", "china")) {
            return@withContext ToolResult.error("Unsupported region: $region")
        }
        val outputFormat = (args["output_format"] as? String)?.trim()?.lowercase() ?: "hex"
        if (outputFormat !in setOf("hex", "url")) {
            return@withContext ToolResult.error("Unsupported output format: $outputFormat")
        }

        val audioSetting = objectMap(args["audio_setting"])
        val audioFormat = (audioSetting["format"] as? String)?.trim()?.lowercase() ?: "mp3"
        if (audioFormat !in MiniMaxTtsProtocol.AUDIO_FORMATS) {
            return@withContext ToolResult.error("Unsupported audio format: $audioFormat")
        }

        val payload = JSONObject()
            .put("model", model)
            .put("text", text)
            .put("stream", false)
            .put("output_format", outputFormat)
            .put(
                "audio_setting",
                JSONObject()
                    .put("sample_rate", number(audioSetting["sample_rate"], 32_000))
                    .put("bitrate", number(audioSetting["bitrate"], 128_000))
                    .put("format", audioFormat)
                    .put("channel", number(audioSetting["channel"], 1))
            )

        (args["language_boost"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            payload.put("language_boost", it)
        }
        args["subtitle_enable"]?.let { payload.put("subtitle_enable", it as? Boolean ?: false) }
        copyObject(args, "voice_setting", payload)
        copyObject(args, "voice_modify", payload)
        copyPronunciationDictionary(args["pronunciation_dict"], payload)

        val request = Request.Builder()
            .url(MiniMaxTtsProtocol.endpoint(region, provider.baseUrl))
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                val root = runCatching { JSONObject(rawBody) }.getOrNull()
                val statusMessage = root?.optJSONObject("base_resp")?.optString("status_msg")
                    ?.takeIf { it.isNotBlank() }
                if (!response.isSuccessful) {
                    return@withContext ToolResult.error(
                        "Speech generation failed with HTTP ${response.code}" +
                            statusMessage?.let { ": $it" }.orEmpty()
                    )
                }
                if (root == null) {
                    return@withContext ToolResult.error("Speech service returned an invalid response")
                }

                val baseStatus = root.optJSONObject("base_resp")?.optInt("status_code", -1) ?: -1
                if (baseStatus != 0) {
                    return@withContext ToolResult.error(
                        statusMessage ?: "Speech generation failed with status $baseStatus"
                    )
                }
                val data = root.optJSONObject("data")
                    ?: return@withContext ToolResult.error("Speech response is missing audio data")
                val audio = data.optString("audio").trim()
                if (audio.isEmpty()) {
                    return@withContext ToolResult.error("Speech response contains empty audio data")
                }
                val dataStatus = data.optInt("status", 2)
                if (dataStatus != 2) {
                    return@withContext ToolResult.error("Speech generation returned status $dataStatus")
                }

                if (outputFormat == "url") {
                    return@withContext ToolResult.success(
                        audio,
                        mapOf("url" to audio, "model" to model, "region" to (region ?: "configured"))
                    )
                }

                val audioBytes = MiniMaxTtsProtocol.decodeHex(audio)
                val outputDir = File(workspace, "tts").apply { mkdirs() }
                val outputFile = File(
                    outputDir,
                    "speech-${System.currentTimeMillis()}-${UUID.randomUUID()}.$audioFormat"
                )
                outputFile.writeBytes(audioBytes)
                ToolResult.success(
                    outputFile.absolutePath,
                    mapOf(
                        "path" to outputFile.absolutePath,
                        "format" to audioFormat,
                        "bytes" to audioBytes.size,
                        "model" to model,
                        "region" to (region ?: "configured")
                    )
                )
            }
        } catch (e: Exception) {
            ToolResult.error("Speech generation failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun copyObject(args: Map<String, Any?>, key: String, payload: JSONObject) {
        val values = objectMap(args[key])
        if (values.isNotEmpty()) payload.put(key, JSONObject(values))
    }

    private fun copyPronunciationDictionary(value: Any?, payload: JSONObject) {
        val values = objectMap(value)
        val tones = values["tone"] as? List<*> ?: return
        payload.put("pronunciation_dict", JSONObject().put("tone", JSONArray(tones)))
    }

    private fun objectMap(value: Any?): Map<String, Any?> {
        @Suppress("UNCHECKED_CAST")
        return value as? Map<String, Any?> ?: emptyMap()
    }

    private fun number(value: Any?, default: Int): Number = value as? Number ?: default

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
