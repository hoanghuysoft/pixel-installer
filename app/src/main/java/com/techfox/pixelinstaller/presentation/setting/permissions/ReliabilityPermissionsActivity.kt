package com.techfox.pixelinstaller.presentation.setting.permissions

import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.techfox.pixelinstaller.base.BaseActivity

class ReliabilityPermissionsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                ReliabilityPermissionsScreen(onBack = ::finish)
            }
        }
    }
}
