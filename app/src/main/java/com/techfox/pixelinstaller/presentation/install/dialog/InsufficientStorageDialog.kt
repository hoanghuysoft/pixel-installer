package com.techfox.pixelinstaller.presentation.install.dialog

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import kotlinx.coroutines.launch

data class StorageWarningInfo(
    val freeBytes: Long,
    val requiredBytes: Long,
) {
    companion object {
        fun create(requiredBytes: Long = 0L): StorageWarningInfo {
            val stats = com.techfox.pixelinstaller.core.util.StorageUtil.getStorageStats()
            val needed = if (requiredBytes > 0L) {
                (requiredBytes * 2).coerceAtLeast(com.techfox.pixelinstaller.core.util.StorageUtil.MIN_STORAGE_HEADROOM_BYTES)
            } else {
                com.techfox.pixelinstaller.core.util.StorageUtil.MIN_STORAGE_HEADROOM_BYTES
            }
            return StorageWarningInfo(stats.freeBytes, needed)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsufficientStorageSheet(
    warningInfo: StorageWarningInfo,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded),
    )

    val scope = rememberCoroutineScope()
    val formattedRequired = Formatter.formatShortFileSize(context, warningInfo.requiredBytes)
    val formattedFree = Formatter.formatShortFileSize(context, warningInfo.freeBytes)

    val dismiss: () -> Unit = {
        scope.launch {
            sheetState.hide()
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.insufficient_storage_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(Modifier.height(8.dp))

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(
                        R.string.insufficient_storage_dialog_message,
                        formattedRequired,
                        formattedFree,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp),
                )
            }

            Spacer(Modifier.height(24.dp))

            ExpressiveButton(
                onClick = {
                    openStorageSettings(context)
                    dismiss()
                },
                text = stringResource(R.string.insufficient_storage_dialog_clean_up),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.CleaningServices,
            )

            Spacer(Modifier.height(8.dp))

            ExpressiveButton(
                onClick = dismiss,
                text = stringResource(R.string.cancel),
                modifier = Modifier.fillMaxWidth(),
                mode = ButtonMode.Outline,
            )
        }
    }
}

/**
 * Backward compatibility alias for [InsufficientStorageSheet].
 */
@Composable
fun InsufficientStorageDialog(
    warningInfo: StorageWarningInfo,
    onDismiss: () -> Unit,
) {
    InsufficientStorageSheet(warningInfo = warningInfo, onDismiss = onDismiss)
}

internal fun openStorageSettings(context: Context) {
    val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val success = runCatching { context.startActivity(intent); true }.getOrDefault(false)
    if (!success) {
        val fallback = Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}
