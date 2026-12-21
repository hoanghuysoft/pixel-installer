package com.techfox.pixelinstaller.presentation.sync.quickdrop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.GlobalBottomSheet

/**
 * Focused ModalBottomSheet for entering a 6-digit Quick Drop PIN to receive & install an APK.
 * Automatically detects a 6-digit PIN in the clipboard and offers a 1-tap paste chip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickDropPinSheet(
    uiState: QuickDropUiState,
    onPinInputChanged: (String) -> Unit,
    onResolvePin: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onClearResolved: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    // Clipboard reads are suspending now, so the PIN chip is detected once,
    // asynchronously, instead of synchronously during composition.
    var clipboardPin by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(clipboard) {
        val text = clipboard.getClipEntry()?.clipData
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
        val digits = text.filter { it.isDigit() }
        clipboardPin = if (digits.length == 6 && text.length <= 10) digits else null
    }

    GlobalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Local copy: smart cast does not work on the delegated clipboardPin property.
            val pin = clipboardPin
            if (pin != null && uiState.pinInput != pin && uiState.resolvedDrop == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = {
                            onPinInputChanged(pin)
                            onResolvePin()
                        },
                        shape = CircleShape,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                R.string.quick_drop_paste_clipboard_pin,
                                formatPinDisplay(pin),
                            ),
                        )
                    }
                }
            }

            QuickDropReceiveCard(
                uiState = uiState,
                onPinInputChanged = onPinInputChanged,
                onResolvePin = onResolvePin,
                onDownloadAndInstall = onDownloadAndInstall,
                onClearResolved = onClearResolved,
            )
        }
    }
}
