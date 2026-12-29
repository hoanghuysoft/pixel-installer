package com.techfox.pixelinstaller.presentation.install.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.domain.model.VtEngineResult
import com.techfox.pixelinstaller.ui.theme.LocalExtendedColors

@Composable
internal fun VirusTotalEngineList(
    engines: List<VtEngineResult>,
    modifier: Modifier = Modifier,
) {
    val extendedColors = LocalExtendedColors.current
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        itemsIndexed(
            items = engines,
            key = { _, engine -> engine.engineName },
        ) { index, engine ->
            val isThreat = engine.category == "malicious" || engine.category == "suspicious"
            val engineColor = when (engine.category) {
                "malicious" -> MaterialTheme.colorScheme.error
                "suspicious" -> extendedColors.warning
                else -> extendedColors.success
            }
            val containerColor = when (engine.category) {
                "malicious" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                "suspicious" -> extendedColors.warning.copy(alpha = 0.14f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }

            SegmentedListItem(
                selected = false,
                onClick = {},
                colors = ListItemDefaults.colors(containerColor = containerColor),
                shapes = ListItemDefaults.segmentedShapes(index = index, count = engines.size),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = engine.engineName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isThreat) {
                        Text(
                            text = engine.result ?: engine.category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = engineColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = extendedColors.success,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.virustotal_detail_engine_clean),
                                style = MaterialTheme.typography.labelSmall,
                                color = extendedColors.success,
                            )
                        }
                    }
                }
            }
        }
    }
}
