package com.techfox.pixelinstaller.presentation.setting.keystore

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techfox.pixelinstaller.domain.keystore.KeystoreEntry
import com.techfox.pixelinstaller.domain.keystore.KeystoreRepository
import com.techfox.pixelinstaller.domain.keystore.KeystoreStoreType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class KeystoreLibraryViewModel(
    private val repository: KeystoreRepository,
) : ViewModel() {

    val keystores: StateFlow<List<KeystoreEntry>> = repository.keystores

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun listAliases(
        uri: Uri,
        preferredType: KeystoreStoreType,
        storePassword: String,
        onResult: (Result<Pair<KeystoreStoreType, List<String>>>) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.listAliases(uri, preferredType, storePassword)
            _isBusy.value = false
            onResult(result)
        }
    }

    fun importKeystore(
        uri: Uri,
        originalFileName: String,
        name: String,
        notes: String,
        preferredType: KeystoreStoreType,
        storePassword: String,
        alias: String,
        keyPassword: String,
        setAsDefault: Boolean,
        onResult: (Result<KeystoreEntry>) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.importKeystore(
                uri = uri,
                originalFileName = originalFileName,
                name = name,
                notes = notes,
                preferredType = preferredType,
                storePassword = storePassword,
                alias = alias,
                keyPassword = keyPassword,
                setAsDefault = setAsDefault,
            )
            _isBusy.value = false
            onResult(result)
        }
    }

    fun updateKeystore(
        id: String,
        name: String,
        notes: String,
        storePassword: String?,
        alias: String?,
        keyPassword: String?,
        setAsDefault: Boolean,
        onResult: (Result<KeystoreEntry>) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateKeystoreDetails(
                id = id,
                name = name,
                notes = notes,
                storePassword = storePassword,
                alias = alias,
                keyPassword = keyPassword,
                setAsDefault = setAsDefault,
            )
            _isBusy.value = false
            onResult(result)
        }
    }

    fun setDefault(id: String) {
        viewModelScope.launch {
            repository.setDefaultKeystore(id)
        }
    }

    fun deleteKeystore(id: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteKeystore(id)
            onDone()
        }
    }

    fun decryptStorePassword(entry: KeystoreEntry): String = repository.decryptStorePassword(entry)
    fun decryptKeyPassword(entry: KeystoreEntry): String = repository.decryptKeyPassword(entry)
}
