package com.techfox.pixelinstaller.presentation.setting.diagnostics

import android.os.Bundle
import com.techfox.pixelinstaller.base.BaseActivity

class DiagnosticsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            DiagnosticsScreen()
        }
    }
}
