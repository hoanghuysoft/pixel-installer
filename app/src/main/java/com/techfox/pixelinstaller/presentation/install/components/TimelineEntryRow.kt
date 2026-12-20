package com.techfox.pixelinstaller.presentation.install.components

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.data.local.InstallHistoryEntity
import com.techfox.pixelinstaller.presentation.install.HistoryDetailSheet
import timber.log.Timber
import java.io.File

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TimelineEntryRow(
    entry: InstallHistoryEntity,
    timeText: String,
    index: Int,
    count: Int,
    onReinstall: (File) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var showDetailSheet by rememberSaveable(entry.id) { mutableStateOf(false) }

    val isFirst = index == 0
    val isLast = index == count - 1
    val nodeColor = when {
        !entry.success -> MaterialTheme.colorScheme.error
        entry.operationType == "UPDATE" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val railColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        // Time label
        Box(
            modifier = Modifier
                .width(42.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        // Vertical timeline rail + node
        Box(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(if (isFirst) Color.Transparent else railColor),
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(nodeColor),
                )
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(if (isLast) Color.Transparent else railColor),
                )
            }
        }

        // Segmented event card
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else ListItemDefaults.SegmentedGap),
        ) {
            SegmentedListItem(
                selected = false,
                onClick = { showDetailSheet = true },
                modifier = if (count == 1) Modifier.clip(RoundedCornerShape(20.dp)) else Modifier,
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            ) {
                TimelineCardContent(
                    entry = entry,
                    onQuickLaunch = {
                        val launchIntent = context.packageManager.getLaunchIntentForPackage(entry.packageName)
                        if (launchIntent != null) {
                            runCatching {
                                context.startActivity(launchIntent)
                            }.onFailure { e ->
                                Timber.e(e, "Failed to launch app %s", entry.packageName)
                                Toast.makeText(
                                    context,
                                    resources.getString(R.string.error_cannot_open_app),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                )
            }
        }
    }

    if (showDetailSheet) {
        HistoryDetailSheet(
            entry = entry,
            onDismiss = { showDetailSheet = false },
            onReinstall = onReinstall,
        )
    }
}

@Composable
private fun TimelineCardContent(
    entry: InstallHistoryEntity,
    onQuickLaunch: () -> Unit,
) {
    val context = LocalContext.current
    val iconBitmap = remember(entry.iconPath) {
        entry.iconPath?.let { path ->
            runCatching {
                val file = File(path)
                if (file.exists()) BitmapFactory.decodeFile(path)?.asImageBitmap() else null
            }.getOrNull()
        }
    }
    val hasLaunchIntent = remember(entry.packageName, entry.success) {
        entry.success && entry.packageName.isNotBlank() &&
            context.packageManager.getLaunchIntentForPackage(entry.packageName) != null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = entry.appName,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = if (entry.success) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (entry.success) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                        contentDescription = null,
                        tint = if (entry.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = entry.appName.ifBlank { entry.fileName },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!entry.operationType.isNullOrBlank()) {
                    val (bg, fg) = when (entry.operationType) {
                        "UPDATE" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                        "DOWNGRADE" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    Surface(shape = RoundedCornerShape(4.dp), color = bg) {
                        Text(
                            text = entry.operationType,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }

            val versionLine = when {
                !entry.oldVersionName.isNullOrBlank() && entry.versionName.isNotBlank() &&
                    entry.oldVersionName != entry.versionName ->
                    "${entry.oldVersionName} → ${entry.versionName}"
                entry.versionName.isNotBlank() -> entry.versionName
                else -> ""
            }
            val metaText = when {
                !entry.success && !entry.errorMessage.isNullOrBlank() -> entry.errorMessage
                versionLine.isNotBlank() && !entry.installerMode.isNullOrBlank() ->
                    "$versionLine · ${entry.installerMode}"
                versionLine.isNotBlank() -> versionLine
                !entry.installerMode.isNullOrBlank() -> entry.installerMode
                else -> entry.packageName.ifBlank { entry.fileName }
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall,
                color = if (!entry.success && !entry.errorMessage.isNullOrBlank()) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (hasLaunchIntent) {
            ExpressiveIconButton(
                onClick = onQuickLaunch,
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Open App",
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                size = 34.dp,
            )
        } else if (!entry.success) {
            Icon(
                imageVector = Icons.Rounded.Error,
                contentDescription = stringResource(R.string.status_failed),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
