package com.techfox.pixelinstaller.presentation.manage.inspector

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techfox.pixelinstaller.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AppInspectorViewModel(
    private val application: Application,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppInspectorUiState())
    val uiState: StateFlow<AppInspectorUiState> = _uiState.asStateFlow()

    private var currentPackageName: String = ""

    fun load(packageName: String) {
        currentPackageName = packageName
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val loaded = AppInspectorLoader.load(application, packageName)
            // No privileged backend exists, so component actions that
            // needed Root/Shizuku are unavailable.
            _uiState.value = loaded.copy(privilegedReady = false)
        }
    }

    fun launchActivity(component: AppComponentItem) {
        viewModelScope.launch {
            if (component.exported) {
                val directOk = runCatching {
                    val intent = Intent().apply {
                        setComponent(ComponentName(component.packageName, component.className))
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    application.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (directOk) return@launch
            }

            _uiState.update {
                it.copy(actionMessage = application.getString(R.string.inspector_launch_requires_privileged))
            }
        }
    }

    fun toggleComponent(component: AppComponentItem, enable: Boolean) {
        if (component.packageName == application.packageName) {
            _uiState.update {
                it.copy(actionMessage = application.getString(R.string.inspector_toggle_self_blocked))
            }
            return
        }
        // Enabling/disabling another app's components required a
        // Root/Shizuku shell; with only the system installer there is no
        // privileged path to do it.
        _uiState.update {
            it.copy(actionMessage = application.getString(R.string.manage_privileged_unavailable))
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }
}
