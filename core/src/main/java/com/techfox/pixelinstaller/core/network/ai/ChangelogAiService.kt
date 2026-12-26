package com.techfox.pixelinstaller.core.network.ai

data class TargetLanguage(
    val tag: String,
    val displayName: String,
)

sealed interface TranslationOutcome {
    data class Translated(val text: String) : TranslationOutcome
    data object AlreadyInTargetLanguage : TranslationOutcome
}

class ChangelogAiService(
    private val client: OpenAiCompatibleClient,
) {
    suspend fun translateChangelog(
        config: AiProviderConfig,
        changelog: String,
        targetLanguage: TargetLanguage,
    ): Result<TranslationOutcome> {
        val trimmed = changelog.trim()
        if (trimmed.isEmpty() || !ChangelogLanguageDetector.hasTranslatableText(trimmed)) {
            return Result.success(TranslationOutcome.AlreadyInTargetLanguage)
        }
        if (ChangelogLanguageDetector.isProbablySameLanguage(trimmed, targetLanguage.tag)) {
            return Result.success(TranslationOutcome.AlreadyInTargetLanguage)
        }

        val systemPrompt = buildString {
            append("You are a precise translator for Android app changelogs written in Markdown. ")
            append("Translate the text into ${targetLanguage.displayName} (${targetLanguage.tag}). ")
            append("Preserve Markdown structure, links, version numbers, package names, and code identifiers. ")
            append("If the text is already predominantly written in ${targetLanguage.displayName}, ")
            append("do NOT translate or repeat it; reply with exactly $SAME_LANGUAGE_TOKEN and nothing else. ")
            append("Otherwise, output only the translated Markdown without commentary.")
        }

        return client.chatCompletion(
            config = config,
            systemPrompt = systemPrompt,
            userPrompt = trimmed,
            temperature = 0.1,
        ).map { output ->
            parseTranslationOutput(output)
        }
    }

    suspend fun summarizeChangelog(
        config: AiProviderConfig,
        changelog: String,
        targetLanguage: TargetLanguage,
    ): Result<String> {
        val trimmed = changelog.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Changelog is empty"))
        }

        val systemPrompt = buildString {
            append("You are a concise technical assistant summarizing Android app release notes. ")
            append("Write the summary in ${targetLanguage.displayName} (${targetLanguage.tag}). ")
            append("Use 3 to 6 short Markdown bullet points highlighting the key user-facing changes, ")
            append("new features, bug fixes, and important notes. ")
            append("Do not invent details and output only the summary.")
        }

        return client.chatCompletion(
            config = config,
            systemPrompt = systemPrompt,
            userPrompt = trimmed,
            temperature = 0.2,
        )
    }

    companion object {
        const val SAME_LANGUAGE_TOKEN = "[[SAME_LANGUAGE]]"

        internal fun parseTranslationOutput(rawOutput: String): TranslationOutcome {
            val cleaned = rawOutput.trim()
            return if (cleaned.equals(SAME_LANGUAGE_TOKEN, ignoreCase = true) ||
                cleaned.contains(SAME_LANGUAGE_TOKEN, ignoreCase = true) && cleaned.length <= SAME_LANGUAGE_TOKEN.length + 6
            ) {
                TranslationOutcome.AlreadyInTargetLanguage
            } else {
                TranslationOutcome.Translated(cleaned)
            }
        }
    }
}
