package com.techfox.pixelinstaller.presentation.reliability

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.network.ai.AiProviderConfig
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButtonGroup
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButtonGroupItem
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.presentation.reliability.components.AiProviderRequiredDialog
import com.techfox.pixelinstaller.presentation.reliability.components.CrashAiResultSheet
import com.techfox.pixelinstaller.presentation.reliability.components.CrashAppIcon
import com.techfox.pixelinstaller.presentation.reliability.components.CrashTypeBadge
import com.techfox.pixelinstaller.presentation.reliability.components.SystemAppBadge
import com.techfox.pixelinstaller.presentation.reliability.model.CrashAiUiState
import com.techfox.pixelinstaller.presentation.reliability.model.CrashEntry
import com.techfox.pixelinstaller.presentation.reliability.util.CrashTimeFormatter
import com.techfox.pixelinstaller.presentation.setting.ai.AiSettingActivity

@Composable
fun CrashDetailScreen(
    entry: CrashEntry,
    aiConfig: AiProviderConfig,
    aiState: CrashAiUiState,
    onAnalyzeAi: (CrashEntry) -> Unit,
    onDismissAi: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showAiRequiredDialog by remember { mutableStateOf(false) }

    fun copyText(label: String, text: String, toastRes: Int = R.string.reliability_copied) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
    }

    val actions = buildList {
        add(
            ExpressiveButtonGroupItem(
                label = stringResource(R.string.reliability_copy),
                icon = Icons.Rounded.ContentCopy,
                onClick = { copyText("crash", entry.text) },
            ),
        )
        add(
            ExpressiveButtonGroupItem(
                label = stringResource(R.string.reliability_share),
                icon = Icons.Rounded.Share,
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, entry.text)
                    }
                    context.startActivity(Intent.createChooser(send, context.getString(R.string.reliability_share)))
                },
            ),
        )
        if (entry.isInstalled) {
            add(
                ExpressiveButtonGroupItem(
                    label = stringResource(R.string.reliability_app_info),
                    icon = Icons.Rounded.Info,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", entry.packageName, null),
                                ),
                            )
                        }
                    },
                ),
            )
        }
        add(
            ExpressiveButtonGroupItem(
                label = stringResource(R.string.reliability_ai_button),
                icon = Icons.Rounded.AutoAwesome,
                onClick = {
                    if (!aiConfig.isConfigured) {
                        showAiRequiredDialog = true
                    } else {
                        onAnalyzeAi(entry)
                    }
                },
            ),
        )
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reliability_detail_title)) },
                navigationIcon = {
                    if (onBack != null) {
                        ExpressiveIconButton(
                            onClick = onBack,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            containerColor = Color.Transparent,
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // App header card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CrashAppIcon(
                        packageName = entry.packageName,
                        contentDescription = entry.appName,
                        size = 52.dp,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = entry.appName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (entry.isSystemApp) {
                                SystemAppBadge()
                            }
                        }
                        Text(
                            text = entry.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable {
                                copyText("package", entry.packageName, R.string.reliability_package_copied)
                            },
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CrashTypeBadge(type = entry.type)
                            Text(
                                text = "${CrashTimeFormatter.relative(entry.timeMillis)} · ${CrashTimeFormatter.absolute(entry.timeMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Expressive action buttons (Copy / Share / App info / AI)
            ExpressiveButtonGroup(
                items = actions,
                modifier = Modifier.fillMaxWidth(),
            )

            // Monospace selectable crash log
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = entry.text.ifBlank { stringResource(R.string.reliability_no_log) },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    CrashAiResultSheet(
        aiState = aiState,
        modelName = aiConfig.model.trim(),
        onCopy = { markdown -> copyText("ai_analysis", markdown) },
        onRetry = { onAnalyzeAi(entry) },
        onDismiss = onDismissAi,
    )

    if (showAiRequiredDialog) {
        AiProviderRequiredDialog(
            onOpenSettings = {
                showAiRequiredDialog = false
                context.startActivity(Intent(context, AiSettingActivity::class.java))
            },
            onDismiss = { showAiRequiredDialog = false },
        )
    }
}
