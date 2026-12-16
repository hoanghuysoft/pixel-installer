package com.techfox.pixelinstaller.presentation.setting.help

import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity

class HelpActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            HelpScreen()
        }
    }
}
