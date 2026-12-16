package com.techfox.pixelinstaller.remoteconfig

import com.techfox.pixelinstaller.core.network.NoOpVtRemoteConfigSource
import com.techfox.pixelinstaller.core.network.VtRemoteConfigSource

fun createVtRemoteConfigSource(isDebug: Boolean): VtRemoteConfigSource = NoOpVtRemoteConfigSource
