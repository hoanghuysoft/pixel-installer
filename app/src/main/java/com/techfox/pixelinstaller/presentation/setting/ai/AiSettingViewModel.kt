package com.techfox.pixelinstaller.presentation.setting.ai

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.network.ai.AiConnectionTestResult
import com.techfox.pixelinstaller.core.network.ai.AiProviderConfig
import com.techfox.pixelinstaller.core.network.ai.AiProviderPreset
import com.techfox.pixelinstaller.core.network.ai.OpenAiCompatibleClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AiTestStatus {
    data object Idle : AiTestStatus
    data object Testing : AiTestStatus
    data class Success(val result: AiConnectionTestResult) : AiTestStatus
    data class Error(val message: String) : AiTestStatus
}

data class AiSettingUiState(
    val enabled: Boolean = false,
    val baseUrl: String = AiProviderConfig.DEFAULT_BASE_URL,
    val apiKey: String = "",
    val model: String = AiProviderConfig.DEFAULT_MODEL,
    val isFetchingModels: Boolean = false,
    val availableModels: List<String> = emptyList(),
    val showModelsDialog: Boolean = false,
    val modelsMessage: String? = null,
    val modelsError: String? = null,
    val testStatus: AiTestStatus = AiTestStatus.Idle,
) {
    val config: AiProviderConfig
        get() = AiProviderConfig(
            enabled = enabled,
            baseUrl = baseUrl,
            apiKey = apiKey,
            model = model,
        )
}

private data class AiTransientState(
    val isFetchingModels: Boolean = false,
    val availableModels: List<String> = emptyList(),
    val showModelsDialog: Boolean = false,
    val modelsMessage: String? = null,
    val modelsError: String? = null,
    val testStatus: AiTestStatus = AiTestStatus.Idle,
)

class AiSettingViewModel(
    private val application: Application,
    private val aiClient: OpenAiCompatibleClient,
) : ViewModel() {

    private val dataStore = application.dataStore
    private val transientState = MutableStateFlow(AiTransientState())

    val uiState: StateFlow<AiSettingUiState> = combine(
        dataStore.data,
        transientState,
    ) { prefs, transient ->
        val config = AiProviderConfig.fromPreferences(prefs)
        AiSettingUiState(
            enabled = config.enabled,
            baseUrl = prefs[SharedPrefsKeys.AI_BASE_URL] ?: AiProviderConfig.DEFAULT_BASE_URL,
            apiKey = config.apiKey,
            model = prefs[SharedPrefsKeys.AI_MODEL] ?: AiProviderConfig.DEFAULT_MODEL,
            isFetchingModels = transient.isFetchingModels,
            availableModels = transient.availableModels,
            showModelsDialog = transient.showModelsDialog,
            modelsMessage = transient.modelsMessage,
            modelsError = transient.modelsError,
            testStatus = transient.testStatus,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AiSettingUiState())

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[SharedPrefsKeys.AI_PROVIDER_ENABLED] = enabled
            }
        }
    }

    fun setBaseUrl(url: String) {
        transientState.update { it.copy(testStatus = AiTestStatus.Idle, modelsError = null, modelsMessage = null) }
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[SharedPrefsKeys.AI_BASE_URL] = url
            }
        }
    }

    fun setApiKey(key: String) {
        transientState.update { it.copy(testStatus = AiTestStatus.Idle, modelsError = null) }
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[SharedPrefsKeys.AI_API_KEY] = key.trim()
            }
        }
    }

    fun setModel(model: String) {
        transientState.update { it.copy(testStatus = AiTestStatus.Idle) }
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[SharedPrefsKeys.AI_MODEL] = model
            }
        }
    }

    fun applyPreset(preset: AiProviderPreset) {
        transientState.update {
            it.copy(
                testStatus = AiTestStatus.Idle,
                availableModels = emptyList(),
                modelsError = null,
                modelsMessage = null,
            )
        }
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[SharedPrefsKeys.AI_BASE_URL] = preset.baseUrl
                prefs[SharedPrefsKeys.AI_MODEL] = preset.defaultModel
            }
        }
    }

    fun fetchModels() {
        if (transientState.value.isFetchingModels) return
        viewModelScope.launch {
            val currentConfig = currentPersistedConfig()
            transientState.update {
                it.copy(isFetchingModels = true, modelsError = null, modelsMessage = null)
            }
            aiClient.fetchModels(currentConfig)
                .onSuccess { models ->
                    transientState.update {
                        it.copy(
                            isFetchingModels = false,
                            availableModels = models,
                            showModelsDialog = true,
                            modelsError = null,
                        )
                    }
                }
                .onFailure { err ->
                    transientState.update {
                        it.copy(
                            isFetchingModels = false,
                            modelsError = err.message ?: "Failed to load models",
                        )
                    }
                }
        }
    }

    fun dismissModelsDialog() {
        transientState.update { it.copy(showModelsDialog = false) }
    }

    fun selectModelFromList(modelId: String) {
        transientState.update {
            it.copy(
                showModelsDialog = false,
                testStatus = AiTestStatus.Idle,
            )
        }
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[SharedPrefsKeys.AI_MODEL] = modelId
            }
        }
    }

    fun testConnection() {
        if (transientState.value.testStatus is AiTestStatus.Testing) return
        viewModelScope.launch {
            val currentConfig = currentPersistedConfig()
            transientState.update { it.copy(testStatus = AiTestStatus.Testing) }
            aiClient.testConnection(currentConfig)
                .onSuccess { result ->
                    transientState.update { it.copy(testStatus = AiTestStatus.Success(result)) }
                }
                .onFailure { err ->
                    transientState.update {
                        it.copy(testStatus = AiTestStatus.Error(err.message ?: "Unknown error"))
                    }
                }
        }
    }

    private suspend fun currentPersistedConfig(): AiProviderConfig {
        val prefs = dataStore.data.first()
        return AiProviderConfig.fromPreferences(prefs).copy(enabled = true)
    }
}
