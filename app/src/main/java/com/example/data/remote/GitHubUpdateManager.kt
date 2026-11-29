package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ReleaseApkAssetCandidate(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class SelectedReleaseApk(
    val asset: ReleaseApkAssetCandidate,
    val isDebugAsset: Boolean,
    val isCompatibleSignature: Boolean
)

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val buildCode: Int? = null,
    val releaseTitle: String,
    val releaseNotes: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val isDebugApkAsset: Boolean = false,
    val isCompatibleSignature: Boolean = true,
    val isNewerThanCurrent: Boolean
)

sealed class AppUpdateStatus {
    data object Idle : AppUpdateStatus()
    data object Checking : AppUpdateStatus()
    data class UpToDate(val currentVersion: String, val checkedTag: String?) : AppUpdateStatus()
    data class UpdateAvailable(val release: GitHubReleaseInfo) : AppUpdateStatus()
    data class Error(val message: String, val htmlUrl: String? = null) : AppUpdateStatus()
}

object GitHubUpdateManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun checkLatestRelease(repoSlug: String): GitHubReleaseInfo = withContext(Dispatchers.IO) {
        val cleanSlug = repoSlug.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .trim('/')
            .ifBlank { SupabaseConfig.DEFAULT_GITHUB_REPO }
        require(cleanSlug.contains("/") && cleanSlug.split("/").size == 2) {
            "Invalid update source configuration"
        }

        val parsedReleases = fetchPublishedReleases(cleanSlug).map { relJson ->
            parseReleaseJson(
                json = relJson,
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE,
                isCurrentDebugBuild = BuildConfig.DEBUG,
                supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
            )
        }

        selectHighestRelease(parsedReleases)
            ?: throw IllegalStateException("No published release found yet for ZULVAZA Seller Center.")
    }

    private fun fetchPublishedReleases(cleanSlug: String): List<JSONObject> {
        val listReq = Request.Builder()
            .url("https://api.github.com/repos/$cleanSlug/releases?per_page=20")
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Accept", "application/vnd.github+json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "ZulvazaSellerCenter/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(listReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) {
                val arr = JSONArray(body)
                val list = mutableListOf<JSONObject>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    if (!obj.optBoolean("draft", false)) {
                        list += obj
                    }
                }
                if (list.isNotEmpty()) return list
            } else if (resp.code != 404) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Unable to reach update server (${resp.code})"
                throw IllegalStateException(msg)
            }
        }

        // Direct /releases/latest fallback
        val latestReq = Request.Builder()
            .url("https://api.github.com/repos/$cleanSlug/releases/latest")
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Accept", "application/vnd.github+json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "ZulvazaSellerCenter/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(latestReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) {
                return listOf(JSONObject(body))
            }
            if (resp.code == 404) {
                throw IllegalStateException(
                    "No downloadable release is published yet. Trigger the APK release build first."
                )
            }
            val msg = runCatching { JSONObject(body).optString("message") }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "Update check failed (${resp.code})"
            throw IllegalStateException(msg)
        }
    }

    internal fun selectHighestRelease(releases: List<GitHubReleaseInfo>): GitHubReleaseInfo? {
        if (releases.isEmpty()) return null
        val withApk = releases.filter { !it.apkDownloadUrl.isNullOrBlank() }
        val pool = withApk.ifEmpty { releases }
        return pool.maxWithOrNull { a, b ->
            val verCmp = compareVersions(a.versionName, b.versionName)
            if (verCmp != 0) {
                verCmp
            } else {
                val bA = a.buildCode ?: -1
                val bB = b.buildCode ?: -1
                bA.compareTo(bB)
            }
        }
    }

    internal fun parseReleaseJson(
        json: JSONObject,
        currentVersionName: String,
        currentVersionCode: Int,
        isCurrentDebugBuild: Boolean,
        supportedAbis: List<String> = emptyList()
    ): GitHubReleaseInfo {
        val tag = json.optString("tag_name").ifBlank { json.optString("name") }
        val remoteVersion = normalizeVersion(tag)
        val currentVersion = normalizeVersion(currentVersionName)
        val releaseTitle = json.optString("name").ifBlank { tag }
        val releaseNotes = json.optString("body").ifBlank { "Performance upgrades, security fixes, and UI polish." }
        val publishedAt = json.optString("published_at")
        val htmlUrl = json.optString("html_url")
        val remoteBuildCode = extractBuildCode(tag, releaseTitle)

        val candidates = mutableListOf<ReleaseApkAssetCandidate>()
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                    candidates += ReleaseApkAssetCandidate(
                        name = name,
                        downloadUrl = url,
                        sizeBytes = asset.optLong("size", 0L)
                    )
                }
            }
        }

        val selected = selectBestApkAsset(candidates, isCurrentDebugBuild, supportedAbis)
        val newer = isReleaseNewer(
            remoteVersion = remoteVersion,
            remoteBuildCode = remoteBuildCode,
            currentVersion = currentVersion,
            currentBuildCode = currentVersionCode
        )

        return GitHubReleaseInfo(
            tagName = tag,
            versionName = remoteVersion,
            buildCode = remoteBuildCode,
            releaseTitle = releaseTitle,
            releaseNotes = releaseNotes,
            publishedAt = publishedAt,
            htmlUrl = htmlUrl,
            apkDownloadUrl = selected?.asset?.downloadUrl,
            apkFileName = selected?.asset?.name,
            apkSizeBytes = selected?.asset?.sizeBytes ?: 0L,
            isDebugApkAsset = selected?.isDebugAsset ?: false,
            isCompatibleSignature = selected?.isCompatibleSignature ?: true,
            isNewerThanCurrent = newer
        )
    }

    fun selectBestApkAsset(
        candidates: List<ReleaseApkAssetCandidate>,
        isCurrentDebugBuild: Boolean,
        supportedAbis: List<String> = emptyList()
    ): SelectedReleaseApk? {
        if (candidates.isEmpty()) return null
        val debugAssets = candidates.filter { it.name.contains("debug", ignoreCase = true) }
        val releaseAssets = candidates.filterNot { it.name.contains("debug", ignoreCase = true) }

        fun pickByAbi(pool: List<ReleaseApkAssetCandidate>): ReleaseApkAssetCandidate? {
            if (pool.isEmpty()) return null
            // Prefer single universal release APK first if present, else match ABI
            val universal = pool.firstOrNull { it.name.contains("universal", ignoreCase = true) }
            if (universal != null) return universal
            for (abi in supportedAbis) {
                val matched = pool.firstOrNull { it.name.contains(abi, ignoreCase = true) }
                if (matched != null) return matched
            }
            return pool.firstOrNull { it.name.contains("release", ignoreCase = true) }
                ?: pool.firstOrNull()
        }

        return if (isCurrentDebugBuild) {
            val matchingDebug = pickByAbi(debugAssets)
            if (matchingDebug != null) {
                SelectedReleaseApk(
                    asset = matchingDebug,
                    isDebugAsset = true,
                    isCompatibleSignature = true
                )
            } else {
                val fallbackRelease = pickByAbi(releaseAssets) ?: candidates.first()
                SelectedReleaseApk(
                    asset = fallbackRelease,
                    isDebugAsset = false,
                    isCompatibleSignature = false
                )
            }
        } else {
            val matchingRelease = pickByAbi(releaseAssets)
            if (matchingRelease != null) {
                SelectedReleaseApk(
                    asset = matchingRelease,
                    isDebugAsset = false,
                    isCompatibleSignature = true
                )
            } else {
                val fallbackDebug = pickByAbi(debugAssets) ?: candidates.first()
                SelectedReleaseApk(
                    asset = fallbackDebug,
                    isDebugAsset = true,
                    isCompatibleSignature = false
                )
            }
        }
    }

    fun extractBuildCode(tag: String, releaseTitle: String): Int? {
        val tagBuild = Regex("(?i)-b(\\d+)\\b").find(tag)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (tagBuild != null) return tagBuild
        return Regex("(?i)\\bBuild\\s+(\\d+)\\b").find(releaseTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    fun isReleaseNewer(
        remoteVersion: String,
        remoteBuildCode: Int?,
        currentVersion: String,
        currentBuildCode: Int
    ): Boolean {
        val cmp = compareVersions(remoteVersion, currentVersion)
        if (cmp > 0) return true
        if (cmp < 0) return false
        return remoteBuildCode != null && remoteBuildCode > currentBuildCode
    }

    /**
     * Opens the official release page or direct release download URL in the system browser
     * via Intent.ACTION_VIEW without requesting REQUEST_INSTALL_PACKAGES.
     */
    fun openUpdateInBrowser(context: Context, release: GitHubReleaseInfo): Boolean {
        val targetUrl = release.apkDownloadUrl?.takeIf { it.isNotBlank() }
            ?: release.htmlUrl.takeIf { it.isNotBlank() }
            ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun normalizeVersion(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
    }

    fun compareVersions(remote: String, current: String): Int {
        val rParts = remote.split(".").mapNotNull { it.filter { c -> c.isDigit() }.toIntOrNull() }
        val cParts = current.split(".").mapNotNull { it.filter { c -> c.isDigit() }.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }
}
