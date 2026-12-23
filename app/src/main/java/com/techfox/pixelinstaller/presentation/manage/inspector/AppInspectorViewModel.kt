package com.techfox.pixelinstaller.presentation.manage.inspector

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techfox.pixelinstaller.core.domain.model.VtResult
import com.techfox.pixelinstaller.core.domain.scanner.SecurityScannerOrchestrator
import com.techfox.pixelinstaller.core.telemetry.AnalyticsHelper
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.data.remote.VirusTotalNotifier
import com.techfox.pixelinstaller.presentation.install.util.InstallVirusTotalHelper
import com.techfox.pixelinstaller.presentation.manage.ExtractMode
import com.techfox.pixelinstaller.presentation.manage.ExtractState
import com.techfox.pixelinstaller.presentation.manage.util.ManageExtractHelper
import com.techfox.pixelinstaller.presentation.manage.util.ManageScanHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.techfox.pixelinstaller.domain.model.VtStatus

// Fork: DEFAULT installer engine only. There is no privileged backend
// (Shizuku/Root/Custom were removed), so component enable/disable and
// non-exported activity launch are unavailable; the corresponding
// actions report R.string.manage_privileged_unavailable instead.
class AppInspectorViewModel(
    private val application: Application,
    private val scannerOrchestrator: SecurityScannerOrchestrator,
    private val virusTotalNotifier: VirusTotalNotifier,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppInspectorUiState())
    val uiState: StateFlow<AppInspectorUiState> = _uiState.asStateFlow()

    private var currentPackageName: String = ""
    private var loadJob: Job? = null
    private var manifestJob: Job? = null
    private var vtScanJob: Job? = null
    private var tempCacheDir: File? = null

    fun load(packageName: String) {
        currentPackageName = packageName
        loadJob?.cancel()
        manifestJob?.cancel()
        vtScanJob?.cancel()
        clearTempCache()
        loadJob = viewModelScope.launch {
            _uiState.update {
                AppInspectorUiState(
                    isLoading = true,
                    loadProgress = 0.12f,
                    loadStageRes = R.string.inspector_loading_package,
                )
            }
            val loaded = AppInspectorLoader.load(application, packageName)
            val privilegedReady = false // No privileged backend in the fork.
            finalizeUnifiedLoad(loaded, privilegedReady)
        }
    }

    fun loadExternalUri(uri: Uri) {
        loadJob?.cancel()
        manifestJob?.cancel()
        vtScanJob?.cancel()
        clearTempCache()
        loadJob = viewModelScope.launch {
            _uiState.update {
                AppInspectorUiState(
                    isLoading = true,
                    loadProgress = 0.12f,
                    loadStageRes = R.string.inspector_loading_package,
                )
            }
            val result = ApkFileInspectorLoader.load(application, uri)
            tempCacheDir = result.tempDir
            currentPackageName = result.uiState.overview?.packageName.orEmpty()
            finalizeUnifiedLoad(result.uiState, privilegedReady = false)
        }
    }

    private suspend fun finalizeUnifiedLoad(loaded: AppInspectorUiState, privilegedReady: Boolean) {
        val overview = loaded.overview
        if (overview == null) {
            _uiState.value = loaded.copy(isLoading = false, privilegedReady = privilegedReady)
            return
        }
        val vtDisabled = runCatching { InstallVirusTotalHelper.isDisabled(application, scannerOrchestrator) }.getOrDefault(false)
        val activeScannerId = runCatching { scannerOrchestrator.getActivePrimaryScanner(application) }
            .getOrDefault(com.techfox.pixelinstaller.core.domain.scanner.ScannerProviderId.VIRUSDETEC)
        _uiState.update {
            it.copy(
                isLoading = true,
                loadProgress = 0.34f,
                loadStageRes = R.string.inspector_loading_checksums,
            )
        }
        val analysis = AppInspectorSecurityAnalyzer.analyze(
            context = application,
            splits = loaded.splits,
            baseApkPath = overview.sourceDir,
            abis = overview.abis,
            is32BitOnly = overview.is32BitOnly,
            extractNativeLibs = loaded.manifestFlags?.extractNativeLibs ?: true,
            onProgress = { progress, stageRes ->
                _uiState.update { it.copy(loadProgress = progress, loadStageRes = stageRes) }
            },
        )
        _uiState.value = loaded.copy(
            isLoading = false,
            isSecurityLoading = false,
            loadProgress = 1f,
            privilegedReady = privilegedReady,
            securityAnalysis = analysis,
            vtDisabled = vtDisabled,
            activeScannerId = activeScannerId,
            vtSha256 = analysis.apkSha256,
        )
    }

    fun scanVirusTotal(context: Context) {
        val state = _uiState.value
        val overview = state.overview ?: return
        val certSha = state.certificates.firstOrNull()?.sha256?.replace(":", "")?.lowercase().orEmpty()
        val precomputed = state.securityAnalysis?.apkSha256.orEmpty()
        _uiState.update {
            it.copy(
                showVtSheet = true,
                vtResult = VtResult(status = VtStatus.SCANNING),
                vtSha256 = precomputed,
            )
        }
        vtScanJob?.cancel()
        vtScanJob = viewModelScope.launch {
            val activeScannerId = runCatching { scannerOrchestrator.getActivePrimaryScanner(application) }
                .getOrDefault(com.techfox.pixelinstaller.core.domain.scanner.ScannerProviderId.VIRUSDETEC)
            _uiState.update { it.copy(activeScannerId = activeScannerId) }
            ManageScanHelper.scanApkOverview(
                context = context,
                baseApkPath = overview.sourceDir,
                packageName = overview.packageName,
                appName = overview.appName,
                versionName = overview.versionName,
                versionCode = overview.versionCode,
                minSdk = overview.minSdk,
                targetSdk = overview.targetSdk,
                precomputedSha256 = precomputed,
                certSha256 = certSha,
                installerPackage = overview.installerPackage,
                scannerOrchestrator = scannerOrchestrator,
                notifier = virusTotalNotifier,
                onUpdateSha256 = { sha -> _uiState.update { it.copy(vtSha256 = sha) } },
                onProgress = { res -> _uiState.update { it.copy(vtResult = res) } },
            )
        }
    }

    fun openVtSheet() { _uiState.update { it.copy(showVtSheet = true) } }
    fun dismissVtSheet() { _uiState.update { it.copy(showVtSheet = false) } }

    fun refreshPrivilegedReady() {
        // No privileged backend exists in the fork, so this is always false.
        _uiState.update { it.copy(privilegedReady = false) }
    }

    fun refreshSecurityConfig() {
        viewModelScope.launch {
            val vtDisabled = runCatching { InstallVirusTotalHelper.isDisabled(application, scannerOrchestrator) }.getOrDefault(false)
            val activeScannerId = runCatching { scannerOrchestrator.getActivePrimaryScanner(application) }
                .getOrDefault(com.techfox.pixelinstaller.core.domain.scanner.ScannerProviderId.VIRUSDETEC)
            _uiState.update { it.copy(vtDisabled = vtDisabled, activeScannerId = activeScannerId) }
        }
    }

    fun loadManifestIfNeeded() {
        val state = _uiState.value
        if (state.manifestXml != null || state.isManifestLoading) return
        val overview = state.overview ?: return
        manifestJob?.cancel()
        manifestJob = viewModelScope.launch {
            _uiState.update { it.copy(isManifestLoading = true, manifestError = null) }
            val xml = withContext(Dispatchers.IO) {
                val resResolver: ((Int) -> String?)? = if (!state.isExternalApk) {
                    val pkgRes = runCatching {
                        application.createPackageContext(overview.packageName, 0).resources
                    }.getOrNull()
                    if (pkgRes != null) {
                        { id: Int -> runCatching { pkgRes.getResourceName(id).substringAfter(':') }.getOrNull() }
                    } else null
                } else null
                BinaryXmlDecoder.extractFromApk(File(overview.sourceDir), resResolver)
            }
            _uiState.update {
                it.copy(
                    isManifestLoading = false,
                    manifestXml = xml,
                    manifestError = if (xml == null) application.getString(R.string.inspector_manifest_empty) else null,
                )
            }
        }
    }

    private fun clearTempCache() {
        val dir = tempCacheDir ?: return
        tempCacheDir = null
        runCatching { dir.deleteRecursively() }
    }

    override fun onCleared() {
        clearTempCache()
        super.onCleared()
    }

    fun buildReportText(): String = InspectorReportFormatter.formatMarkdownReport(_uiState.value)

    fun backupApk() {
        val overview = _uiState.value.overview ?: return
        if (_uiState.value.isBackingUp) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBackingUp = true) }
            val result = ManageExtractHelper.extractApp(
                context = application,
                packageName = overview.packageName,
                appName = overview.appName,
                mode = ExtractMode.Backup,
                outputDir = null,
                onProgress = { _, _ -> },
            )
            val message = when (result) {
                is ExtractState.Done -> application.getString(R.string.inspector_backup_success, overview.appName)
                is ExtractState.Error -> application.getString(R.string.inspector_backup_failed, result.message)
                else -> null
            }
            _uiState.update { it.copy(isBackingUp = false, actionMessage = message) }
        }
    }

    fun launchActivity(component: AppComponentItem) {
        viewModelScope.launch {
            if (component.exported) {
                val directOk = runCatching {
                    val intent = Intent().apply {
                        setComponent(ComponentName(component.packageName, component.className))
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    application.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (directOk) {
                    AnalyticsHelper.logApkInspectorActivityLaunched(exported = true, success = true)
                    return@launch
                }
            }

            // Launching a non-exported activity required a Root/Shizuku
            // shell; with only the system installer there is no
            // privileged path to do it.
            AnalyticsHelper.logApkInspectorActivityLaunched(exported = component.exported, success = false)
            _uiState.update {
                it.copy(actionMessage = application.getString(R.string.inspector_launch_requires_privileged))
            }
        }
    }

    fun toggleComponent(component: AppComponentItem, enable: Boolean) {
        if (component.packageName == application.packageName) {
            _uiState.update {
                it.copy(actionMessage = application.getString(R.string.inspector_toggle_self_blocked))
            }
            return
        }
        // Enabling/disabling another app's components required a
        // Root/Shizuku shell; with only the system installer there is no
        // privileged path to do it.
        _uiState.update {
            it.copy(actionMessage = application.getString(R.string.manage_privileged_unavailable))
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }
}
