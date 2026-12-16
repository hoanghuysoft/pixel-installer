package com.techfox.pixelinstaller.presentation.setting.autoapprove

import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity

class AutoApproveActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            AutoApproveScreen()
        }
    }
}
