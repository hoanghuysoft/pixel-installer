package com.techfox.pixelinstaller.updater.presentation

sealed interface UpdatesUiEvent {
    data class ShowToast(val message: String) : UpdatesUiEvent
    data object OpenAiSettings : UpdatesUiEvent
}
