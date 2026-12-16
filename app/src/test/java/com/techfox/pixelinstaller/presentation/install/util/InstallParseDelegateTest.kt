package com.techfox.pixelinstaller.presentation.install.util

import android.app.Application
import com.techfox.pixelinstaller.core.domain.scanner.ScannerProviderId
import com.techfox.pixelinstaller.core.domain.scanner.SecurityScannerOrchestrator
import com.techfox.pixelinstaller.core.domain.scanner.impl.MockSecurityScanner
import com.techfox.pixelinstaller.core.network.VirusDetecService
import com.techfox.pixelinstaller.data.remote.VirusTotalNotifier
import com.techfox.pixelinstaller.testutil.TestContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class InstallParseDelegateTest {

    private lateinit var context: TestContext
    private lateinit var app: Application
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var mockScanner: MockSecurityScanner
    private lateinit var orchestrator: SecurityScannerOrchestrator
    private lateinit var notifier: VirusTotalNotifier
    private lateinit var obbDelegate: InstallObbDelegate

    @Before
    fun setUp() {
        context = TestContext()
        app = Application()
        mockScanner = MockSecurityScanner()
        orchestrator = SecurityScannerOrchestrator(mapOf(ScannerProviderId.MOCK to mockScanner))
        notifier = VirusTotalNotifier(context)
        obbDelegate = InstallObbDelegate(app, scope)
    }

    @Test
    fun primaryConstructor_instantiatesCorrectly() {
        val delegate = InstallParseDelegate(
            application = app,
            scope = scope,
            securityScannerOrchestrator = orchestrator,
            virusTotalNotifier = notifier,
            obbDelegate = obbDelegate,
            onProfileMatched = {},
            onParseFailed = {},
        )

        assertNotNull(delegate)
        assertNull(delegate.pendingApkInfo.value)
    }

    @Test
    fun secondaryConstructor_instantiatesWithVirusDetecService() {
        val fakeService = VirusDetecService()
        val delegate = InstallParseDelegate(
            application = app,
            scope = scope,
            virusDetecService = fakeService,
            virusTotalNotifier = notifier,
            obbDelegate = obbDelegate,
            onProfileMatched = {},
            onParseFailed = {},
        )

        assertNotNull(delegate)
        assertNull(delegate.pendingApkInfo.value)
    }

    @Test
    fun dismissPendingInstall_clearsAllPendingInformation() {
        val delegate = InstallParseDelegate(
            application = app,
            scope = scope,
            securityScannerOrchestrator = orchestrator,
            virusTotalNotifier = notifier,
            obbDelegate = obbDelegate,
            onProfileMatched = {},
        )

        delegate.dismissPendingInstall()

        assertNull(delegate.pendingApkInfo.value)
        assertNull(delegate.pendingApkUris)
        assertNull(delegate.pendingFileName)
        assertNull(delegate.pendingOriginalUri)
    }
}
