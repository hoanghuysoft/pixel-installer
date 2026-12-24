package com.techfox.pixelinstaller.presentation.setting.keystore

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.domain.keystore.KeystoreEntry
import com.techfox.pixelinstaller.domain.keystore.KeystoreStoreType
import com.techfox.pixelinstaller.util.extension.getDisplayName

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportKeystoreDialog(
    editingEntry: KeystoreEntry?,
    initialStorePassword: String = "",
    initialKeyPassword: String = "",
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onLoadAliases: (
        uri: Uri,
        preferredType: KeystoreStoreType,
        storePassword: String,
        onResult: (Result<Pair<KeystoreStoreType, List<String>>>) -> Unit,
    ) -> Unit,
    onImport: (
        uri: Uri,
        fileName: String,
        name: String,
        notes: String,
        preferredType: KeystoreStoreType,
        storePassword: String,
        alias: String,
        keyPassword: String,
        setAsDefault: Boolean,
        onError: (String) -> Unit,
    ) -> Unit,
    onUpdate: (
        id: String,
        name: String,
        notes: String,
        storePassword: String?,
        alias: String?,
        keyPassword: String?,
        setAsDefault: Boolean,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val isEditing = editingEntry != null

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf(editingEntry?.originalFileName.orEmpty()) }
    var displayName by remember { mutableStateOf(editingEntry?.name.orEmpty()) }
    var storeType by remember { mutableStateOf(editingEntry?.storeType ?: KeystoreStoreType.PKCS12) }
    var storePassword by remember { mutableStateOf(initialStorePassword) }
    var keyAlias by remember { mutableStateOf(editingEntry?.alias.orEmpty()) }
    var sameAsStorePassword by remember {
        mutableStateOf(
            if (isEditing) initialKeyPassword == initialStorePassword else true,
        )
    }
    var keyPassword by remember { mutableStateOf(initialKeyPassword) }
    var notes by remember { mutableStateOf(editingEntry?.notes.orEmpty()) }
    var setAsDefault by remember { mutableStateOf(editingEntry?.isDefault ?: false) }

    var showStorePwd by remember { mutableStateOf(false) }
    var showKeyPwd by remember { mutableStateOf(false) }
    var detectedAliases by remember { mutableStateOf<List<String>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            val fileName = context.contentResolver.getDisplayName(uri)
            selectedFileName = fileName
            storeType = KeystoreStoreType.detectFromFileName(fileName)
            if (displayName.isBlank()) {
                displayName = fileName.substringBeforeLast('.').ifBlank { fileName }
            }
            detectedAliases = emptyList()
            errorMessage = null
        }
    }

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(
                    if (isEditing) R.string.keystore_edit_title else R.string.keystore_import_title,
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // File picker (import mode only)
            if (editingEntry == null) {
                OutlinedButton(
                    onClick = {
                        runCatching { pickerLauncher.launch(arrayOf("*/*")) }
                            .onFailure {
                                Toast.makeText(
                                    context,
                                    resources.getString(R.string.error_no_file_picker),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selectedFileName.isBlank()) {
                            stringResource(R.string.keystore_pick_file_btn)
                        } else {
                            stringResource(R.string.keystore_file_selected, selectedFileName)
                        },
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.keystore_file_selected, editingEntry.originalFileName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Display name
            OutlinedTextField(
                value = displayName,
                onValueChange = {
                    displayName = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.keystore_field_name)) },
                placeholder = { Text(stringResource(R.string.keystore_field_name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Format selector (import mode)
            if (!isEditing) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.keystore_field_type),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        KeystoreStoreType.entries.forEach { type ->
                            FilterChip(
                                selected = storeType == type,
                                onClick = { storeType = type },
                                label = { Text(type.jcaType) },
                            )
                        }
                    }
                }
            }

            // Store password
            OutlinedTextField(
                value = storePassword,
                onValueChange = {
                    storePassword = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.keystore_field_store_password)) },
                singleLine = true,
                visualTransformation = if (showStorePwd) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showStorePwd = !showStorePwd }) {
                        Icon(
                            imageVector = if (showStorePwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            // Auto-detect aliases helper (import mode)
            if (!isEditing && selectedUri != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        enabled = !isBusy && storePassword.isNotEmpty(),
                        onClick = {
                            val uri = selectedUri ?: return@TextButton
                            errorMessage = null
                            onLoadAliases(uri, storeType, storePassword) { result ->
                                result.onSuccess { (detectedType, aliases) ->
                                    storeType = detectedType
                                    detectedAliases = aliases
                                    if (keyAlias.isBlank() || keyAlias !in aliases) {
                                        keyAlias = aliases.first()
                                    }
                                    Toast.makeText(
                                        context,
                                        resources.getString(R.string.keystore_aliases_loaded, aliases.size),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }.onFailure { err ->
                                    errorMessage = err.message ?: err.javaClass.simpleName
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.keystore_field_load_aliases))
                    }
                }
            }

            if (detectedAliases.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    detectedAliases.forEach { aliasOption ->
                        FilterChip(
                            selected = keyAlias == aliasOption,
                            onClick = { keyAlias = aliasOption },
                            label = { Text(aliasOption) },
                        )
                    }
                }
            }

            // Key alias
            OutlinedTextField(
                value = keyAlias,
                onValueChange = {
                    keyAlias = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.keystore_field_alias)) },
                placeholder = { Text(stringResource(R.string.keystore_field_alias_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Same password checkbox
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = sameAsStorePassword,
                    onCheckedChange = { checked ->
                        sameAsStorePassword = checked
                        if (checked) keyPassword = storePassword
                    },
                )
                Text(
                    text = stringResource(R.string.keystore_field_same_password),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (!sameAsStorePassword) {
                OutlinedTextField(
                    value = keyPassword,
                    onValueChange = {
                        keyPassword = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.keystore_field_key_password)) },
                    singleLine = true,
                    visualTransformation = if (showKeyPwd) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKeyPwd = !showKeyPwd }) {
                            Icon(
                                imageVector = if (showKeyPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.keystore_field_notes)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            // Set as default
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = setAsDefault,
                    onCheckedChange = { setAsDefault = it },
                )
                Text(
                    text = stringResource(R.string.keystore_field_set_default),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExpressiveButton(
                    onClick = onDismiss,
                    text = stringResource(R.string.cancel),
                    mode = ButtonMode.FilledTonal,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                )
                ExpressiveButton(
                    onClick = {
                        val effectiveKeyPwd = if (sameAsStorePassword) storePassword else keyPassword
                        when {
                            !isEditing && selectedUri == null ->
                                errorMessage = resources.getString(R.string.keystore_file_required)
                            displayName.isBlank() ->
                                errorMessage = resources.getString(R.string.keystore_error_name_required)
                            storePassword.isEmpty() ->
                                errorMessage = resources.getString(R.string.keystore_error_password_required)
                            keyAlias.isBlank() ->
                                errorMessage = resources.getString(R.string.keystore_error_alias_required)
                            editingEntry != null -> {
                                errorMessage = null
                                val storeChanged = storePassword != initialStorePassword
                                val keyChanged = effectiveKeyPwd != initialKeyPassword
                                onUpdate(
                                    editingEntry.id,
                                    displayName,
                                    notes,
                                    if (storeChanged) storePassword else null,
                                    keyAlias,
                                    if (keyChanged) effectiveKeyPwd else null,
                                    setAsDefault,
                                ) { err -> errorMessage = err }
                            }
                            else -> {
                                errorMessage = null
                                onImport(
                                    selectedUri!!,
                                    selectedFileName.ifBlank { "keystore" },
                                    displayName,
                                    notes,
                                    storeType,
                                    storePassword,
                                    keyAlias,
                                    effectiveKeyPwd,
                                    setAsDefault,
                                ) { err -> errorMessage = err }
                            }
                        }
                    },
                    text = stringResource(
                        if (isEditing) R.string.keystore_btn_update else R.string.keystore_btn_save,
                    ),
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                )
            }

            if (isBusy) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
        }
    }
}
