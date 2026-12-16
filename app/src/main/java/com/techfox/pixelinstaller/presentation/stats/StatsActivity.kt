package com.techfox.pixelinstaller.presentation.stats

import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.techfox.pixelinstaller.core.telemetry.AnalyticsHelper
import com.techfox.pixelinstaller.base.BaseActivity
import com.techfox.pixelinstaller.presentation.composable.AdaptiveNavScaffold
import com.techfox.pixelinstaller.presentation.composable.BottomBarItem
import com.techfox.pixelinstaller.telemetry.Telemetry
import com.techfox.pixelinstaller.telemetry.TelemetryEvents
import org.koin.androidx.viewmodel.ext.android.viewModel

class StatsActivity : BaseActivity() {

    private val viewModel: StatsViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AnalyticsHelper.logScreenView("stats_screen", "StatsActivity")
        Telemetry.feature(TelemetryEvents.FEATURE_USER_STATS)
        val openMilestones = intent?.getBooleanExtra(EXTRA_OPEN_MILESTONES, false) == true
        setContentWithTheme {
            AdaptiveNavScaffold(currentTab = BottomBarItem.Stats) {
                StatsScreen(
                    viewModel = viewModel,
                    initialTab = if (openMilestones) 1 else 0,
                )
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_MILESTONES = "extra_open_milestones"
    }
}
