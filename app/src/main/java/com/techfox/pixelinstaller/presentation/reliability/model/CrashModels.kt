package com.techfox.pixelinstaller.presentation.reliability.model

enum class CrashType(val label: String) {
    JAVA("Java"),
    NATIVE("Native"),
    ANR("ANR"),
}

data class CrashEntry(
    val packageName: String,
    val appName: String,
    val type: CrashType,
    val timeMillis: Long,
    val text: String,
    val isSystemApp: Boolean = false,
    val isInstalled: Boolean = true,
) {
    val previewSnippet: String
        get() = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(3)
            .joinToString("\n")
}

data class AppCrashGroup(
    val packageName: String,
    val appName: String,
    val crashes: List<CrashEntry>,
) {
    val count: Int get() = crashes.size
    val lastCrashTime: Long get() = crashes.first().timeMillis
    val isSystemApp: Boolean get() = crashes.first().isSystemApp
    val isInstalled: Boolean get() = crashes.first().isInstalled
}

data class CrashFilters(
    val query: String = "",
    val type: CrashType? = null,
    /** Start of the selected day in device timezone, or null for all dates. */
    val dateStart: Long? = null,
    val systemOnly: Boolean = false,
) {
    val isActive: Boolean get() = type != null || dateStart != null || systemOnly
}

sealed interface ReliabilityRoute {
    data object Overview : ReliabilityRoute
    data class AppCrashes(val packageName: String) : ReliabilityRoute
    data class Detail(val packageName: String, val timeMillis: Long) : ReliabilityRoute
}

sealed interface CrashAiUiState {
    data object Idle : CrashAiUiState
    data object Loading : CrashAiUiState
    data class Success(val markdown: String) : CrashAiUiState
    data class Error(val message: String) : CrashAiUiState
}
