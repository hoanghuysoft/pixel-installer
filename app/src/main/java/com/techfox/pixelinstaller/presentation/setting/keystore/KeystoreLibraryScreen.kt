package com.techfox.pixelinstaller.presentation.setting.keystore

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.presentation.adaptive.MaxWidthContainer
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.domain.keystore.KeystoreEntry
import com.techfox.pixelinstaller.presentation.composable.EmptyStateView
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeystoreLibraryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: KeystoreLibraryViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val keystores by viewModel.keystores.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showImportSheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<KeystoreEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<KeystoreEntry?>(null) }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.setting_keystore_library_title)) },
                navigationIcon = {
                    ExpressiveIconButton(
                        onClick = onBack,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_cd),
                        containerColor = Color.Transparent,
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            if (keystores.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        editingEntry = null
                        showImportSheet = true
                    },
                    modifier = Modifier.navigationBarsPadding(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.keystore_import_action),
                    )
                }
            }
        },
    ) { innerPadding ->
        MaxWidthContainer(
            maxWidth = 720.dp,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            if (keystores.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.Key,
                        title = stringResource(R.string.keystore_empty_title),
                        subtitle = stringResource(R.string.keystore_empty_subtitle),
                        actionLabel = stringResource(R.string.keystore_import_action),
                        onAction = {
                            editingEntry = null
                            showImportSheet = true
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    KeystoreSecurityNote()
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "security_note") {
                        KeystoreSecurityNote()
                    }
                    items(items = keystores, key = { it.id }) { entry ->
                        KeystoreEntryCard(
                            entry = entry,
                            onSetDefault = { viewModel.setDefault(entry.id) },
                            onEdit = {
                                editingEntry = entry
                                showImportSheet = true
                            },
                            onDelete = { pendingDelete = entry },
                        )
                    }
                }
            }
        }
    }

    if (showImportSheet) {
        ImportKeystoreDialog(
            editingEntry = editingEntry,
            initialStorePassword = editingEntry?.let { viewModel.decryptStorePassword(it) }.orEmpty(),
            initialKeyPassword = editingEntry?.let { viewModel.decryptKeyPassword(it) }.orEmpty(),
            isBusy = isBusy,
            onDismiss = {
                showImportSheet = false
                editingEntry = null
            },
            onLoadAliases = { uri, type, storePwd, cb ->
                viewModel.listAliases(uri, type, storePwd, cb)
            },
            onImport = { uri, fileName, name, notes, type, storePwd, alias, keyPwd, setDefault, onError ->
                viewModel.importKeystore(
                    uri = uri,
                    originalFileName = fileName,
                    name = name,
                    notes = notes,
                    preferredType = type,
                    storePassword = storePwd,
                    alias = alias,
                    keyPassword = keyPwd,
                    setAsDefault = setDefault,
                ) { result ->
                    result.onSuccess { imported ->
                        showImportSheet = false
                        editingEntry = null
                        Toast.makeText(
                            context,
                            resources.getString(R.string.keystore_imported_toast, imported.name),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }.onFailure { err ->
                        onError(err.message ?: err.javaClass.simpleName)
                    }
                }
            },
            onUpdate = { id, name, notes, storePwd, alias, keyPwd, setDefault, onError ->
                viewModel.updateKeystore(
                    id = id,
                    name = name,
                    notes = notes,
                    storePassword = storePwd,
                    alias = alias,
                    keyPassword = keyPwd,
                    setAsDefault = setDefault,
                ) { result ->
                    result.onSuccess { updated ->
                        showImportSheet = false
                        editingEntry = null
                        Toast.makeText(
                            context,
                            resources.getString(R.string.keystore_updated_toast, updated.name),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }.onFailure { err ->
                        onError(err.message ?: err.javaClass.simpleName)
                    }
                }
            },
        )
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.keystore_delete_title)) },
            text = { Text(stringResource(R.string.keystore_delete_message, entry.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        viewModel.deleteKeystore(entry.id) {
                            Toast.makeText(
                                context,
                                resources.getString(R.string.keystore_deleted_toast),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.keystore_action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
