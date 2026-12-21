package com.techfox.pixelinstaller.presentation.setting.virustotal

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.domain.model.ScanHistoryItem
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.core.ui.component.GlobalBottomSheet
import com.techfox.pixelinstaller.data.remote.TrustDoctorServiceProvider
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudScanHistorySheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deletedToast = stringResource(R.string.cloud_scan_history_deleted_toast)

    var items by remember { mutableStateOf<List<ScanHistoryItem>>(emptyList()) }
    var nextCursor by remember { mutableStateOf<String?>(null) }
    var isInitialLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasLoadError by remember { mutableStateOf(false) }
    var deletingHashes by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun loadInitial() {
        isInitialLoading = true
        hasLoadError = false
        scope.launch {
            val res = TrustDoctorServiceProvider.communityTrustService(context)
                .getScanHistory(limit = 30, cursor = null)
            res.fold(
                onSuccess = { page ->
                    items = page.items
                    nextCursor = page.nextCursor
                    isInitialLoading = false
                    hasLoadError = false
                },
                onFailure = {
                    isInitialLoading = false
                    hasLoadError = true
                },
            )
        }
    }

    fun loadMore() {
        val cursor = nextCursor ?: return
        if (isLoadingMore) return
        isLoadingMore = true
        scope.launch {
            val res = TrustDoctorServiceProvider.communityTrustService(context)
                .getScanHistory(limit = 30, cursor = cursor)
            res.fold(
                onSuccess = { page ->
                    val existing = items.map { it.sha256 }.toSet()
                    items = items + page.items.filterNot { it.sha256 in existing }
                    nextCursor = page.nextCursor
                    isLoadingMore = false
                },
                onFailure = {
                    isLoadingMore = false
                },
            )
        }
    }

    fun deleteEntry(sha256: String) {
        if (sha256 in deletingHashes) return
        deletingHashes = deletingHashes + sha256
        scope.launch {
            val res = TrustDoctorServiceProvider.communityTrustService(context)
                .deleteScanHistory(sha256)
            deletingHashes = deletingHashes - sha256
            if (res.isSuccess) {
                items = items.filterNot { it.sha256 == sha256 }
                Toast.makeText(context, deletedToast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        loadInitial()
    }

    GlobalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 640.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.cloud_scan_history_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                ExpressiveIconButton(
                    onClick = { loadInitial() },
                    icon = Icons.Rounded.Refresh,
                    contentDescription = null,
                    containerColor = Color.Transparent,
                    enabled = !isInitialLoading,
                )
                ExpressiveIconButton(
                    onClick = onDismiss,
                    icon = Icons.Rounded.Close,
                    contentDescription = null,
                    containerColor = Color.Transparent,
                )
            }

            when {
                isInitialLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                hasLoadError && items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = stringResource(R.string.cloud_scan_history_offline_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.cloud_scan_history_offline_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        ExpressiveButton(
                            onClick = { loadInitial() },
                            text = stringResource(R.string.dialog_failed_retry),
                            mode = ButtonMode.FilledTonal,
                            icon = Icons.Rounded.Refresh,
                        )
                    }
                }

                items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = stringResource(R.string.cloud_scan_history_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.cloud_scan_history_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(items, key = { it.sha256 }) { entry ->
                            val dismissState = rememberSwipeToDismissBoxState()
                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = false,
                                // confirmValueChange is deprecated without replacement:
                                // the veto is reimplemented by deleting on dismiss and
                                // snapping the row back, so the row only leaves the list
                                // once the server confirms the delete (as before).
                                onDismiss = { value ->
                                    if (value == SwipeToDismissBoxValue.EndToStart) {
                                        deleteEntry(entry.sha256)
                                    }
                                    scope.launch { dismissState.reset() }
                                },
                                backgroundContent = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.errorContainer)
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = Alignment.CenterEnd,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                },
                            ) {
                                CloudScanHistoryItemRow(
                                    item = entry,
                                    isDeleting = entry.sha256 in deletingHashes,
                                    onShare = {
                                        TrustDoctorServiceProvider.shareSecurityReport(
                                            context = context,
                                            appLabel = entry.appName.ifBlank { entry.packageName },
                                            sha256 = entry.sha256,
                                        )
                                    },
                                    onDelete = { deleteEntry(entry.sha256) },
                                )
                            }
                        }

                        if (!nextCursor.isNullOrBlank()) {
                            item(key = "load_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isLoadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                    } else {
                                        ExpressiveButton(
                                            onClick = { loadMore() },
                                            text = stringResource(R.string.cloud_scan_history_load_more),
                                            mode = ButtonMode.FilledTonal,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
