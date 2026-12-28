package com.techfox.pixelinstaller.presentation.reliability.data

import com.techfox.pixelinstaller.core.network.ai.AiProviderConfig
import com.techfox.pixelinstaller.core.network.ai.OpenAiCompatibleClient

/**
 * Analyzes Android crash logs using Pixel Installer's shared OpenAI-compatible AI client.
 */
class CrashAiAnalyzer(
    private val client: OpenAiCompatibleClient,
) {
    suspend fun analyzeCrash(
        config: AiProviderConfig,
        packageName: String,
        crashType: String,
        crashLog: String,
        replyLanguage: String,
    ): Result<String> {
        val prompt = buildPrompt(
            packageName = packageName,
            crashType = crashType,
            crashLog = crashLog,
            replyLanguage = replyLanguage,
        )
        return client.chatCompletion(
            config = config,
            systemPrompt = "You are an expert Android engineer who writes concise, structured crash diagnostics in Markdown.",
            userPrompt = prompt,
            temperature = 0.2,
        )
    }

    companion object {
        internal const val MAX_LOG_CHARS = 6000

        internal fun buildPrompt(
            packageName: String,
            crashType: String,
            crashLog: String,
            replyLanguage: String,
        ): String = buildString {
            append("You are an expert Android engineer. Analyze this Android crash log ")
            append("from the app ").append(packageName)
            append(" (").append(crashType).append(" crash) and explain it.\n\n")
            append("Reply in ").append(replyLanguage).append(", concise and structured:\n")
            append("1. Root cause (1-2 sentences)\n")
            append("2. Where it happens (class/method if visible in the log)\n")
            append("3. Suggested fix\n\n")
            append("Crash log:\n```\n")
            append(crashLog.take(MAX_LOG_CHARS))
            append("\n```")
        }
    }
}
