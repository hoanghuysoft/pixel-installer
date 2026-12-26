package com.techfox.pixelinstaller.updater.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.ui.component.ShimmerBox
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import com.techfox.pixelinstaller.updater.presentation.ChangelogAiEntry
import com.techfox.pixelinstaller.updater.presentation.ChangelogViewMode

/**
 * Compact AI action chips (Original / Translate / Summary) shared between
 * the expandable card on the Updates page and the detail bottom sheet / side pane.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangelogAiActionBar(
    entry: ChangelogAiEntry,
    onShowOriginal: () -> Unit,
    onTranslateClick: () -> Unit,
    onSummarizeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (entry.hasAiContent || entry.activeMode != ChangelogViewMode.ORIGINAL) {
            FilterChip(
                selected = entry.activeMode == ChangelogViewMode.ORIGINAL,
                onClick = onShowOriginal,
                label = { Text(stringResource(R.string.updates_changelog_ai_original)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }

        FilterChip(
            selected = entry.activeMode == ChangelogViewMode.TRANSLATED,
            onClick = onTranslateClick,
            enabled = !entry.isTranslating,
            label = {
                Text(
                    stringResource(
                        if (entry.isTranslating) {
                            R.string.updates_changelog_ai_translating
                        } else {
                            R.string.updates_changelog_ai_translate
                        },
                    ),
                )
            },
            leadingIcon = {
                if (entry.isTranslating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            },
        )

        FilterChip(
            selected = entry.activeMode == ChangelogViewMode.SUMMARY,
            onClick = onSummarizeClick,
            enabled = !entry.isSummarizing,
            label = {
                Text(
                    stringResource(
                        if (entry.isSummarizing) {
                            R.string.updates_changelog_ai_summarizing
                        } else {
                            R.string.updates_changelog_ai_summary
                        },
                    ),
                )
            },
            leadingIcon = {
                if (entry.isSummarizing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            },
        )
    }
}

@Composable
fun ChangelogAiStatusNotice(
    entry: ChangelogAiEntry,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val langName = entry.targetLanguageName.ifBlank { entry.targetLanguageTag }
    Column(modifier = modifier.fillMaxWidth()) {
        if (entry.error != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.S),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.S, vertical = Spacing.XS),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(Spacing.XS))
                    Text(
                        text = stringResource(R.string.updates_changelog_ai_error, entry.error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.updates_changelog_ai_retry))
                    }
                }
            }
        } else if (entry.alreadyInAppLanguage && entry.activeMode == ChangelogViewMode.ORIGINAL && langName.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.XS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.updates_changelog_ai_same_language, langName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else if (entry.activeMode == ChangelogViewMode.TRANSLATED && langName.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.XS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.updates_changelog_ai_translated_badge, langName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else if (entry.activeMode == ChangelogViewMode.SUMMARY && langName.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.XS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.updates_changelog_ai_summary_badge, langName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun ChangelogAiLoadingPlaceholder(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.XS),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .height(12.dp),
            shape = RoundedCornerShape(6.dp),
        )
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(12.dp),
            shape = RoundedCornerShape(6.dp),
        )
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.60f)
                .height(12.dp),
            shape = RoundedCornerShape(6.dp),
        )
    }
}
