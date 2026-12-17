package com.techfox.pixelinstaller.presentation.composable

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.util.openUriSafely
import com.techfox.pixelinstaller.R

private const val GITHUB_URL = "https://github.com/pass-with-high-score/universal-installer"

/**
 * Top-left header action button linking to the GitHub repository.
 */
@Composable
fun CommunityActionButtons(
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = { uriHandler.openUriSafely(context, GITHUB_URL) },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_github),
                contentDescription = stringResource(R.string.setting_github_title),
                modifier = Modifier.size(22.dp),
                tint = LocalContentColor.current,
            )
        }
    }
}
