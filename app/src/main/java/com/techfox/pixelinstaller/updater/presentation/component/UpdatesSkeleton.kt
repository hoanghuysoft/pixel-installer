package com.techfox.pixelinstaller.updater.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.ui.component.ShimmerBox
import com.techfox.pixelinstaller.core.ui.theme.Spacing

@Composable
fun UpdatesSkeleton(
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = Spacing.S,
            bottom = 100.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        items(count = 7) {
            UpdatesCardSkeleton()
        }
    }
}

@Composable
fun UpdatesCardSkeleton(
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.M, vertical = Spacing.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerBox(
            modifier = Modifier.size(44.dp),
            shape = MaterialTheme.shapes.medium,
        )
        Spacer(modifier = Modifier.width(Spacing.M))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(16.dp),
                shape = RoundedCornerShape(4.dp),
            )
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.28f)
                    .height(12.dp),
                shape = RoundedCornerShape(4.dp),
            )
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(11.dp),
                shape = RoundedCornerShape(4.dp),
            )
        }
        Spacer(modifier = Modifier.width(Spacing.S))
        ShimmerBox(
            modifier = Modifier.size(28.dp),
            shape = CircleShape,
        )
    }
}
