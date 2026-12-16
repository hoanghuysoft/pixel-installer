@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.techfox.pixelinstaller.presentation.manage.logs


import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity
import org.koin.androidx.viewmodel.ext.android.viewModel

class UninstallLogsActivity : BaseActivity() {

    private val viewModel: UninstallLogsViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            UninstallLogsScreen(viewModel = viewModel)
        }
    }
}
