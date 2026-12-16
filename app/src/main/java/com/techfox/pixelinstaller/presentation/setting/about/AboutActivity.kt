package com.techfox.pixelinstaller.presentation.setting.about

import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity

class AboutActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            AboutScreen()
        }
    }
}
