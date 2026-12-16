package com.techfox.pixelinstaller.wearos.presentation.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.techfox.pixelinstaller.wearos.R
import com.techfox.pixelinstaller.wearos.data.WearReceiveState
import com.techfox.pixelinstaller.wearos.presentation.component.ThinProgressBar
import com.techfox.pixelinstaller.wearos.presentation.theme.PixelInstallerTheme

/** Live view of the transfer the phone is streaming, so an empty list is never a mystery. */
@Composable
fun ReceivingCard(state: WearReceiveState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val icon = (state as? WearReceiveState.Receiving)?.icon
            if (icon != null) {
                Image(
                    bitmap = icon.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            } else if (state is WearReceiveState.Receiving) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
            Text(
                text = when (state) {
                    is WearReceiveState.Receiving ->
                        stringResource(R.string.receiving, state.fileName)

                    is WearReceiveState.Failed -> stringResource(R.string.receive_failed)
                    WearReceiveState.Idle -> ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (state is WearReceiveState.Failed) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val receiving = state as? WearReceiveState.Receiving
        val progress = receiving?.progress
        if (progress != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThinProgressBar(progress = progress, modifier = Modifier.weight(1f))
                val etaStr = com.techfox.pixelinstaller.core.util.TransferFormatter.formatEtaShort(receiving.etaSeconds)
                Text(
                    text = if (etaStr != null) "${(progress * 100).toInt()}% ($etaStr)" else "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@WearPreviewDevices
@Composable
private fun ReceivingCardProgressPreview() {
    PixelInstallerTheme {
        ReceivingCard(
            WearReceiveState.Receiving(
                fileName = "watchface.apk",
                bytes = 4_000_000,
                expectedBytes = 12_000_000,
                speedBytesPerSec = 120_000L,
                etaSeconds = 66L,
            )
        )
    }
}

@WearPreviewDevices
@Composable
private fun ReceivingCardFailedPreview() {
    PixelInstallerTheme { ReceivingCard(WearReceiveState.Failed("watchface.apk")) }
}
