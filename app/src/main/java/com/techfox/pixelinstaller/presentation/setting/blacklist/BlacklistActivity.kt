package com.techfox.pixelinstaller.presentation.setting.blacklist

import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity

class BlacklistActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            BlacklistScreen()
        }
    }
}
