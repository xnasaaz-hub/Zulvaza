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
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.zulvaza.sellercenter.BuildConfig
import com.zulvaza.sellercenter.data.local.SessionStore
import com.zulvaza.sellercenter.data.model.AppUpdateCheckResponse
import com.zulvaza.sellercenter.data.model.AppUpdateReleaseInfo
import com.zulvaza.sellercenter.data.remote.DashboardApiClient
import com.zulvaza.sellercenter.data.remote.ZulvazaHttpClientFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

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
    val autoDownloadEnabled: Boolean = true,
    val downloadStatus: ApkDownloadStatus = ApkDownloadStatus.IDLE,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val verifiedApkFile: File? = null,
    val errorMessage: String? = null,
    val needsUnknownSourcesPermission: Boolean = false,
    val pendingAutoInstallPrompt: Boolean = false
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

    private val downloadHttpClient by lazy {
        ZulvazaHttpClientFactory.create(
            connectTimeoutSec = 15L,
            readTimeoutSec = 35L,
            writeTimeoutSec = 35L,
            pingIntervalSec = 0L
        ).newBuilder()
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val _state = MutableStateFlow(ApkUpdateUiState())
    val state: StateFlow<ApkUpdateUiState> = _state.asStateFlow()

    @Volatile private var downloadJob: Job? = null
    @Volatile private var activeHttpCall: Call? = null
    @Volatile private var cachedInstalledIdentity: Pair<Long, Set<String>>? = null
    @Volatile private var cachedVerifiedApkKey: String? = null

    fun initialize() {
        scope.launch {
            runCatching {
                val autoDownload = sessionStore.isAutoDownloadUpdatesEnabled()
                val needsInstallPerm = !canInstallUnknownApps()
                // Clear any legacy DownloadManager queue entry so we only use fast OkHttp streaming
                val legacy = sessionStore.loadActiveUpdateDownload()
                if (legacy != null) {
                    runCatching {
                        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                        dm?.remove(legacy.first)
                    }
                    sessionStore.clearActiveUpdateDownload()
                }
                // Warm installed signing identity in background once
                ensureInstalledIdentity()
                _state.update {
                    it.copy(
                        autoDownloadEnabled = autoDownload,
                        needsUnknownSourcesPermission = needsInstallPerm
                    )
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
            startDownload(current.release, autoInstallWhenReady = true)
        }
    }

    suspend fun refreshMetadata(
        accessToken: String? = null,
        force: Boolean = false
    ): AppUpdateCheckResponse? = withContext(Dispatchers.IO) {
        val snapshot = _state.value
        if (snapshot.isChecking) {
            return@withContext null
        }
        val elapsedSinceCheck = System.currentTimeMillis() - snapshot.lastCheckedAtMs
        if (!force &&
            snapshot.lastCheckedAtMs > 0L &&
            snapshot.checkError == null &&
            elapsedSinceCheck in 0L until CHECK_DEBOUNCE_MS
        ) {
            return@withContext AppUpdateCheckResponse(
                updateAvailable = snapshot.updateAvailable,
                release = snapshot.release
            )
        }

        _state.update { it.copy(isChecking = true, checkError = null) }
        try {
            val installedIdentity = ensureInstalledIdentity()
            val installedVersionCode = installedIdentity?.first ?: BuildConfig.VERSION_CODE.toLong()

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
            val isStrictlyNewer = rel != null && rel.versionCode.toLong() > installedVersionCode

            if (!response.updateAvailable || rel == null || !packageMatches || !isStrictlyNewer) {
                cleanupUnusedApks(keepVersionCode = null)
                cachedVerifiedApkKey = null
                _state.update {
                    it.copy(
                        isChecking = false,
                        checkError = null,
                        updateAvailable = false,
                        release = null,
                        lastCheckedAtMs = nowMs,
                        needsUnknownSourcesPermission = needsInstallPerm,
                        downloadStatus = if (it.downloadStatus == ApkDownloadStatus.READY_TO_INSTALL) {
                            ApkDownloadStatus.IDLE
                        } else {
                            it.downloadStatus
                        },
                        verifiedApkFile = null,
                        pendingAutoInstallPrompt = false
                    )
                }
                return@withContext response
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
                return@withContext null
            }

            val existingFile = apkTargetFile(rel.versionCode)
            val existingVerified = if (existingFile != null && existingFile.exists() && existingFile.length() > 0L) {
                val fileKey = buildVerifiedKey(existingFile, rel.versionCode)
                if (cachedVerifiedApkKey == fileKey) {
                    true
                } else {
                    val ok = verifyArchiveFile(existingFile, rel.versionCode) == null
                    if (ok) cachedVerifiedApkKey = fileKey
                    ok
                }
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
                    progressPercent = if (existingVerified) 100 else it.progressPercent,
                    downloadedBytes = if (existingVerified && existingFile != null) existingFile.length() else it.downloadedBytes,
                    totalBytes = if (existingVerified && existingFile != null) existingFile.length() else it.totalBytes
                )
            }

            val latestState = _state.value
            if (!existingVerified &&
                latestState.autoDownloadEnabled &&
                latestState.downloadStatus in setOf(ApkDownloadStatus.IDLE, ApkDownloadStatus.FAILED)
            ) {
                startDownload(rel, autoInstallWhenReady = true)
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

    fun startDownload(
        release: AppUpdateReleaseInfo,
        autoInstallWhenReady: Boolean = true
    ) {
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

        // If already downloaded & verified on disk for this release, trigger verify/install immediately!
        val existingTarget = apkTargetFile(release.versionCode)
        if (existingTarget != null && existingTarget.exists() && existingTarget.length() > 0L) {
            val fileKey = buildVerifiedKey(existingTarget, release.versionCode)
            if (cachedVerifiedApkKey == fileKey) {
                _state.update {
                    it.copy(
                        downloadStatus = ApkDownloadStatus.READY_TO_INSTALL,
                        verifiedApkFile = existingTarget,
                        progressPercent = 100,
                        downloadedBytes = existingTarget.length(),
                        totalBytes = existingTarget.length(),
                        speedBytesPerSec = 0L,
                        errorMessage = null,
                        needsUnknownSourcesPermission = !canInstallUnknownApps(),
                        pendingAutoInstallPrompt = autoInstallWhenReady
                    )
                }
                return
            }
        }

        downloadJob?.cancel()
        runCatching { activeHttpCall?.cancel() }

        downloadJob = scope.launch {
            val targetFile = apkTargetFile(release.versionCode)
            val partFile = apkPartFile(release.versionCode)
            if (targetFile == null || partFile == null) {
                _state.update {
                    it.copy(
                        downloadStatus = ApkDownloadStatus.FAILED,
                        errorMessage = "App download storage directory is unavailable."
                    )
                }
                return@launch
            }

            cleanupUnusedApks(keepVersionCode = release.versionCode)

            val existingPartBytes = if (partFile.exists()) partFile.length().coerceAtLeast(0L) else 0L
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.DOWNLOADING,
                    progressPercent = 0,
                    downloadedBytes = existingPartBytes,
                    totalBytes = 0L,
                    speedBytesPerSec = 0L,
                    verifiedApkFile = null,
                    errorMessage = null,
                    pendingAutoInstallPrompt = false
                )
            }

            NotificationHelper.showUpdateDownloadProgress(context, percent = 0, indeterminate = true)

            try {
                streamApkWithResume(
                    url = release.apkUrl,
                    partFile = partFile,
                    targetFile = targetFile,
                    existingPartBytes = existingPartBytes
                )
                coroutineContext.ensureActive()
                verifyApkAndPrepareInstall(
                    file = targetFile,
                    expectedVersionCode = release.versionCode,
                    expectedVersionName = release.versionName,
                    autoInstallWhenReady = autoInstallWhenReady
                )
            } catch (ce: CancellationException) {
                NotificationHelper.cancelUpdateDownloadNotification(context)
                throw ce
            } catch (e: Exception) {
                NotificationHelper.cancelUpdateDownloadNotification(context)
                _state.update {
                    it.copy(
                        downloadStatus = ApkDownloadStatus.FAILED,
                        speedBytesPerSec = 0L,
                        errorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Update download failed. Check connection and retry.",
                        pendingAutoInstallPrompt = false
                    )
                }
            }
        }
    }

    private suspend fun streamApkWithResume(
        url: String,
        partFile: File,
        targetFile: File,
        existingPartBytes: Long
    ) {
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
        if (existingPartBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingPartBytes-")
        }

        val call = downloadHttpClient.newCall(requestBuilder.build())
        activeHttpCall = call
        try {
            call.execute().use { response ->
                // If server does not accept resume range (416), discard partial & restart cleanly
                if (response.code == 416 && existingPartBytes > 0L) {
                    runCatching { partFile.delete() }
                    response.close()
                    streamApkWithResume(url, partFile, targetFile, existingPartBytes = 0L)
                    return
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("Server returned HTTP ${response.code} while downloading update.")
                }

                val body = response.body
                    ?: throw IllegalStateException("Empty download response from update server.")

                val isResuming = response.code == 206 && existingPartBytes > 0L
                val resumeOffset = if (isResuming) existingPartBytes else 0L
                val remainingLength = body.contentLength()
                val totalExpectedBytes = if (remainingLength > 0L) resumeOffset + remainingLength else 0L

                if (!isResuming && partFile.exists()) {
                    runCatching { partFile.delete() }
                }

                var downloaded = resumeOffset
                val startMs = SystemClock.elapsedRealtime()
                var lastUiUpdateMs = 0L
                var lastUiPercent = -1
                var lastNotifUpdateMs = 0L
                var lastNotifPercent = -1
                var bytesSinceStart = 0L
                val buffer = ByteArray(STREAM_BUFFER_BYTES)

                body.byteStream().use { input ->
                    BufferedOutputStream(
                        FileOutputStream(partFile, isResuming),
                        STREAM_BUFFER_BYTES
                    ).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            bytesSinceStart += read

                            val nowMs = SystemClock.elapsedRealtime()
                            val pct = if (totalExpectedBytes > 0L) {
                                ((downloaded * 100L) / totalExpectedBytes).toInt().coerceIn(0, 99)
                            } else {
                                0
                            }
                            if (nowMs - lastUiUpdateMs >= PROGRESS_EMIT_INTERVAL_MS ||
                                (pct > lastUiPercent && nowMs - lastUiUpdateMs >= 80L)
                            ) {
                                val elapsedSec = ((nowMs - startMs).coerceAtLeast(250L)) / 1000.0
                                val speed = (bytesSinceStart / elapsedSec).toLong().coerceAtLeast(0L)
                                lastUiUpdateMs = nowMs
                                lastUiPercent = pct
                                _state.update {
                                    it.copy(
                                        downloadStatus = ApkDownloadStatus.DOWNLOADING,
                                        progressPercent = pct,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalExpectedBytes,
                                        speedBytesPerSec = speed,
                                        errorMessage = null
                                    )
                                }
                            }
                            if (totalExpectedBytes > 0L &&
                                (pct > lastNotifPercent && (nowMs - lastNotifUpdateMs >= NOTIF_EMIT_INTERVAL_MS || pct - lastNotifPercent >= 2))
                            ) {
                                lastNotifUpdateMs = nowMs
                                lastNotifPercent = pct
                                NotificationHelper.showUpdateDownloadProgress(context, pct, indeterminate = false)
                            }
                        }
                        output.flush()
                    }
                }

                if (!partFile.exists() || partFile.length() <= 0L) {
                    throw IllegalStateException("Downloaded APK file is empty.")
                }

                if (targetFile.exists()) {
                    runCatching { targetFile.delete() }
                }
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    runCatching { partFile.delete() }
                }
            }
        } finally {
            activeHttpCall = null
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        runCatching { activeHttpCall?.cancel() }
        activeHttpCall = null
        NotificationHelper.cancelUpdateDownloadNotification(context)
        scope.launch {
            val legacy = sessionStore.loadActiveUpdateDownload()
            if (legacy != null) {
                runCatching {
                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                    dm?.remove(legacy.first)
                }
                sessionStore.clearActiveUpdateDownload()
            }
            cleanupUnusedApks(keepVersionCode = null)
            cachedVerifiedApkKey = null
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.IDLE,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    speedBytesPerSec = 0L,
                    verifiedApkFile = null,
                    errorMessage = null,
                    pendingAutoInstallPrompt = false
                )
            }
        }
    }

    suspend fun retryDownload(accessToken: String? = null) {
        val currentRelease = _state.value.release
        val refreshed = refreshMetadata(accessToken, force = true)
        val releaseToDownload = refreshed?.release?.takeIf { refreshed.updateAvailable } ?: currentRelease
        if (releaseToDownload != null) {
            startDownload(releaseToDownload, autoInstallWhenReady = true)
        }
    }

    fun refreshInstallPermissionState(activityContext: Context? = null) {
        val canInstall = canInstallUnknownApps()
        val prevState = _state.value
        val shouldResumeAutoInstall = canInstall &&
            prevState.needsUnknownSourcesPermission &&
            prevState.downloadStatus == ApkDownloadStatus.READY_TO_INSTALL &&
            prevState.verifiedApkFile?.exists() == true
        _state.update {
            it.copy(
                needsUnknownSourcesPermission = !canInstall,
                pendingAutoInstallPrompt = it.pendingAutoInstallPrompt || shouldResumeAutoInstall
            )
        }
        if (shouldResumeAutoInstall && activityContext != null) {
            consumeAutoInstallPrompt(activityContext)
        }
    }

    fun consumeAutoInstallPrompt(activityContext: Context): Boolean {
        if (!_state.value.pendingAutoInstallPrompt) return false
        _state.update { it.copy(pendingAutoInstallPrompt = false) }
        return launchInstaller(activityContext)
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
            _state.update {
                it.copy(
                    needsUnknownSourcesPermission = true,
                    pendingAutoInstallPrompt = true
                )
            }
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

        _state.update {
            it.copy(
                needsUnknownSourcesPermission = false,
                pendingAutoInstallPrompt = false
            )
        }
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
            NotificationHelper.cancelUpdateDownloadNotification(context)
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

    private suspend fun verifyApkAndPrepareInstall(
        file: File,
        expectedVersionCode: Int,
        expectedVersionName: String,
        autoInstallWhenReady: Boolean
    ) = withContext(Dispatchers.IO) {
        _state.update {
            it.copy(
                downloadStatus = ApkDownloadStatus.VERIFYING,
                progressPercent = 100,
                downloadedBytes = file.length(),
                totalBytes = file.length(),
                speedBytesPerSec = 0L,
                errorMessage = null
            )
        }
        val failureReason = verifyArchiveFile(file, expectedVersionCode)
        if (failureReason != null) {
            cachedVerifiedApkKey = null
            runCatching { file.delete() }
            NotificationHelper.cancelUpdateDownloadNotification(context)
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.FAILED,
                    verifiedApkFile = null,
                    errorMessage = failureReason,
                    pendingAutoInstallPrompt = false
                )
            }
        } else {
            cachedVerifiedApkKey = buildVerifiedKey(file, expectedVersionCode)
            NotificationHelper.showUpdateReadyNotification(context, expectedVersionName)
            _state.update {
                it.copy(
                    downloadStatus = ApkDownloadStatus.READY_TO_INSTALL,
                    verifiedApkFile = file,
                    errorMessage = null,
                    needsUnknownSourcesPermission = !canInstallUnknownApps(),
                    pendingAutoInstallPrompt = autoInstallWhenReady
                )
            }
        }
    }

    private fun ensureInstalledIdentity(): Pair<Long, Set<String>>? {
        cachedInstalledIdentity?.let { return it }
        val installedInfo = getInstalledPackageInfoCompat(context.packageManager, context.packageName)
            ?: return null
        val verCode = PackageInfoCompat.getLongVersionCode(installedInfo)
        val digests = extractSigningCertSha256Digests(installedInfo)
        return (verCode to digests).also { cachedInstalledIdentity = it }
    }

    private fun verifyArchiveFile(file: File, expectedVersionCode: Int): String? {
        if (!file.exists() || file.length() <= 0L) {
            return "Downloaded APK file is missing or empty."
        }
        val pm = context.packageManager
        val archiveInfo = getPackageArchiveInfoCompat(pm, file.absolutePath)
            ?: return "Downloaded file is not a valid Android APK archive."

        val installedIdentity = ensureInstalledIdentity()
            ?: return "Unable to inspect currently installed ZULVAZA Seller Center signature."

        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        val installedVersionCode = installedIdentity.first
        if (expectedVersionCode > 0 && archiveVersionCode < expectedVersionCode.toLong()) {
            return "Downloaded APK version ($archiveVersionCode) does not match expected release ($expectedVersionCode)."
        }

        val archiveDigests = extractSigningCertSha256Digests(archiveInfo)
        val installedDigests = installedIdentity.second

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

    private fun buildVerifiedKey(file: File, versionCode: Int): String =
        "${file.absolutePath}:$versionCode:${file.length()}:${file.lastModified()}"

    private fun apkFileName(versionCode: Int): String = "zulvaza-seller-v$versionCode.apk"

    private fun apkPartFile(versionCode: Int): File? {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "zulvaza-seller-v$versionCode.apk.part")
    }

    private fun apkTargetFile(versionCode: Int): File? {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        if (!dir.exists()) dir.mkdirs()
        return File(dir, apkFileName(versionCode))
    }

    private fun cleanupUnusedApks(keepVersionCode: Int?) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
        val keepApkName = keepVersionCode?.let { apkFileName(it) }
        val keepPartName = keepVersionCode?.let { "zulvaza-seller-v$it.apk.part" }
        dir.listFiles()?.forEach { file ->
            if (file.isFile &&
                file.name.startsWith("zulvaza-seller-v") &&
                (file.name.endsWith(".apk") || file.name.endsWith(".apk.part")) &&
                file.name != keepApkName &&
                file.name != keepPartName
            ) {
                runCatching { file.delete() }
            }
        }
    }

    companion object {
        private const val STREAM_BUFFER_BYTES = 131_072
        private const val PROGRESS_EMIT_INTERVAL_MS = 140L
        private const val NOTIF_EMIT_INTERVAL_MS = 350L
        private const val CHECK_DEBOUNCE_MS = 25_000L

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
