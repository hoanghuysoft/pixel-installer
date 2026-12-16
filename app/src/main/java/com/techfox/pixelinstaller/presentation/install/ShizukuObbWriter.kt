package com.techfox.pixelinstaller.presentation.install

import java.io.InputStream

/**
 * OBB copy via Shizuku is gone with the Shizuku backend. The object and its
 * public API are kept as a stub so [ObbCopyWorker] and [InstallObbHelper]
 * (outside this strip's file set) keep compiling: the Shizuku strategy is
 * never ready, and any copy attempt fails, so callers fall through to the
 * non-privileged SAF path ([SafObbWriter]).
 */
object ShizukuObbWriter {

    fun isReady(context: android.content.Context? = null): Boolean = false

    suspend fun copy(
        input: InputStream,
        packageName: String,
        fileName: String,
        onBytesProgress: (Long) -> Unit,
    ): Result<Unit> = Result.failure(
        UnsupportedOperationException("Shizuku OBB copy is no longer available; use the SAF path instead")
    )
}
