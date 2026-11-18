package com.mkmehmood.everydaykeys.data

import com.mkmehmood.everydaykeys.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class FurnishMode(val id: String, val label: String) {
    PROMPT("prompt", "AI Prompt"),
    TEXT("text", "Text Polish")
}

data class FurnishPreset(
    val id: String,
    val label: String,
    val mode: FurnishMode,
    val systemPrompt: String
)

/**
 * Furnishes typed/selected text and engineers high-clarity AI prompts using the DeepSeek Chat Completions API.
 * Never runs automatically; only executes when the user explicitly taps Furnish.
 */
object DeepSeekFurnisher {
    class Failure(message: String) : Exception(message)

    private const val ENDPOINT = "https://api.deepseek.com/chat/completions"
    private const val PLACEHOLDER_KEY = "DEEPSEEK_API_KEY_DEFAULT_VALUE"
    const val MAX_INPUT_CHARS = 3500

    val promptPresets: List<FurnishPreset> = listOf(
        FurnishPreset(
            id = "enhance",
            label = "Enhance",
            mode = FurnishMode.PROMPT,
            systemPrompt = "You are a senior prompt engineer. Transform the user's rough idea into a clear, actionable, high-performing AI prompt with role framing, explicit goal, helpful constraints, and expected output format. Return ONLY the furnished prompt without meta commentary."
        ),
        FurnishPreset(
            id = "structured",
            label = "Structured",
            mode = FurnishMode.PROMPT,
            systemPrompt = "Rewrite the user's input into a structured AI prompt organized cleanly with concise sections: Role, Objective, Requirements, Constraints, and Output Format. Return ONLY the furnished prompt."
        ),
        FurnishPreset(
            id = "code",
            label = "Dev / Code",
            mode = FurnishMode.PROMPT,
            systemPrompt = "Rewrite the user's request into a precision software-engineering AI prompt specifying architecture/language expectations, edge-case handling, clean modular code, and verification criteria. Return ONLY the furnished prompt."
        ),
        FurnishPreset(
            id = "system",
            label = "System",
            mode = FurnishMode.PROMPT,
            systemPrompt = "Convert the user's intent into a crisp, reusable LLM system instruction defining persona, boundaries, tone, reasoning discipline, and response formatting rules. Return ONLY the system prompt."
        ),
        FurnishPreset(
            id = "custom_prompt",
            label = "Custom",
            mode = FurnishMode.PROMPT,
            systemPrompt = "Transform and furnish the user's input into an effective, well-structured AI prompt. Return ONLY the furnished prompt."
        )
    )

    val textPresets: List<FurnishPreset> = listOf(
        FurnishPreset(
            id = "polish",
            label = "Polish",
            mode = FurnishMode.TEXT,
            systemPrompt = "Fix grammar, spelling, punctuation, and flow while keeping the author's original meaning, language, and natural voice. Return ONLY the furnished text."
        ),
        FurnishPreset(
            id = "professional",
            label = "Professional",
            mode = FurnishMode.TEXT,
            systemPrompt = "Rewrite the text in a clear, polished, professional tone suitable for work emails, proposals, or documentation. Preserve all facts. Return ONLY the rewritten text."
        ),
        FurnishPreset(
            id = "concise",
            label = "Concise",
            mode = FurnishMode.TEXT,
            systemPrompt = "Tighten the text to be crisp, direct, and concise while preserving every important detail. Return ONLY the shortened text."
        ),
        FurnishPreset(
            id = "friendly",
            label = "Friendly",
            mode = FurnishMode.TEXT,
            systemPrompt = "Rewrite the text in a warm, polite, natural, and approachable tone while keeping the meaning intact. Return ONLY the rewritten text."
        ),
        FurnishPreset(
            id = "expand",
            label = "Expand",
            mode = FurnishMode.TEXT,
            systemPrompt = "Expand the user's brief notes into clear, well-structured, natural prose without inventing false facts. Return ONLY the expanded text."
        ),
        FurnishPreset(
            id = "custom_text",
            label = "Custom",
            mode = FurnishMode.TEXT,
            systemPrompt = "Polish and improve the user's text cleanly. Return ONLY the furnished text."
        )
    )

    fun presetsFor(mode: FurnishMode): List<FurnishPreset> =
        if (mode == FurnishMode.PROMPT) promptPresets else textPresets

    fun presetById(mode: FurnishMode, id: String): FurnishPreset =
        presetsFor(mode).firstOrNull { it.id == id } ?: presetsFor(mode).first()

    fun resolveApiKey(userKey: String): String {
        val cleaned = userKey.trim()
        if (cleaned.isNotEmpty() && cleaned != PLACEHOLDER_KEY) return cleaned
        val buildKey = BuildConfig.DEEPSEEK_API_KEY.trim()
        return if (buildKey.isNotEmpty() && buildKey != PLACEHOLDER_KEY) buildKey else ""
    }

    fun hasConfiguredKey(userKey: String): Boolean = resolveApiKey(userKey).isNotEmpty()

    internal fun buildSystemPrompt(
        preset: FurnishPreset,
        customPromptGuidance: String = "",
        customTextGuidance: String = ""
    ): String {
        val extra = when {
            preset.id == "custom_prompt" && customPromptGuidance.isNotBlank() ->
                "Apply this user instruction strictly: ${customPromptGuidance.trim()}"
            preset.id == "custom_text" && customTextGuidance.isNotBlank() ->
                "Apply this user instruction strictly: ${customTextGuidance.trim()}"
            preset.mode == FurnishMode.TEXT && customTextGuidance.isNotBlank() ->
                "Additional style guidance: ${customTextGuidance.trim()}"
            preset.mode == FurnishMode.PROMPT && customPromptGuidance.isNotBlank() ->
                "Additional prompt guidance: ${customPromptGuidance.trim()}"
            else -> ""
        }
        return if (extra.isEmpty()) preset.systemPrompt else "${preset.systemPrompt}\n$extra"
    }

    internal fun buildRequestJson(
        input: String,
        model: String,
        systemPrompt: String
    ): String {
        val safeModel = if (model == "deepseek-reasoner") "deepseek-reasoner" else "deepseek-chat"
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", input.take(MAX_INPUT_CHARS)))
        val payload = JSONObject()
            .put("model", safeModel)
            .put("messages", messages)
            .put("stream", false)
            .put("max_tokens", 1400)
        if (safeModel != "deepseek-reasoner") {
            payload.put("temperature", 0.35)
        }
        return payload.toString()
    }

    internal fun parseResponseBody(code: Int, body: String): String {
        val json = runCatching { JSONObject(body) }.getOrNull()
        if (code !in 200..299) {
            val apiMsg = json?.optJSONObject("error")?.optString("message").orEmpty().trim()
            throw Failure(
                when (code) {
                    401 -> "DeepSeek rejected the API key. Check your key in Settings."
                    402 -> "DeepSeek account balance is insufficient."
                    429 -> "DeepSeek rate limit reached. Wait a moment and try again."
                    else -> apiMsg.ifBlank { "DeepSeek returned HTTP $code" }
                }
            )
        }
        if (json == null) throw Failure("DeepSeek returned an unreadable reply (HTTP $code)")
        val choices = json.optJSONArray("choices")
        val msg = choices?.optJSONObject(0)?.optJSONObject("message")
        val content = msg?.optString("content").orEmpty().trim()
        if (content.isBlank()) throw Failure("DeepSeek returned an empty response")
        return content
    }

    suspend fun furnish(
        text: String,
        preset: FurnishPreset,
        apiKey: String,
        model: String = "deepseek-chat",
        customPromptGuidance: String = "",
        customTextGuidance: String = ""
    ): String = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw Failure("Type or select some text first")
        val key = resolveApiKey(apiKey)
        if (key.isEmpty()) {
            throw Failure("Add your DeepSeek API key in Settings > DeepSeek AI Furnish")
        }
        val sysPrompt = buildSystemPrompt(preset, customPromptGuidance, customTextGuidance)
        val payload = buildRequestJson(trimmed, model, sysPrompt)
        val (code, body) = postJson(ENDPOINT, payload, key)
        parseResponseBody(code, body)
    }

    private fun postJson(url: String, jsonBody: String, apiKey: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 30_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            conn.setRequestProperty("Authorization", "Bearer $apiKey")
            conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.readText()
                .orEmpty()
            return code to body
        } catch (_: IOException) {
            throw Failure("No connection. Check your internet and try again.")
        } finally {
            conn.disconnect()
        }
    }
}
