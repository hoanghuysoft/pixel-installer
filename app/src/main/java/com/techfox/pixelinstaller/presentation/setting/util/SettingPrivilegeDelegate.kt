package com.techfox.pixelinstaller.presentation.setting.util

import android.app.Application
import kotlinx.coroutines.CoroutineScope

/**
 * Everything Shizuku / Dhizuku / Root / Custom / MicroG lived here and is gone:
 * Pixel Installer ships only the DEFAULT backend (standard system installer),
 * and privileged default installer/uninstaller role toggling has been removed
 * in favor of the safe system-settings guide sheet.
 */
class SettingPrivilegeDelegate(
    @Suppress("UNUSED_PARAMETER") private val application: Application,
    @Suppress("UNUSED_PARAMETER") private val scope: CoroutineScope,
    @Suppress("UNUSED_PARAMETER") private val emitEvent: (Int) -> Unit,
)
