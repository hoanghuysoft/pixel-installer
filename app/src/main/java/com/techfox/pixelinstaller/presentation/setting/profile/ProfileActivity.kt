package com.techfox.pixelinstaller.presentation.setting.profile

import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity

class ProfileActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            ProfileScreen()
        }
    }
}
