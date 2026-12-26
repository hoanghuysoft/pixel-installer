package com.techfox.pixelinstaller.updater.presentation

import android.content.Context
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.network.ai.ChangelogAiService
import com.techfox.pixelinstaller.core.network.ai.TranslationOutcome
import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.util.LocaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ChangelogViewMode {
    ORIGINAL,
    TRANSLATED,
    SUMMARY,
}

data class ChangelogAiEntry(
    val activeMode: ChangelogViewMode = ChangelogViewMode.ORIGINAL,
    val translatedText: String? = null,
    val summaryText: String? = null,
    val isTranslating: Boolean = false,
    val isSummarizing: Boolean = false,
    val alreadyInAppLanguage: Boolean = false,
    val error: String? = null,
    val lastFailedAction: ChangelogViewMode? = null,
    val targetLanguageTag: String = "",
    val targetLanguageName: String = "",
) {
    val hasAiContent: Boolean
        get() = !translatedText.isNullOrBlank() || !summaryText.isNullOrBlank()

    fun displayMarkdown(original: String): String = when (activeMode) {
        ChangelogViewMode.ORIGINAL -> original
        ChangelogViewMode.TRANSLATED -> translatedText?.takeIf { it.isNotBlank() } ?: original
        ChangelogViewMode.SUMMARY -> summaryText?.takeIf { it.isNotBlank() } ?: original
    }
}

fun changelogCacheKey(app: TrackedApp): String =
    "${app.packageName}:${app.latestVersionName.orEmpty()}:${app.releaseNotes.orEmpty().hashCode()}"

class UpdatesChangelogAiDelegate(
    private val scope: CoroutineScope,
    private val context: Context,
    private val uiState: MutableStateFlow<UpdatesUiState>,
    private val changelogAiService: ChangelogAiService,
    private val onShowMessage: (String) -> Unit,
    private val onOpenAiSettings: () -> Unit,
) {
    private val inFlightJobs = mutableMapOf<String, Job>()

    fun showOriginal(app: TrackedApp) {
        val key = changelogCacheKey(app)
        updateEntry(key) { current ->
            current.copy(activeMode = ChangelogViewMode.ORIGINAL, error = null)
        }
    }

    fun dismissError(app: TrackedApp) {
        val key = changelogCacheKey(app)
        updateEntry(key) { current ->
            current.copy(error = null)
        }
    }

    fun translate(app: TrackedApp) {
        val notes = app.releaseNotes?.trim().orEmpty()
        if (notes.isEmpty()) return

        val key = changelogCacheKey(app)
        val targetLang = LocaleHelper.getEffectiveTargetLanguage(context)
        val existing = currentEntryForLanguage(key, targetLang.tag)

        if (!existing.translatedText.isNullOrBlank()) {
            updateEntry(key) {
                existing.copy(activeMode = ChangelogViewMode.TRANSLATED, error = null)
            }
            return
        }

        if (existing.alreadyInAppLanguage) {
            updateEntry(key) {
                existing.copy(activeMode = ChangelogViewMode.ORIGINAL, error = null)
            }
            onShowMessage(context.getString(R.string.updates_changelog_ai_same_language, targetLang.displayName))
            return
        }

        val config = uiState.value.aiConfig
        if (!config.isConfigured) {
            onShowMessage(context.getString(R.string.updates_changelog_ai_not_configured))
            onOpenAiSettings()
            return
        }

        val jobKey = "$key:translate"
        if (inFlightJobs[jobKey]?.isActive == true) return

        updateEntry(key) {
            existing.copy(
                isTranslating = true,
                error = null,
                targetLanguageTag = targetLang.tag,
                targetLanguageName = targetLang.displayName,
            )
        }

        inFlightJobs[jobKey] = scope.launch {
            changelogAiService.translateChangelog(
                config = config,
                changelog = notes,
                targetLanguage = targetLang,
            ).onSuccess { outcome ->
                when (outcome) {
                    is TranslationOutcome.Translated -> {
                        updateEntry(key) { latest ->
                            latest.copy(
                                isTranslating = false,
                                translatedText = outcome.text,
                                alreadyInAppLanguage = false,
                                activeMode = ChangelogViewMode.TRANSLATED,
                                error = null,
                                targetLanguageTag = targetLang.tag,
                                targetLanguageName = targetLang.displayName,
                            )
                        }
                    }
                    TranslationOutcome.AlreadyInTargetLanguage -> {
                        updateEntry(key) { latest ->
                            latest.copy(
                                isTranslating = false,
                                alreadyInAppLanguage = true,
                                activeMode = ChangelogViewMode.ORIGINAL,
                                error = null,
                                targetLanguageTag = targetLang.tag,
                                targetLanguageName = targetLang.displayName,
                            )
                        }
                        onShowMessage(
                            context.getString(
                                R.string.updates_changelog_ai_same_language,
                                targetLang.displayName,
                            ),
                        )
                    }
                }
            }.onFailure { err ->
                updateEntry(key) { latest ->
                    latest.copy(
                        isTranslating = false,
                        error = err.message ?: "Unknown error",
                        lastFailedAction = ChangelogViewMode.TRANSLATED,
                    )
                }
            }
        }
    }

    fun summarize(app: TrackedApp) {
        val notes = app.releaseNotes?.trim().orEmpty()
        if (notes.isEmpty()) return

        val key = changelogCacheKey(app)
        val targetLang = LocaleHelper.getEffectiveTargetLanguage(context)
        val existing = currentEntryForLanguage(key, targetLang.tag)

        if (!existing.summaryText.isNullOrBlank()) {
            updateEntry(key) {
                existing.copy(activeMode = ChangelogViewMode.SUMMARY, error = null)
            }
            return
        }

        val config = uiState.value.aiConfig
        if (!config.isConfigured) {
            onShowMessage(context.getString(R.string.updates_changelog_ai_not_configured))
            onOpenAiSettings()
            return
        }

        val jobKey = "$key:summary"
        if (inFlightJobs[jobKey]?.isActive == true) return

        updateEntry(key) {
            existing.copy(
                isSummarizing = true,
                error = null,
                targetLanguageTag = targetLang.tag,
                targetLanguageName = targetLang.displayName,
            )
        }

        inFlightJobs[jobKey] = scope.launch {
            changelogAiService.summarizeChangelog(
                config = config,
                changelog = notes,
                targetLanguage = targetLang,
            ).onSuccess { summary ->
                updateEntry(key) { latest ->
                    latest.copy(
                        isSummarizing = false,
                        summaryText = summary,
                        activeMode = ChangelogViewMode.SUMMARY,
                        error = null,
                        targetLanguageTag = targetLang.tag,
                        targetLanguageName = targetLang.displayName,
                    )
                }
            }.onFailure { err ->
                updateEntry(key) { latest ->
                    latest.copy(
                        isSummarizing = false,
                        error = err.message ?: "Unknown error",
                        lastFailedAction = ChangelogViewMode.SUMMARY,
                    )
                }
            }
        }
    }

    private fun currentEntryForLanguage(key: String, targetTag: String): ChangelogAiEntry {
        val existing = uiState.value.changelogAiStates[key] ?: return ChangelogAiEntry(targetLanguageTag = targetTag)
        return if (existing.targetLanguageTag.isNotEmpty() && existing.targetLanguageTag != targetTag) {
            ChangelogAiEntry(targetLanguageTag = targetTag)
        } else {
            existing
        }
    }

    private fun updateEntry(key: String, transform: (ChangelogAiEntry) -> ChangelogAiEntry) {
        uiState.update { state ->
            val current = state.changelogAiStates[key] ?: ChangelogAiEntry()
            val updated = transform(current)
            state.copy(changelogAiStates = state.changelogAiStates + (key to updated))
        }
    }
}
