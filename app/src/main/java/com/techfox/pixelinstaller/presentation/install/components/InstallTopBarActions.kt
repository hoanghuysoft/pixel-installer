package com.techfox.pixelinstaller.presentation.install.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.R as CoreR
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton

@Composable
fun InstallTopBarActions(
    isProUser: Boolean,
    isSyncRunning: Boolean,
    showPro: Boolean,
    showWatch: Boolean,
    onOpenPro: () -> Unit,
    onOpenWatch: () -> Unit,
    onOpenSendToTv: () -> Unit,
    onOpenSyncServer: () -> Unit,
    modifier: Modifier = Modifier,
    isWatchSending: Boolean = false,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showPro) {
            // High-visibility Pro Crown / Medal Button
            IconButton(
                onClick = onOpenPro,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isProUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = stringResource(CoreR.string.pro_upgrade_sheet_title),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        if (showWatch) {
            ExpressiveIconButton(
                onClick = onOpenWatch,
                icon = Icons.Rounded.Watch,
                contentDescription = stringResource(R.string.watch_send_title),
                containerColor = if (isWatchSending) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent,
                contentColor = if (isWatchSending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }

        ExpressiveIconButton(
            onClick = onOpenSendToTv,
            icon = Icons.Rounded.Tv,
            contentDescription = stringResource(R.string.tv_sync_screen_title),
            containerColor = Color.Transparent,
        )

        IconButton(
            onClick = onOpenSyncServer,
            modifier = if (isSyncRunning) Modifier.background(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                CircleShape
            ) else Modifier
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiTethering,
                contentDescription = stringResource(R.string.setting_section_sync),
                tint = if (isSyncRunning) MaterialTheme.colorScheme.primary else LocalContentColor.current
            )
        }
    }
}
