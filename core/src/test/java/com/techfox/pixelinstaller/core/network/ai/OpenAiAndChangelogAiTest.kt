package com.techfox.pixelinstaller.core.network.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAiAndChangelogAiTest {

    @Test
    fun `chat and models URLs normalize trailing slashes and explicit completions path`() {
        val standard = AiProviderConfig(enabled = true, baseUrl = "https://api.openai.com/v1/", model = "gpt-4o-mini")
        assertEquals("https://api.openai.com/v1/chat/completions", standard.chatCompletionsUrl())
        assertEquals("https://api.openai.com/v1/models", standard.modelsUrl())
        assertTrue(standard.isConfigured)
        assertTrue(standard.hasValidEndpointScheme())

        val fullPath = AiProviderConfig(
            enabled = true,
            baseUrl = "https://my-proxy.example/api/chat/completions",
            model = "custom-model",
        )
        assertEquals("https://my-proxy.example/api/chat/completions", fullPath.chatCompletionsUrl())
        assertEquals("https://my-proxy.example/api/models", fullPath.modelsUrl())

        val disabled = standard.copy(enabled = false)
        assertFalse(disabled.isConfigured)

        val invalidScheme = standard.copy(baseUrl = "ftp://example.com/v1")
        assertFalse(invalidScheme.hasValidEndpointScheme())
    }

    @Test
    fun `parseChatCompletionContent handles string and array content`() {
        val stringJson = """
            {"choices":[{"message":{"role":"assistant","content":"  • Fixed crash on launch\n• Added dark mode  "}}]}
        """.trimIndent()
        assertEquals(
            "• Fixed crash on launch\n• Added dark mode",
            OpenAiCompatibleClient.parseChatCompletionContent(stringJson),
        )

        val arrayJson = """
            {"choices":[{"message":{"role":"assistant","content":[{"type":"text","text":"Hello "},{"type":"text","text":"world"}]}}]}
        """.trimIndent()
        assertEquals("Hello world", OpenAiCompatibleClient.parseChatCompletionContent(arrayJson))

        assertNull(OpenAiCompatibleClient.parseChatCompletionContent("""{"choices":[]}"""))
        assertNull(OpenAiCompatibleClient.parseChatCompletionContent("not-json"))
    }

    @Test
    fun `parseModelsResponse returns distinct sorted ids`() {
        val raw = """
            {"data":[{"id":"gpt-4o"},{"id":"claude-3.5"},{"id":"gpt-4o"},{"id":"  "}]}
        """.trimIndent()
        assertEquals(listOf("claude-3.5", "gpt-4o"), OpenAiCompatibleClient.parseModelsResponse(raw))
    }

    @Test
    fun `extractErrorMessage parses OpenAI error object and falls back cleanly`() {
        val body = """{"error":{"message":"Invalid API key provided","type":"invalid_request_error"}}"""
        assertEquals("HTTP 401: Invalid API key provided", OpenAiCompatibleClient.extractErrorMessage(401, body))
        assertEquals("HTTP 500: Internal error", OpenAiCompatibleClient.extractErrorMessage(500, "Internal error"))
        assertEquals("HTTP 502", OpenAiCompatibleClient.extractErrorMessage(502, ""))
    }

    @Test
    fun `language detector skips matching languages and does not skip mismatched languages`() {
        val enNotes = """
            ## What's New in v2.3.2
            - Fixed a crash when opening large APKs from external file managers
            - Added support for custom download threads in settings
            - Improved update check reliability and removed unused code
            See https://github.com/example/app for details.
        """.trimIndent()
        assertTrue(ChangelogLanguageDetector.isProbablySameLanguage(enNotes, "en"))
        assertFalse(ChangelogLanguageDetector.isProbablySameLanguage(enNotes, "vi"))
        assertFalse(ChangelogLanguageDetector.isProbablySameLanguage(enNotes, "ja"))
        assertFalse(ChangelogLanguageDetector.isProbablySameLanguage(enNotes, "es"))

        val viNotes = """
            ## Có gì mới
            - Sửa lỗi crash khi mở tệp APK lớn từ trình quản lý tệp
            - Thêm tùy chọn cấu hình endpoint OpenAI trong phần cài đặt
            - Cải thiện tốc độ kiểm tra cập nhật
        """.trimIndent()
        assertTrue(ChangelogLanguageDetector.isProbablySameLanguage(viNotes, "vi"))
        assertFalse(ChangelogLanguageDetector.isProbablySameLanguage(viNotes, "en"))

        val jaNotes = "新しいバージョンでは、いくつかのバグを修正し、パフォーマンスを改善しました。"
        assertTrue(ChangelogLanguageDetector.isProbablySameLanguage(jaNotes, "ja"))
        assertFalse(ChangelogLanguageDetector.isProbablySameLanguage(jaNotes, "en"))

        val koNotes = "이번 업데이트에서는 앱 실행 시 발생하는 오류를 수정하고 새로운 기능을 추가했습니다."
        assertTrue(ChangelogLanguageDetector.isProbablySameLanguage(koNotes, "ko"))
        assertFalse(ChangelogLanguageDetector.isProbablySameLanguage(koNotes, "en"))

        val ruNotes = "Исправлена ошибка при установке приложений и улучшена производительность."
        assertTrue(ChangelogLanguageDetector.isProbablySameLanguage(ruNotes, "ru"))
        assertFalse(ChangelogLanguageDetector.isProbablySameLanguage(ruNotes, "uk"))

        val ukNotes = "Виправлено помилку під час встановлення додатків та покращено швидкість роботи."
        assertTrue(ChangelogLanguageDetector.isProbablySameLanguage(ukNotes, "uk"))
        assertFalse(ChangelogLanguageDetector.isProbablySameLanguage(ukNotes, "ru"))
    }

    @Test
    fun `language detector handles non-prose notes and same language token`() {
        assertFalse(ChangelogLanguageDetector.hasTranslatableText("v2.3.2\nhttps://example.com/release\n```123```"))
        assertEquals(
            TranslationOutcome.AlreadyInTargetLanguage,
            ChangelogAiService.parseTranslationOutput("[[SAME_LANGUAGE]]"),
        )
        assertEquals(
            TranslationOutcome.Translated("- Fixed bug"),
            ChangelogAiService.parseTranslationOutput("- Fixed bug"),
        )
    }

    @Test
    fun `normalizeBaseLanguageCode maps legacy Indonesian code`() {
        assertEquals("id", ChangelogLanguageDetector.normalizeBaseLanguageCode("in"))
        assertEquals("id", ChangelogLanguageDetector.normalizeBaseLanguageCode("in-ID"))
        assertEquals("pt", ChangelogLanguageDetector.normalizeBaseLanguageCode("pt-BR"))
    }
}
