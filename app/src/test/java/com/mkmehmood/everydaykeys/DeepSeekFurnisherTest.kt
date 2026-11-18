package com.mkmehmood.everydaykeys

import com.mkmehmood.everydaykeys.data.DeepSeekFurnisher
import com.mkmehmood.everydaykeys.data.Defs
import com.mkmehmood.everydaykeys.data.FurnishMode
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekFurnisherTest {

    @Test
    fun requestJsonBuildsChatCompletionsPayload() {
        val preset = DeepSeekFurnisher.presetById(FurnishMode.PROMPT, "structured")
        val sys = DeepSeekFurnisher.buildSystemPrompt(preset, customPromptGuidance = "Include edge cases")
        val body = DeepSeekFurnisher.buildRequestJson("make a backup app", "deepseek-chat", sys)
        val json = JSONObject(body)
        assertEquals("deepseek-chat", json.getString("model"))
        assertFalse(json.getBoolean("stream"))
        assertTrue(json.has("temperature"))
        val messages = json.getJSONArray("messages")
        assertEquals(2, messages.length())
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertTrue(messages.getJSONObject(0).getString("content").contains("Include edge cases"))
        assertEquals("user", messages.getJSONObject(1).getString("role"))
        assertEquals("make a backup app", messages.getJSONObject(1).getString("content"))
    }

    @Test
    fun reasonerModelOmitsTemperature() {
        val preset = DeepSeekFurnisher.presetById(FurnishMode.TEXT, "polish")
        val body = DeepSeekFurnisher.buildRequestJson("hello wrld", "deepseek-reasoner", preset.systemPrompt)
        val json = JSONObject(body)
        assertEquals("deepseek-reasoner", json.getString("model"))
        assertFalse(json.has("temperature"))
    }

    @Test
    fun parseResponseExtractsMessageContent() {
        val raw = """{"choices":[{"message":{"role":"assistant","content":"  Furnished prompt ready.  "}}]}"""
        assertEquals("Furnished prompt ready.", DeepSeekFurnisher.parseResponseBody(200, raw))
    }

    @Test(expected = DeepSeekFurnisher.Failure::class)
    fun parseResponseRejectsUnauthorizedKey() {
        DeepSeekFurnisher.parseResponseBody(401, """{"error":{"message":"invalid api key"}}""")
    }

    @Test
    fun resolveApiKeyIgnoresPlaceholderAndTrimsUserKey() {
        assertEquals("sk-test-123", DeepSeekFurnisher.resolveApiKey("  sk-test-123  "))
        assertFalse(DeepSeekFurnisher.resolveApiKey("DEEPSEEK_API_KEY_DEFAULT_VALUE") == "DEEPSEEK_API_KEY_DEFAULT_VALUE")
    }

    @Test
    fun settingsDefaultsExposeHapticsDeveloperAndDeepSeek() {
        assertEquals("true", Defs.default("vibrate"))
        assertEquals("system", Defs.default("vibMode"))
        assertEquals("true", Defs.default("vibrateTools"))
        assertEquals("15", Defs.default("vibMs"))
        assertEquals("deepseek-chat", Defs.default("deepseekModel"))
        assertEquals("prompt", Defs.default("deepseekDefaultMode"))
        assertEquals("Mahmood Khan", Defs.default("devName"))
        assertEquals("@mkmehmood", Defs.default("devHandle"))
        assertEquals("3Mahmoodkhan@gmail.com", Defs.default("devEmail"))
    }
}
