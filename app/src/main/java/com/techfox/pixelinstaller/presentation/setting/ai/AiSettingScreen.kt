package com.techfox.pixelinstaller.presentation.setting.ai

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.presentation.adaptive.MaxWidthContainer
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.presentation.setting.components.SettingsCardGroup
import com.techfox.pixelinstaller.presentation.setting.components.SettingsSegmentedCard
import com.techfox.pixelinstaller.presentation.setting.components.SettingsSwitchRow
import org.koin.androidx.compose.koinViewModel

@Composable
fun AiSettingScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiSettingViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    fun readClipboard(): String {
        val clipboard = context.getSystemService<ClipboardManager>()
        return clipboard?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty().trim()
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.setting_ai_screen_title)) },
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
    ) { innerPadding ->
        MaxWidthContainer(
            maxWidth = 680.dp,
            modifier = Modifier
                .padding(innerPadding)
                .navigationBarsPadding()
                .fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    SettingsCardGroup(
                        title = "",
                        items = listOf(
                            {
                                SettingsSwitchRow(
                                    title = stringResource(R.string.setting_ai_enable_title),
                                    subtitle = stringResource(
                                        if (uiState.enabled) {
                                            R.string.setting_ai_enable_on
                                        } else {
                                            R.string.setting_ai_enable_off
                                        },
                                    ),
                                    icon = Icons.Rounded.AutoAwesome,
                                    checked = uiState.enabled,
                                    onCheckedChange = viewModel::setEnabled,
                                )
                            },
                        ),
                    )
                }

                item {
                    SettingsCardGroup(
                        title = stringResource(R.string.setting_ai_presets_header),
                        items = listOf(
                            {
                                SettingsSegmentedCard {
                                    AiPresetsRow(
                                        currentBaseUrl = uiState.baseUrl,
                                        onSelectPreset = viewModel::applyPreset,
                                    )
                                }
                            },
                        ),
                    )
                }

                item {
                    SettingsCardGroup(
                        title = stringResource(R.string.setting_ai_endpoint_header),
                        items = listOf(
                            {
                                SettingsSegmentedCard {
                                    AiEndpointFieldsCardContent(
                                        baseUrl = uiState.baseUrl,
                                        apiKey = uiState.apiKey,
                                        model = uiState.model,
                                        isFetchingModels = uiState.isFetchingModels,
                                        modelsError = uiState.modelsError,
                                        onBaseUrlChange = viewModel::setBaseUrl,
                                        onPasteBaseUrl = {
                                            val clip = readClipboard()
                                            if (clip.isNotEmpty()) viewModel.setBaseUrl(clip)
                                        },
                                        onApiKeyChange = viewModel::setApiKey,
                                        onPasteApiKey = {
                                            val clip = readClipboard()
                                            if (clip.isNotEmpty()) viewModel.setApiKey(clip)
                                        },
                                        onModelChange = viewModel::setModel,
                                        onFetchModels = viewModel::fetchModels,
                                    )
                                }
                            },
                            {
                                SettingsSegmentedCard {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        val canTest = uiState.config.hasValidEndpointScheme() &&
                                            uiState.model.trim().isNotEmpty() &&
                                            uiState.testStatus !is AiTestStatus.Testing
                                        ExpressiveButton(
                                            onClick = viewModel::testConnection,
                                            text = stringResource(
                                                if (uiState.testStatus is AiTestStatus.Testing) {
                                                    R.string.setting_ai_testing
                                                } else {
                                                    R.string.setting_ai_test_connection
                                                },
                                            ),
                                            mode = ButtonMode.FilledTonal,
                                            icon = Icons.Rounded.NetworkCheck,
                                            enabled = canTest,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        AiTestStatusBanner(status = uiState.testStatus)
                                    }
                                }
                            },
                        ),
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.setting_ai_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (uiState.showModelsDialog && uiState.availableModels.isNotEmpty()) {
        AiModelPickerDialog(
            models = uiState.availableModels,
            selectedModel = uiState.model,
            onSelect = viewModel::selectModelFromList,
            onDismiss = viewModel::dismissModelsDialog,
        )
    }
}
