package com.techfox.pixelinstaller.presentation.reliability

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.network.ai.AiProviderConfig
import com.techfox.pixelinstaller.presentation.reliability.data.CrashAiAnalyzer
import com.techfox.pixelinstaller.presentation.reliability.data.CrashRepository
import com.techfox.pixelinstaller.presentation.reliability.model.AppCrashGroup
import com.techfox.pixelinstaller.presentation.reliability.model.CrashAiUiState
import com.techfox.pixelinstaller.presentation.reliability.model.CrashEntry
import com.techfox.pixelinstaller.presentation.reliability.model.CrashFilters
import com.techfox.pixelinstaller.presentation.reliability.model.CrashType
import com.techfox.pixelinstaller.presentation.reliability.util.CrashPermissionsHelper
import com.techfox.pixelinstaller.util.LocaleHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReliabilityUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val groups: List<AppCrashGroup> = emptyList(),
    val groupsByType: Map<CrashType?, List<AppCrashGroup>> = emptyMap(),
    val filters: CrashFilters = CrashFilters(),
    val totalCrashCount: Int = 0,
    val javaCount: Int = 0,
    val nativeCount: Int = 0,
    val anrCount: Int = 0,
    val grantedPermissionCount: Int = 0,
    val totalPermissionCount: Int = CrashPermissionsHelper.REQUIRED.size,
    val error: String? = null,
    val isPermissionError: Boolean = false,
    val aiState: CrashAiUiState = CrashAiUiState.Idle,
)

class ReliabilityViewModel(
    application: Application,
    private val repository: CrashRepository,
    private val aiAnalyzer: CrashAiAnalyzer,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        ReliabilityUiState(
            grantedPermissionCount = CrashPermissionsHelper.grantedCount(application),
        ),
    )
    val uiState: StateFlow<ReliabilityUiState> = _uiState.asStateFlow()

    val aiConfig: StateFlow<AiProviderConfig> = application.dataStore.data
        .map { AiProviderConfig.fromPreferences(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AiProviderConfig(),
        )

    private var allEntries: List<CrashEntry> = emptyList()
    private var filteredGroups: List<AppCrashGroup> = emptyList()
    private var loadJob: Job? = null
    private var aiJob: Job? = null
    private var lastLoadTime = 0L

    init {
        load(initial = true, silent = false)
    }

    fun reload() {
        refreshPermissionCount()
        load(initial = false, silent = false)
    }

    fun refreshIfStale() {
        refreshPermissionCount()
        if (System.currentTimeMillis() - lastLoadTime > STALE_MS) {
            load(initial = false, silent = true)
        }
    }

    fun refreshPermissionCount() {
        val count = CrashPermissionsHelper.grantedCount(getApplication())
        _uiState.update { it.copy(grantedPermissionCount = count) }
    }

    private fun load(initial: Boolean, silent: Boolean) {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = initial,
                    isRefreshing = !initial && !silent,
                    error = null,
                    isPermissionError = false,
                )
            }
            repository.loadAll()
                .onSuccess { entries ->
                    allEntries = entries
                    lastLoadTime = System.currentTimeMillis()
                    emitFiltered()
                }
                .onFailure { e ->
                    val app = getApplication<Application>()
                    val isPerm = e is SecurityException
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isPermissionError = isPerm,
                            error = if (isPerm) {
                                app.getString(R.string.reliability_error_permission)
                            } else {
                                app.getString(R.string.reliability_error_generic, e.message ?: "Unknown")
                            },
                        )
                    }
                }
        }
    }

    fun setQuery(query: String) = updateFilters { it.copy(query = query) }
    fun setType(type: CrashType?) = updateFilters { it.copy(type = type) }
    fun setDateStart(start: Long?) = updateFilters { it.copy(dateStart = start) }
    fun setSystemOnly(only: Boolean) = updateFilters { it.copy(systemOnly = only) }
    fun clearFilters() = updateFilters { CrashFilters() }

    private fun updateFilters(transform: (CrashFilters) -> CrashFilters) {
        val current = _uiState.value.filters
        val next = transform(current)
        if (next == current) return
        _uiState.update { it.copy(filters = next, error = null, isPermissionError = false) }
        emitFiltered()
    }

    private fun emitFiltered() {
        val filters = _uiState.value.filters
        var scopedByDateAndSystem = allEntries
        filters.dateStart?.let { start ->
            val end = start + DAY_MS
            scopedByDateAndSystem = scopedByDateAndSystem.filter { it.timeMillis in start until end }
        }
        if (filters.systemOnly) {
            scopedByDateAndSystem = scopedByDateAndSystem.filter { it.isSystemApp }
        }

        val javaCount = scopedByDateAndSystem.count { it.type == CrashType.JAVA }
        val nativeCount = scopedByDateAndSystem.count { it.type == CrashType.NATIVE }
        val anrCount = scopedByDateAndSystem.count { it.type == CrashType.ANR }

        val q = filters.query.trim().lowercase()
        fun groupsForType(type: CrashType?): List<AppCrashGroup> {
            val typeEntries = type?.let { t -> scopedByDateAndSystem.filter { it.type == t } }
                ?: scopedByDateAndSystem
            val grouped = CrashRepository.groupByApp(typeEntries)
            return if (q.isEmpty()) {
                grouped
            } else {
                grouped.filter {
                    it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                }
            }
        }

        val entries = filters.type?.let { t ->
            scopedByDateAndSystem.filter { it.type == t }
        } ?: scopedByDateAndSystem
        filteredGroups = CrashRepository.groupByApp(entries)

        val groupsByType = mapOf<CrashType?, List<AppCrashGroup>>(
            null to groupsForType(null),
            CrashType.JAVA to groupsForType(CrashType.JAVA),
            CrashType.NATIVE to groupsForType(CrashType.NATIVE),
            CrashType.ANR to groupsForType(CrashType.ANR),
        )
        val groups = groupsByType[filters.type].orEmpty()
        _uiState.update {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                groups = groups,
                groupsByType = groupsByType,
                totalCrashCount = scopedByDateAndSystem.size,
                javaCount = javaCount,
                nativeCount = nativeCount,
                anrCount = anrCount,
            )
        }
    }

    fun groupFor(packageName: String): AppCrashGroup? =
        filteredGroups.firstOrNull { it.packageName == packageName }
            ?: CrashRepository.groupByApp(allEntries).firstOrNull { it.packageName == packageName }

    fun entryFor(packageName: String, timeMillis: Long): CrashEntry? =
        allEntries.firstOrNull { it.packageName == packageName && it.timeMillis == timeMillis }

    fun analyzeWithAi(entry: CrashEntry) {
        val config = aiConfig.value
        if (!config.isConfigured) return
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiState = CrashAiUiState.Loading) }
            val app = getApplication<Application>()
            val replyLanguage = LocaleHelper.getEffectiveTargetLanguage(app).displayName
            aiAnalyzer.analyzeCrash(
                config = config,
                packageName = entry.packageName,
                crashType = entry.type.label,
                crashLog = entry.text,
                replyLanguage = replyLanguage,
            ).onSuccess { markdown ->
                _uiState.update { it.copy(aiState = CrashAiUiState.Success(markdown)) }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        aiState = CrashAiUiState.Error(
                            app.getString(R.string.reliability_ai_failed, e.message ?: "Unknown"),
                        ),
                    )
                }
            }
        }
    }

    fun dismissAiSheet() {
        aiJob?.cancel()
        _uiState.update { it.copy(aiState = CrashAiUiState.Idle) }
    }

    private companion object {
        const val STALE_MS = 15_000L
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
