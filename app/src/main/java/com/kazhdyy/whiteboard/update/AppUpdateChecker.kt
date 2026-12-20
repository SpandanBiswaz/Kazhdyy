package com.kazhdyy.whiteboard.update

import android.app.DownloadManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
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
     * Returns the cached APK file for [versionName] if it exists and passes basic
     * Android archive validation (`getPackageArchiveInfo`).
     */
    fun getCachedApkFile(context: Context, versionName: String): File? {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        val file = File(dir, "kazhdyy-v$versionName.apk")
        if (!file.exists() || file.length() <= 0L) return null
        val valid = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) != null
        }.getOrDefault(false)
        return if (valid) file else null
    }

    /**
     * Removes older downloaded `kazhdyy-v*.apk` (and `.part`) files to keep storage lean.
     */
    fun cleanupStaleApks(context: Context, keepVersionName: String) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
        val keepName = "kazhdyy-v$keepVersionName.apk"
        dir.listFiles()?.forEach { file ->
            val n = file.name
            if (n.startsWith("kazhdyy-v", ignoreCase = true) &&
                (n.endsWith(".apk", ignoreCase = true) || n.endsWith(".apk.part", ignoreCase = true)) &&
                !n.equals(keepName, ignoreCase = true)
            ) {
                runCatching { file.delete() }
            }
        }
    }

    /**
     * Downloads the release APK on [Dispatchers.IO] with streaming progress (`0..100`),
     * skipping the download if a valid cached APK already exists.
     */
    suspend fun downloadApkWithProgress(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (Int) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        cleanupStaleApks(appContext, update.versionName)

        getCachedApkFile(appContext, update.versionName)?.let { cached ->
            onProgress(100)
            return@withContext cached
        }

        val apkUrl = update.apkDownloadUrl ?: return@withContext null
        val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return@withContext null
        if (!dir.exists()) dir.mkdirs()

        val finalFile = File(dir, "kazhdyy-v${update.versionName}.apk")
        val partFile = File(dir, "kazhdyy-v${update.versionName}.apk.part")
        if (partFile.exists()) runCatching { partFile.delete() }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "Kazhdyy-Android/${BuildConfig.VERSION_NAME}")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L
            var lastReportedPct = -1
            onProgress(0)

            connection.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }

            val valid = runCatching {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageArchiveInfo(partFile.absolutePath, 0) != null
            }.getOrDefault(false)
            if (!valid) {
                runCatching { partFile.delete() }
                return@withContext null
            }

            if (finalFile.exists()) runCatching { finalFile.delete() }
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                runCatching { partFile.delete() }
            }
            onProgress(100)
            finalFile
        } catch (_: Exception) {
            runCatching { partFile.delete() }
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Finds the newest valid cached `kazhdyy-v*.apk` file that is newer than [currentVersionName].
     * Used by the About dialog to show "Ready to restart" without re-downloading.
     */
    fun findCachedNewerApk(
        context: Context,
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): Pair<String, File>? {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        val versionExtract = Regex("""^kazhdyy-v(\d+\.\d+\.\d+)\.apk$""", RegexOption.IGNORE_CASE)
        var best: Pair<String, File>? = null
        dir.listFiles()?.forEach { file ->
            val match = versionExtract.matchEntire(file.name) ?: return@forEach
            val ver = match.groupValues[1]
            if (!isNewerVersion(ver, currentVersionName)) return@forEach
            if (getCachedApkFile(context, ver) == null) return@forEach
            if (best == null || isNewerVersion(ver, best!!.first)) {
                best = ver to file
            }
        }
        return best
    }

    /**
     * Stages and commits [apkFile] via Android's [PackageInstaller.Session] API.
     * Handles `STATUS_PENDING_USER_ACTION`, `STATUS_SUCCESS`, and `STATUS_FAILURE_*` cleanly.
     */
    suspend fun installWithPackageInstaller(
        context: Context,
        apkFile: File,
        onError: (String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            withContext(Dispatchers.Main) {
                onError("Update file is missing. Please download again.")
            }
            return@withContext
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !appContext.packageManager.canRequestPackageInstalls()
        ) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    appContext,
                    "Allow Kazhdyy to install updates, then tap Restart",
                    Toast.LENGTH_LONG,
                ).show()
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}"),
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                runCatching { appContext.startActivity(settingsIntent) }
            }
            return@withContext
        }

        val action = "${appContext.packageName}.INSTALL_COMMIT_RESULT"
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(recvContext: Context, intent: Intent) {
                if (intent.action != action) return
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                when (status) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(Intent.EXTRA_INTENT)
                        }
                        if (confirmIntent != null) {
                            confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { appContext.startActivity(confirmIntent) }
                                .onFailure {
                                    runCatching { appContext.unregisterReceiver(this) }
                                    onError("Couldn't open system update prompt.")
                                }
                        } else {
                            runCatching { appContext.unregisterReceiver(this) }
                            onError("Missing system update confirmation intent.")
                        }
                    }
                    PackageInstaller.STATUS_SUCCESS -> {
                        runCatching { appContext.unregisterReceiver(this) }
                    }
                    else -> {
                        runCatching { appContext.unregisterReceiver(this) }
                        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                            ?.takeIf { it.isNotBlank() }
                            ?: "Update installation failed (code $status)."
                        onError(msg)
                    }
                }
            }
        }

        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(action),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        var session: PackageInstaller.Session? = null
        try {
            val installer = appContext.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setSize(apkFile.length())
            val sessionId = installer.createSession(params)
            session = installer.openSession(sessionId)

            apkFile.inputStream().use { input ->
                session.openWrite("kazhdyy_update", 0, apkFile.length()).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    session.fsync(output)
                }
            }

            val callbackIntent = Intent(action).apply {
                setPackage(appContext.packageName)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(appContext, sessionId, callbackIntent, flags)
            session.commit(pendingIntent.intentSender)
        } catch (e: Exception) {
            runCatching { session?.abandon() }
            runCatching { appContext.unregisterReceiver(receiver) }
            withContext(Dispatchers.Main) {
                onError(e.message ?: "Failed to stage update package.")
            }
        }
    }

    /**
     * Launches the Android system package installer via [FileProvider] for a downloaded APK.
     */
    fun installApk(context: Context, apkFile: File, fallbackUrl: String) {
        launchApkInstaller(context.applicationContext, apkFile, fallbackUrl)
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
