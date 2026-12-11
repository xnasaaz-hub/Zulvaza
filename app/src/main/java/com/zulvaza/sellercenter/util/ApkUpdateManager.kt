package com.zulvaza.sellercenter.util

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.zulvaza.sellercenter.BuildConfig
import com.zulvaza.sellercenter.data.local.SessionStore
import com.zulvaza.sellercenter.data.model.AppUpdateCheckResponse
import com.zulvaza.sellercenter.data.model.AppUpdateReleaseInfo
import com.zulvaza.sellercenter.data.remote.DashboardApiClient
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

enum class ApkDownloadStatus {
    IDLE,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    READY_TO_INSTALL,
    FAILED
}

data class ApkUpdateUiState(
    val isChecking: Boolean = false,
    val checkError: String? = null,
    val updateAvailable: Boolean = false,
    val release: AppUpdateReleaseInfo? = null,
    val lastCheckedAtMs: Long = 0L,
    val autoDownloadEnabled: Boolean = false,
    val downloadStatus: ApkDownloadStatus = ApkDownloadStatus.IDLE,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val verifiedApkFile: File? = null,
    val errorMessage: String? = null,
    val needsUnknownSourcesPermission: Boolean = false
)

class ApkUpdateManager(
    private val context: Context,
    private val dashboardApi: DashboardApiClient,
    private val sessionStore: SessionStore
) {
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        android.util.Log.w("ApkUpdateManager", "Uncaught coroutine failure in ApkUpdateManager", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val downloadManager by lazy {
        runCatching {
            context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        }.getOrNull()
    }

    private val _state = MutableStateFlow(ApkUpdateUiState())
    val state: StateFlow<ApkUpdateUiState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var activeDownloadId: Long = -1L

    fun initialize() {
        scope.launch {
            runCatching {
                val autoDownload = sessionStore.isAutoDownloadUpdatesEnabled()
                val needsInstallPerm = !canInstallUnknownApps()
                _state.update {
                    it.copy(
                        autoDownloadEnabled = autoDownload,
                        needsUnknownSourcesPermission = needsInstallPerm
                    )
                }
                val active = sessionStore.loadActiveUpdateDownload()
                if (active != null) {
                    activeDownloadId = active.first
                    startPollingDownload(active.first, active.second)
                }
            }
        }
    }

    suspend fun setAutoDownloadEnabled(enabled: Boolean) {
        sessionStore.setAutoDownloadUpdates(enabled)
        _state.update { it.copy(autoDownloadEnabled = enabled) }
        val current = _state.value
        if (enabled &&
            current.updateAvailable &&
            current.release != null &&
            (current.downloadStatus == ApkDownloadStatus.IDLE || current.downloadStatus == ApkDownloadStatus.FAILED)
        ) {
            startDownload(current.release)
        }
    }

    suspend fun refreshMetadata(accessToken: String? = null): AppUpdateCheckResponse? {
        _state.update { it.copy(isChecking = true, checkError = null) }
        return try {
            val installedInfo = getInstalledPackageInfoCompat(context.packageManager, context.packageName)
            val installedVersionCode = installedInfo?.let { PackageInfoCompat.getLongVersionCode(it) }
                ?: BuildConfig.VERSION_CODE.toLong()

            val response = dashboardApi.checkAppUpdate(
                currentVersionCode = installedVersionCode,
                packageName = context.packageName,
                accessToken = accessToken
            )
            val nowMs = System.currentTimeMillis()
            val rel = response.release
            val needsInstallPerm = !canInstallUnknownApps()

            val packageMatches = rel != null &&
                (rel.packageName.isNullOrBlank() || rel.packageName == context.packageName)

            if (!response.updateAvailable || rel == null || !packageMatches) {
                cleanupUnusedApks(keepVersionCode = null)
                _state.update {
                    it.copy(
                        isChecking = false,
                        checkError = null,
                        updateAvailable = false,
                        release = null,
                        lastCheckedAtMs = nowMs,
                        needsUnknownSourcesPermission = needsInstallPerm
                    )
                }
                return response
            }

            if (!rel.apkUrl.startsWith("https://", ignoreCase = true)) {
                _state.update {
                    it.copy(
                        isChecking = false,
                        checkError = "Update release URL must use HTTPS.",
                        updateAvailable = false,
                        release = null,
                        lastCheckedAtMs = nowMs
                    )
                }
                return null
            }

            val existingFile = apkTargetFile(rel.versionCode)
            val existingVerified = if (existingFile != null && existingFile.exists() && existingFile.length() > 0L) {
                verifyArchiveFile(existingFile, rel.versionCode) == null
            } else {
                false
            }

            _state.update {
                it.copy(
                    isChecking = false,
                    checkError = null,
                    updateAvailable = true,
                    release = rel,
                    lastCheckedAtMs = nowMs,
                    needsUnknownSourcesPermission = needsInstallPerm,
                    downloadStatus = if (existingVerified) ApkDownloadStatus.READY_TO_INSTALL else it.downloadStatus,
                    verifiedApkFile = if (existingVerified) existingFile else null,
                    progressPercent = if (existingVerified) 100 else it.progressPercent
                )
            }

            val latestState = _state.value
            if (!existingVerified &&
                latestState.autoDownloadEnabled &&
                latestState.downloadStatus in setOf(ApkDownloadStatus.IDLE, ApkDownloadStatus.FAILED)
            ) {
                startDownload(rel)
            }
            response
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isChecking = false,
                    checkError = e.message ?: "Unable to check for updates"
                )
            }
            null
        }
    }

    fun startDownload(release: AppUpdateReleaseInfo) {
        if (!release.packageName.isNullOrBlank() && release.packageName != context.packageName) {
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.FAILED,
                    errorMessage = "Release package (${release.packageName}) does not match ${context.packageName}."
                )
            }
            return
        }
        if (!release.apkUrl.startsWith("https://", ignoreCase = true)) {
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.FAILED,
                    errorMessage = "Only HTTPS APK downloads are allowed."
                )
            }
            return
        }
        val dm = downloadManager
        if (dm == null) {
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.FAILED,
                    errorMessage = "Android DownloadManager service is unavailable."
                )
            }
            return
        }

        scope.launch {
            val targetFile = apkTargetFile(release.versionCode)
            if (targetFile == null) {
                _state.update {
                    it.copy(
                        downloadStatus = ApkDownloadStatus.FAILED,
                        errorMessage = "App download storage directory is unavailable."
                    )
                }
                return@launch
            }

            cleanupUnusedApks(keepVersionCode = null)
            if (targetFile.exists()) {
                runCatching { targetFile.delete() }
            }

            val existing = sessionStore.loadActiveUpdateDownload()
            if (existing != null) {
                runCatching { dm.remove(existing.first) }
                sessionStore.clearActiveUpdateDownload()
            }

            val request = try {
                DownloadManager.Request(Uri.parse(release.apkUrl))
                    .setTitle("ZULVAZA Seller Center v${release.versionName}")
                    .setDescription("Downloading ZULVAZA Seller Center app update")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setMimeType("application/vnd.android.package-archive")
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(true)
                    .setDestinationInExternalFilesDir(
                        context,
                        Environment.DIRECTORY_DOWNLOADS,
                        apkFileName(release.versionCode)
                    )
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        downloadStatus = ApkDownloadStatus.FAILED,
                        errorMessage = e.message ?: "Invalid download URL"
                    )
                }
                return@launch
            }

            val downloadId = runCatching { dm.enqueue(request) }.getOrElse { err ->
                _state.update {
                    it.copy(
                        downloadStatus = ApkDownloadStatus.FAILED,
                        errorMessage = err.message ?: "Unable to start download"
                    )
                }
                return@launch
            }

            activeDownloadId = downloadId
            sessionStore.saveActiveUpdateDownload(downloadId, release.versionCode)
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.DOWNLOADING,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    verifiedApkFile = null,
                    errorMessage = null
                )
            }
            startPollingDownload(downloadId, release.versionCode)
        }
    }

    fun cancelDownload() {
        pollJob?.cancel()
        pollJob = null
        scope.launch {
            val active = sessionStore.loadActiveUpdateDownload()
            val targetId = active?.first ?: activeDownloadId
            if (targetId > 0L) {
                runCatching { downloadManager?.remove(targetId) }
            }
            activeDownloadId = -1L
            sessionStore.clearActiveUpdateDownload()
            cleanupUnusedApks(keepVersionCode = null)
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.IDLE,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    verifiedApkFile = null,
                    errorMessage = null
                )
            }
        }
    }

    suspend fun retryDownload(accessToken: String? = null) {
        val currentRelease = _state.value.release
        val refreshed = refreshMetadata(accessToken)
        val releaseToDownload = refreshed?.release?.takeIf { refreshed.updateAvailable } ?: currentRelease
        if (releaseToDownload != null) {
            startDownload(releaseToDownload)
        }
    }

    fun refreshInstallPermissionState() {
        _state.update { it.copy(needsUnknownSourcesPermission = !canInstallUnknownApps()) }
    }

    fun launchInstaller(activityContext: Context): Boolean {
        val file = _state.value.verifiedApkFile
        if (file == null || !file.exists() || file.length() <= 0L) {
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.FAILED,
                    verifiedApkFile = null,
                    errorMessage = "Verified APK file is missing. Download the update again."
                )
            }
            return false
        }

        if (!canInstallUnknownApps()) {
            _state.update { it.copy(needsUnknownSourcesPermission = true) }
            val permIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${activityContext.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { activityContext.startActivity(permIntent) }
            return false
        }

        _state.update { it.copy(needsUnknownSourcesPermission = false) }
        val apkUri = runCatching {
            FileProvider.getUriForFile(
                activityContext,
                "${activityContext.packageName}.fileprovider",
                file
            )
        }.getOrElse { err ->
            _state.update {
                it.copy(errorMessage = err.message ?: "Unable to prepare APK file URI.")
            }
            return false
        }
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            activityContext.startActivity(installIntent)
            true
        }.getOrElse { err ->
            _state.update {
                it.copy(errorMessage = err.message ?: "Unable to open Android package installer.")
            }
            false
        }
    }

    private fun canInstallUnknownApps(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
    }

    private fun startPollingDownload(downloadId: Long, expectedVersionCode: Int) {
        pollJob?.cancel()
        pollJob = scope.launch {
            val dm = downloadManager ?: return@launch
            while (true) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                var status = -1
                var reason = 0
                var downloaded = 0L
                var total = 0L
                val found = runCatching {
                    dm.query(query)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                            val reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                            val downloadedCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                            val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                            if (statusCol >= 0) status = cursor.getInt(statusCol)
                            if (reasonCol >= 0) reason = cursor.getInt(reasonCol)
                            if (downloadedCol >= 0) downloaded = cursor.getLong(downloadedCol)
                            if (totalCol >= 0) total = cursor.getLong(totalCol)
                            true
                        } else false
                    } ?: false
                }.getOrDefault(false)

                if (!found) {
                    sessionStore.clearActiveUpdateDownload()
                    activeDownloadId = -1L
                    _state.update {
                        it.copy(
                            downloadStatus = ApkDownloadStatus.IDLE,
                            progressPercent = 0,
                            downloadedBytes = 0L,
                            totalBytes = 0L
                        )
                    }
                    break
                }

                val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                when (status) {
                    DownloadManager.STATUS_RUNNING,
                    DownloadManager.STATUS_PENDING -> {
                        _state.update {
                            it.copy(
                                downloadStatus = ApkDownloadStatus.DOWNLOADING,
                                progressPercent = pct,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                errorMessage = null
                            )
                        }
                    }
                    DownloadManager.STATUS_PAUSED -> {
                        _state.update {
                            it.copy(
                                downloadStatus = ApkDownloadStatus.PAUSED,
                                progressPercent = pct,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                errorMessage = "Download paused — waiting for network"
                            )
                        }
                    }
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        sessionStore.clearActiveUpdateDownload()
                        activeDownloadId = -1L
                        val targetFile = apkTargetFile(expectedVersionCode)
                        if (targetFile == null || !targetFile.exists()) {
                            _state.update {
                                it.copy(
                                    downloadStatus = ApkDownloadStatus.FAILED,
                                    errorMessage = "Downloaded APK file could not be accessed."
                                )
                            }
                        } else {
                            verifyApkAndPrepareInstall(targetFile, expectedVersionCode)
                        }
                        break
                    }
                    DownloadManager.STATUS_FAILED -> {
                        sessionStore.clearActiveUpdateDownload()
                        activeDownloadId = -1L
                        _state.update {
                            it.copy(
                                downloadStatus = ApkDownloadStatus.FAILED,
                                errorMessage = mapDownloadErrorReason(reason)
                            )
                        }
                        break
                    }
                }
                delay(450L)
            }
        }
    }

    private suspend fun verifyApkAndPrepareInstall(file: File, expectedVersionCode: Int) = withContext(Dispatchers.IO) {
        _state.update {
            it.copy(
                downloadStatus = ApkDownloadStatus.VERIFYING,
                progressPercent = 100,
                errorMessage = null
            )
        }
        val failureReason = verifyArchiveFile(file, expectedVersionCode)
        if (failureReason != null) {
            runCatching { file.delete() }
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.FAILED,
                    verifiedApkFile = null,
                    errorMessage = failureReason
                )
            }
        } else {
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.READY_TO_INSTALL,
                    verifiedApkFile = file,
                    errorMessage = null,
                    needsUnknownSourcesPermission = !canInstallUnknownApps()
                )
            }
        }
    }

    private fun verifyArchiveFile(file: File, expectedVersionCode: Int): String? {
        if (!file.exists() || file.length() <= 0L) {
            return "Downloaded APK file is missing or empty."
        }
        val pm = context.packageManager
        val archiveInfo = getPackageArchiveInfoCompat(pm, file.absolutePath)
            ?: return "Downloaded file is not a valid Android APK archive."

        val installedInfo = getInstalledPackageInfoCompat(pm, context.packageName)
            ?: return "Unable to inspect currently installed ZULVAZA Seller Center signature."

        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        val installedVersionCode = PackageInfoCompat.getLongVersionCode(installedInfo)
        if (expectedVersionCode > 0 && archiveVersionCode < expectedVersionCode.toLong()) {
            return "Downloaded APK version ($archiveVersionCode) does not match expected release ($expectedVersionCode)."
        }

        val archiveDigests = extractSigningCertSha256Digests(archiveInfo)
        val installedDigests = extractSigningCertSha256Digests(installedInfo)

        return validateApkArchiveMetadata(
            archivePackageName = archiveInfo.packageName,
            expectedPackageName = context.packageName,
            archiveVersionCode = archiveVersionCode,
            installedVersionCode = installedVersionCode,
            archiveCertDigests = archiveDigests,
            installedCertDigests = installedDigests
        )
    }

    @Suppress("DEPRECATION")
    private fun getPackageArchiveInfoCompat(pm: PackageManager, archivePath: String): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(archivePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(archivePath, flags)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfoCompat(pm: PackageManager, packageName: String): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(packageName, flags)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractSigningCertSha256Digests(info: PackageInfo): Set<String> {
        val sigs = mutableListOf<Signature>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            if (signingInfo != null) {
                val arr = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                if (arr != null) sigs.addAll(arr)
            }
        }
        if (sigs.isEmpty()) {
            info.signatures?.filterNotNull()?.let { sigs.addAll(it) }
        }
        return sigs.mapNotNull { sig ->
            runCatching {
                MessageDigest.getInstance("SHA-256")
                    .digest(sig.toByteArray())
                    .joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }

    private fun apkFileName(versionCode: Int): String = "zulvaza-seller-v$versionCode.apk"

    private fun apkTargetFile(versionCode: Int): File? {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        if (!dir.exists()) dir.mkdirs()
        return File(dir, apkFileName(versionCode))
    }

    private fun cleanupUnusedApks(keepVersionCode: Int?) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
        val keepName = keepVersionCode?.let { apkFileName(it) }
        dir.listFiles()?.forEach { file ->
            if (file.isFile &&
                file.name.startsWith("zulvaza-seller-v") &&
                file.name.endsWith(".apk") &&
                file.name != keepName
            ) {
                runCatching { file.delete() }
            }
        }
    }

    private fun mapDownloadErrorReason(reason: Int): String {
        return when (reason) {
            DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Not enough storage space to download update."
            DownloadManager.ERROR_CANNOT_RESUME -> "Download interrupted and could not resume. Retry."
            DownloadManager.ERROR_HTTP_DATA_ERROR,
            DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Server returned an invalid update file response."
            DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Download failed due to too many redirects."
            else -> "Update download failed. Check connection and retry."
        }
    }

    companion object {
        fun validateApkArchiveMetadata(
            archivePackageName: String?,
            expectedPackageName: String,
            archiveVersionCode: Long,
            installedVersionCode: Long,
            archiveCertDigests: Set<String>,
            installedCertDigests: Set<String>
        ): String? {
            if (archivePackageName.isNullOrBlank() || archivePackageName != expectedPackageName) {
                return "APK package ID ($archivePackageName) does not match $expectedPackageName."
            }
            if (archiveVersionCode <= installedVersionCode) {
                return "Update version ($archiveVersionCode) must be newer than installed version ($installedVersionCode)."
            }
            if (archiveCertDigests.isEmpty() || installedCertDigests.isEmpty()) {
                return "Unable to verify APK signing certificate."
            }
            if (archiveCertDigests != installedCertDigests) {
                return "APK signing certificate does not match the installed app."
            }
            return null
        }
    }
}
