package com.techfox.pixelinstaller.updater.presentation.dialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import androidx.compose.ui.window.DialogProperties

@Composable
fun SourceTokensDialog(
    initialGithubToken: String,
    initialGitlabToken: String,
    initialCodebergToken: String,
    onDismiss: () -> Unit,
    onSave: (githubToken: String, gitlabToken: String, codebergToken: String) -> Unit,
) {
    val githubTokenState = rememberTextFieldState(initialGithubToken)
    val gitlabTokenState = rememberTextFieldState(initialGitlabToken)
    val codebergTokenState = rememberTextFieldState(initialCodebergToken)

    var showGithubSecret by remember { mutableStateOf(false) }
    var showGitlabSecret by remember { mutableStateOf(false) }
    var showCodebergSecret by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 24.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Source API Tokens",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Configure API tokens globally to avoid rate limiting and access private repositories across all tracked apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(Spacing.L))

                // GitHub Token
                OutlinedSecureTextField(
                    state = githubTokenState,
                    label = { Text("GitHub Token (PAT)") },
                    placeholder = { Text("ghp_xxxxxxxxxxxx") },
                    textObfuscationMode = if (showGithubSecret) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        ExpressiveIconButton(
                            onClick = { showGithubSecret = !showGithubSecret },
                            icon = if (showGithubSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            containerColor = Color.Transparent,
                        )
                    },
                    supportingText = { Text("Increases rate limit from 60 to 5,000 req/hr") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(Spacing.M))

                // GitLab Token
                OutlinedSecureTextField(
                    state = gitlabTokenState,
                    label = { Text("GitLab Token") },
                    placeholder = { Text("glpat-xxxxxxxxxxxx") },
                    textObfuscationMode = if (showGitlabSecret) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        ExpressiveIconButton(
                            onClick = { showGitlabSecret = !showGitlabSecret },
                            icon = if (showGitlabSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            containerColor = Color.Transparent,
                        )
                    },
                    supportingText = { Text("For GitLab repository releases") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(Spacing.M))

                // Codeberg Token
                OutlinedSecureTextField(
                    state = codebergTokenState,
                    label = { Text("Codeberg / Gitea Token") },
                    placeholder = { Text("Token for Codeberg") },
                    textObfuscationMode = if (showCodebergSecret) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        ExpressiveIconButton(
                            onClick = { showCodebergSecret = !showCodebergSecret },
                            icon = if (showCodebergSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            containerColor = Color.Transparent,
                        )
                    },
                    supportingText = { Text("For Codeberg & Forgejo / Gitea releases") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        githubTokenState.text.toString().trim(),
                        gitlabTokenState.text.toString().trim(),
                        codebergTokenState.text.toString().trim(),
                    )
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
