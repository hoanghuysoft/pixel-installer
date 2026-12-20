package com.techfox.pixelinstaller.presentation.manage


import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity
import com.techfox.pixelinstaller.presentation.composable.AdaptiveNavScaffold
import com.techfox.pixelinstaller.presentation.composable.BottomBarItem
import org.koin.androidx.viewmodel.ext.android.viewModel

class ManageActivity : BaseActivity() {

    private val viewModel: ManageViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            AdaptiveNavScaffold(currentTab = BottomBarItem.Manage) {
                ManageScreen(viewModel = viewModel)
            }
        }
    }
}
