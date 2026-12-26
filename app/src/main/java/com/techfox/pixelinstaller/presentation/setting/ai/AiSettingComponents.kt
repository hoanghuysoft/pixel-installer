package com.techfox.pixelinstaller.presentation.setting.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.network.ai.AiProviderConfig
import com.techfox.pixelinstaller.core.network.ai.AiProviderPreset
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiPresetsRow(
    currentBaseUrl: String,
    onSelectPreset: (AiProviderPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val normalizedCurrent = currentBaseUrl.trim().trimEnd('/')
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AiProviderConfig.PRESETS.forEach { preset ->
            val selected = normalizedCurrent.equals(preset.baseUrl, ignoreCase = true)
            FilterChip(
                selected = selected,
                onClick = { onSelectPreset(preset) },
                label = { Text(preset.label) },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
internal fun AiEndpointFieldsCardContent(
    baseUrl: String,
    apiKey: String,
    model: String,
    isFetchingModels: Boolean,
    modelsError: String?,
    onBaseUrlChange: (String) -> Unit,
    onPasteBaseUrl: () -> Unit,
    onApiKeyChange: (String) -> Unit,
    onPasteApiKey: () -> Unit,
    onModelChange: (String) -> Unit,
    onFetchModels: () -> Unit,
) {
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    val trimmedUrl = baseUrl.trim()
    val urlInvalid = trimmedUrl.isNotEmpty() &&
        !trimmedUrl.startsWith("https://", ignoreCase = true) &&
        !trimmedUrl.startsWith("http://", ignoreCase = true)

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = baseUrl,
            onValueChange = onBaseUrlChange,
            label = { Text(stringResource(R.string.setting_ai_base_url_label)) },
            placeholder = { Text(stringResource(R.string.setting_ai_base_url_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = textFieldColors,
            leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (baseUrl.isNotEmpty()) {
                        ExpressiveIconButton(
                            onClick = { onBaseUrlChange("") },
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(android.R.string.cancel),
                            containerColor = Color.Transparent,
                        )
                    }
                    ExpressiveIconButton(
                        onClick = onPasteBaseUrl,
                        icon = Icons.Rounded.ContentPaste,
                        contentDescription = stringResource(R.string.source_download_paste),
                        containerColor = Color.Transparent,
                    )
                }
            },
            isError = urlInvalid,
            supportingText = {
                Text(
                    text = if (urlInvalid) {
                        stringResource(R.string.setting_ai_base_url_invalid)
                    } else {
                        stringResource(R.string.setting_ai_base_url_hint)
                    },
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
        )

        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKeyChange,
            label = { Text(stringResource(R.string.setting_ai_api_key_label)) },
            placeholder = { Text(stringResource(R.string.setting_ai_api_key_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = textFieldColors,
            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (apiKey.isNotEmpty()) {
                        ExpressiveIconButton(
                            onClick = { showApiKey = !showApiKey },
                            icon = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = stringResource(
                                if (showApiKey) R.string.setting_ai_hide_key else R.string.setting_ai_show_key,
                            ),
                            containerColor = Color.Transparent,
                        )
                    }
                    ExpressiveIconButton(
                        onClick = onPasteApiKey,
                        icon = Icons.Rounded.ContentPaste,
                        contentDescription = stringResource(R.string.source_download_paste),
                        containerColor = Color.Transparent,
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
        )

        OutlinedTextField(
            value = model,
            onValueChange = onModelChange,
            label = { Text(stringResource(R.string.setting_ai_model_label)) },
            placeholder = { Text(stringResource(R.string.setting_ai_model_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = textFieldColors,
            leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null) },
            trailingIcon = {
                if (model.isNotEmpty()) {
                    ExpressiveIconButton(
                        onClick = { onModelChange("") },
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(android.R.string.cancel),
                        containerColor = Color.Transparent,
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!modelsError.isNullOrBlank()) {
                Text(
                    text = modelsError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            ExpressiveButton(
                onClick = onFetchModels,
                text = stringResource(
                    if (isFetchingModels) R.string.setting_ai_fetching_models else R.string.setting_ai_fetch_models,
                ),
                mode = ButtonMode.Outline,
                icon = if (isFetchingModels) null else Icons.Rounded.Refresh,
                enabled = !isFetchingModels && !urlInvalid && trimmedUrl.isNotEmpty(),
                height = 38.dp,
            )
        }
    }
}

@Composable
internal fun AiTestStatusBanner(
    status: AiTestStatus,
    modifier: Modifier = Modifier,
) {
    when (status) {
        AiTestStatus.Idle -> Unit
        AiTestStatus.Testing -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.setting_ai_testing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        is AiTestStatus.Success -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    val text = if (status.result.replyPreview.isNotBlank()) {
                        stringResource(
                            R.string.setting_ai_test_success_with_reply,
                            status.result.latencyMs,
                            status.result.replyPreview,
                        )
                    } else {
                        stringResource(R.string.setting_ai_test_success, status.result.latencyMs)
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
        is AiTestStatus.Error -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.setting_ai_test_failed, status.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AiModelPickerDialog(
    models: List<String>,
    selectedModel: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(models, query) {
        if (query.isBlank()) models
        else models.filter { it.contains(query.trim(), ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(stringResource(R.string.setting_ai_models_dialog_title))
                Text(
                    text = stringResource(R.string.setting_ai_models_loaded, models.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.setting_ai_models_search_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    items(filtered, key = { it }) { modelId ->
                        val isSelected = modelId == selectedModel.trim()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(modelId) }
                                .padding(horizontal = 4.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = modelId,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
