package com.techfox.pixelinstaller.presentation.install.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.domain.model.ApkInfo
import com.techfox.pixelinstaller.domain.model.VtStatus
import androidx.compose.material.icons.rounded.Radar

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ApkInfoFooter(
    apkInfo: ApkInfo,
    isExpanded: Boolean,
    startCompact: Boolean,
    strictSecurity: Boolean,
    confirmText: String?,
    cancelText: String?,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
    onCheckVirusTotal: () -> Unit,
) {
    if (isExpanded) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }

    val isDowngrade = apkInfo.installedVersionCode != null &&
        apkInfo.installedVersionCode > 0 &&
        apkInfo.versionCode < apkInfo.installedVersionCode

    val hasVerdict = apkInfo.vtResult?.status in setOf(
        VtStatus.CLEAN,
        VtStatus.MALICIOUS,
        VtStatus.SUSPICIOUS,
    )
    val isScanCompleted = hasVerdict || !strictSecurity
    val isScanning = apkInfo.vtResult?.status in setOf(
        VtStatus.SCANNING,
        VtStatus.UPLOADING,
        VtStatus.QUEUED,
        VtStatus.ANALYZING,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!isExpanded) {
            TextButton(
                onClick = onExpand,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.dialog_menu_details),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveButton(
                onClick = {
                    if (cancelText == null && isExpanded && startCompact) {
                        onCollapse()
                    } else {
                        onCancel()
                    }
                },
                text = cancelText ?: if (isExpanded && startCompact) {
                    stringResource(R.string.dialog_back_btn)
                } else {
                    stringResource(R.string.cancel)
                },
                modifier = Modifier.weight(0.38f),
                mode = ButtonMode.Outline,
                height = 52.dp,
                shapes = com.techfox.pixelinstaller.core.ui.component.expressiveConnectedLeadingShapes(),
            )

            ExpressiveButton(
                onClick = onInstall,
                text = confirmText ?: if (isDowngrade) {
                    stringResource(R.string.dialog_downgrade_btn)
                } else {
                    stringResource(R.string.txt_install)
                },
                icon = if (confirmText == null) Icons.Rounded.InstallMobile else null,
                modifier = Modifier.weight(0.62f),
                mode = ButtonMode.Normal,
                containerColor = if (isDowngrade) MaterialTheme.colorScheme.error else null,
                contentColor = if (isDowngrade) MaterialTheme.colorScheme.onError else null,
                enabled = !apkInfo.isBlocked,
                height = 52.dp,
                shapes = com.techfox.pixelinstaller.core.ui.component.expressiveConnectedTrailingShapes(),
            )
        }

        if (strictSecurity && !isScanCompleted) {
            OutlinedButton(
                onClick = onCheckVirusTotal,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shapes = ButtonDefaults.shapes(),
                enabled = !isScanning,
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.scanning_progress),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.scan_virustotal_btn),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
