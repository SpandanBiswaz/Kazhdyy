package com.kazhdyy.whiteboard.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.kazhdyy.whiteboard.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult()
    data object UpToDate : UpdateCheckResult()
    data object Error : UpdateCheckResult()
}

/**
 * Lightweight, zero-dependency GitHub Release update checker using only
 * [HttpURLConnection] and [org.json.JSONObject] to keep RAM strictly under 100 MB.
 */
object AppUpdateChecker {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/SpandanBiswaz/Kazhdyy/releases/latest"
    private val VERSIONED_APK_REGEX =
        Regex("""^kazhdyy-v\d+\.\d+\.\d+\.apk$""", RegexOption.IGNORE_CASE)
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 5_000

    /**
     * Checks GitHub Releases on [Dispatchers.IO] and returns [AppUpdateInfo] if a newer
     * semantic version exists, or `null` on up-to-date, offline, timeout, rate-limit, or parse error.
     */
    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): AppUpdateInfo? = when (val result = checkForUpdateResult(currentVersionName)) {
        is UpdateCheckResult.UpdateAvailable -> result.info
        UpdateCheckResult.UpToDate, UpdateCheckResult.Error -> null
    }

    /**
     * Checks GitHub Releases on [Dispatchers.IO] and distinguishes up-to-date vs. error/offline
     * for manual "Check for Updates" actions in the About dialog.
     */
    suspend fun checkForUpdateResult(
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Kazhdyy-Android/$currentVersionName")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext UpdateCheckResult.Error
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val release = parseReleaseJson(body) ?: return@withContext UpdateCheckResult.Error
            if (isNewerVersion(release.versionName, currentVersionName)) {
                UpdateCheckResult.UpdateAvailable(release)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (_: Exception) {
            UpdateCheckResult.Error
        } finally {
            connection?.disconnect()
        }
    }

    internal fun parseReleaseJson(jsonText: String): AppUpdateInfo? {
        return try {
            val obj = JSONObject(jsonText)
            val rawTag = obj.optString("tag_name", "").trim()
            if (rawTag.isEmpty()) return null

            val cleanVersion = rawTag.trimStart('v', 'V').trim()
            if (cleanVersion.isEmpty()) return null

            val notes = obj.optString("body", "").trim()
            val htmlUrl = obj.optString("html_url", "").trim()

            var preferredUrl: String? = null
            var fallbackApkUrl: String? = null
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "").trim()
                    val downloadUrl = asset.optString("browser_download_url", "").trim()
                    if (downloadUrl.isEmpty()) continue
                    if (VERSIONED_APK_REGEX.matches(name)) {
                        preferredUrl = downloadUrl
                        break
                    } else if (fallbackApkUrl == null && name.endsWith(".apk", ignoreCase = true)) {
                        fallbackApkUrl = downloadUrl
                    }
                }
            }

            AppUpdateInfo(
                versionName = cleanVersion,
                tagName = rawTag,
                releaseNotes = notes,
                htmlUrl = htmlUrl,
                apkDownloadUrl = preferredUrl ?: fallbackApkUrl,
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Compares numeric semantic versions (`major.minor.patch`) so `2.2.10 > 2.2.3`.
     */
    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = parseNumericVersionParts(latest)
        val currentParts = parseNumericVersionParts(current)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false

        val count = maxOf(latestParts.size, currentParts.size, 3)
        for (i in 0 until count) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseNumericVersionParts(version: String): List<Int> {
        val sanitized = version
            .trim()
            .trimStart('v', 'V')
            .substringBefore('-')
            .substringBefore('+')
        if (sanitized.isEmpty()) return emptyList()
        return sanitized.split('.').mapNotNull { it.trim().toIntOrNull() }
    }

    /**
     * Downloads the APK via [DownloadManager] and launches the package installer via [FileProvider].
     * Falls back cleanly to opening the download/release URL via `ACTION_VIEW` if needed.
     */
    fun startDownloadAndInstall(context: Context, update: AppUpdateInfo) {
        val apkUrl = update.apkDownloadUrl
        if (apkUrl.isNullOrBlank()) {
            openUrlFallback(context, update.htmlUrl)
            return
        }

        val appContext = context.applicationContext
        val fileName = "kazhdyy-v${update.versionName}.apk"
        val targetDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val targetFile = if (targetDir != null) File(targetDir, fileName) else null

        if (targetFile != null && targetFile.exists()) {
            runCatching { targetFile.delete() }
        }

        val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm == null || targetFile == null) {
            openUrlFallback(context, apkUrl)
            return
        }

        val downloadId = try {
            val request = DownloadManager.Request(Uri.parse(apkUrl)).apply {
                setTitle("Kazhdyy v${update.versionName}")
                setDescription("Downloading update…")
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            dm.enqueue(request)
        } catch (_: Exception) {
            openUrlFallback(context, apkUrl)
            return
        }

        Toast.makeText(
            appContext,
            "Downloading Kazhdyy v${update.versionName}…",
            Toast.LENGTH_SHORT,
        ).show()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(recvContext: Context, intent: Intent) {
                if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (completedId != downloadId) return

                runCatching { appContext.unregisterReceiver(this) }
                launchApkInstaller(appContext, targetFile, apkUrl)
            }
        }

        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    private fun launchApkInstaller(context: Context, apkFile: File, fallbackUrl: String) {
        if (!apkFile.exists()) {
            openUrlFallback(context, fallbackUrl)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            Toast.makeText(
                context,
                "Allow Kazhdyy to install updates, then retry",
                Toast.LENGTH_LONG,
            ).show()
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(settingsIntent) }
                .onFailure { openUrlFallback(context, fallbackUrl) }
            return
        }

        try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        } catch (_: Exception) {
            openUrlFallback(context, fallbackUrl)
        }
    }

    private fun openUrlFallback(context: Context, url: String) {
        if (url.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
