package com.techfox.pixelinstaller.core.network.ai

import androidx.datastore.preferences.core.Preferences
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys

data class AiProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val requiresApiKey: Boolean = true,
)

data class AiProviderConfig(
    val enabled: Boolean = false,
    val baseUrl: String = DEFAULT_BASE_URL,
    val apiKey: String = "",
    val model: String = DEFAULT_MODEL,
) {
    val normalizedBaseUrl: String
        get() = baseUrl.trim().trimEnd('/')

    val isConfigured: Boolean
        get() = enabled && normalizedBaseUrl.isNotBlank() && model.trim().isNotBlank()

    fun hasValidEndpointScheme(): Boolean {
        val url = normalizedBaseUrl.lowercase()
        return url.startsWith("https://") || url.startsWith("http://")
    }

    fun chatCompletionsUrl(): String {
        val base = normalizedBaseUrl
        if (base.isBlank()) return ""
        return if (base.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true)) {
            base
        } else {
            "$base$CHAT_COMPLETIONS_SUFFIX"
        }
    }

    fun modelsUrl(): String {
        val base = normalizedBaseUrl
        if (base.isBlank()) return ""
        return if (base.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true)) {
            base.dropLast(CHAT_COMPLETIONS_SUFFIX.length) + MODELS_SUFFIX
        } else {
            "$base$MODELS_SUFFIX"
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_MODEL = "gpt-4o-mini"
        private const val CHAT_COMPLETIONS_SUFFIX = "/chat/completions"
        private const val MODELS_SUFFIX = "/models"

        val PRESETS: List<AiProviderPreset> = listOf(
            AiProviderPreset(
                id = "openai",
                label = "OpenAI",
                baseUrl = "https://api.openai.com/v1",
                defaultModel = "gpt-4o-mini",
            ),
            AiProviderPreset(
                id = "openrouter",
                label = "OpenRouter",
                baseUrl = "https://openrouter.ai/api/v1",
                defaultModel = "openai/gpt-4o-mini",
            ),
            AiProviderPreset(
                id = "groq",
                label = "Groq",
                baseUrl = "https://api.groq.com/openai/v1",
                defaultModel = "llama-3.3-70b-versatile",
            ),
            AiProviderPreset(
                id = "gemini",
                label = "Gemini",
                baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
                defaultModel = "gemini-2.0-flash",
            ),
            AiProviderPreset(
                id = "ollama",
                label = "Ollama",
                baseUrl = "http://127.0.0.1:11434/v1",
                defaultModel = "llama3.2",
                requiresApiKey = false,
            ),
        )

        fun fromPreferences(prefs: Preferences): AiProviderConfig = AiProviderConfig(
            enabled = prefs[SharedPrefsKeys.AI_PROVIDER_ENABLED] ?: false,
            baseUrl = prefs[SharedPrefsKeys.AI_BASE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_BASE_URL,
            apiKey = prefs[SharedPrefsKeys.AI_API_KEY].orEmpty(),
            model = prefs[SharedPrefsKeys.AI_MODEL]?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL,
        )
    }
}
