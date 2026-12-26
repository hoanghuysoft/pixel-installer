package com.techfox.pixelinstaller.presentation.setting.ai

import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.techfox.pixelinstaller.base.BaseActivity

class AiSettingActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                AiSettingScreen(onBack = ::finish)
            }
        }
    }
}
