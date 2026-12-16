@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.techfox.pixelinstaller.presentation.manage


import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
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
