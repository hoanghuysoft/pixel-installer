package com.techfox.pixelinstaller.presentation.setting.language

import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity

class LanguageActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            LanguageScreen()
        }
    }
}
