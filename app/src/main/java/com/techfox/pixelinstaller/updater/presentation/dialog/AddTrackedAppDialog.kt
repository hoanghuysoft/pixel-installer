package com.techfox.pixelinstaller.updater.presentation.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.window.DialogProperties

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddTrackedAppDialog(
    isAdding: Boolean,
    errorMessage: String?,
    initialUrl: String = "",
    selectedAppName: String? = null,
    onSelectFromInstalled: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (url: String, includePrereleases: Boolean, category: String?) -> Unit,
) {
    var urlText by remember(initialUrl) { mutableStateOf(initialUrl) }
    var categoryText by remember { mutableStateOf("") }
    var includePrereleases by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 24.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        icon = {
            Icon(
                imageVector = Icons.Rounded.AddLink,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(text = selectedAppName?.let { "Track $it" } ?: stringResource(R.string.updates_dialog_title))
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.updates_dialog_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(Spacing.M))

                if (onSelectFromInstalled != null) {
                    ExpressiveButton(
                        onClick = onSelectFromInstalled,
                        text = "Pick from installed apps",
                        modifier = Modifier.fillMaxWidth(),
                        mode = ButtonMode.Outline,
                        icon = Icons.Rounded.Apps,
                    )
                    Spacer(modifier = Modifier.height(Spacing.M))
                }

                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    label = { Text(stringResource(R.string.updates_dialog_url_label)) },
                    placeholder = { Text("GitHub, GitLab, Codeberg or APK link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    isError = !errorMessage.isNullOrBlank(),
                    supportingText = {
                        if (!errorMessage.isNullOrBlank()) {
                            Text(text = errorMessage, color = MaterialTheme.colorScheme.error)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(Spacing.M))

                OutlinedTextField(
                    value = categoryText,
                    onValueChange = { categoryText = it },
                    label = { Text("Category (Optional)") },
                    placeholder = { Text("e.g. Games, Tools, Utilities") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )

                Spacer(modifier = Modifier.height(Spacing.M))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.updates_dialog_prerelease),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = includePrereleases,
                        onCheckedChange = { includePrereleases = it },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(urlText.trim(), includePrereleases, categoryText.trim().takeIf { it.isNotBlank() }) },
                enabled = urlText.isNotBlank() && !isAdding,
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            ) {
                if (isAdding) {
                    androidx.compose.material3.LoadingIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(stringResource(R.string.updates_dialog_add_btn))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isAdding,
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            ) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
