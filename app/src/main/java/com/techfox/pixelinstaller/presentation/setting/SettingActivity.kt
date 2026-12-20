package com.techfox.pixelinstaller.presentation.setting

import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity
import com.techfox.pixelinstaller.presentation.composable.AdaptiveNavScaffold
import com.techfox.pixelinstaller.presentation.composable.BottomBarItem
import org.koin.androidx.viewmodel.ext.android.viewModel

class SettingActivity : BaseActivity() {

    private val viewModel: SettingViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            AdaptiveNavScaffold(currentTab = BottomBarItem.Settings) {
                SettingScreen(viewModel = viewModel)
            }
        }
    }
}
