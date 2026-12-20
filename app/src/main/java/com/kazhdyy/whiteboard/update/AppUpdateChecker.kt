package com.kazhdyy.whiteboard.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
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

data class DownloadProgress(
    val bytesRead: Long,
    val totalBytes: Long,
    val percent: Int,
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult()
    data object UpToDate : UpdateCheckResult()
    data object Error : UpdateCheckResult()
}

/**
 * Lightweight, zero-dependency GitHub Release update checker and in-app installer
 * using only [HttpURLConnection], [org.json.JSONObject], and [PackageInstaller.Session]
 * to keep RAM strictly under 100 MB.
 */
object AppUpdateChecker {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/SpandanBiswaz/Kazhdyy/releases/latest"
    private val VERSIONED_APK_REGEX =
        Regex("""^kazhdyy-v\d+(\.\d+)*\.apk$""", RegexOption.IGNORE_CASE)
    private val VERSION_EXTRACT_REGEX =
        Regex("""^kazhdyy-v(\d+(?:\.\d+)*)\.apk$""", RegexOption.IGNORE_CASE)
    private const val UPDATES_SUBDIR = "updates"
    private const val MIN_VALID_APK_BYTES = 1_000_000L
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

    private fun updatesDir(context: Context): File =
        File(context.filesDir, UPDATES_SUBDIR)

    /**
     * Normalizes version labels for APK file naming (`v3.0` -> `3.0`, `3.1` -> `3.1`, `3` -> `3`).
     */
    private fun sanitizeVersionForFile(versionName: String): String =
        versionName.trim().trimStart('v', 'V').substringBefore('-').substringBefore('+')

    /**
     * Shared cache lookup: returns the app-private APK for [expectedVersionName] if it exists,
     * is larger than 1 MB, and passes Android archive validation (`getPackageArchiveInfo`).
     */
    fun getCachedUpdateApk(context: Context, expectedVersionName: String): File? {
        val cleanVersion = sanitizeVersionForFile(expectedVersionName)
        if (cleanVersion.isEmpty()) return null
        val file = File(updatesDir(context), "kazhdyy-v$cleanVersion.apk")
        if (!file.exists() || file.length() <= MIN_VALID_APK_BYTES) return null
        val valid = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) != null
        }.getOrDefault(false)
        return if (valid) file else null
    }

    /**
     * Removes older downloaded `kazhdyy-v*.apk` (and `.part`) files from app-private storage.
     */
    fun cleanupStaleApks(context: Context, keepVersionName: String) {
        val dir = updatesDir(context)
        if (!dir.exists()) return
        val keepName = "kazhdyy-v${sanitizeVersionForFile(keepVersionName)}.apk"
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
     * Streams the release APK strictly in-app on [Dispatchers.IO] into app-private storage
     * (`filesDir/updates/kazhdyy-vX.Y.apk`) using an 8 KB buffer and atomic `.part` -> `.apk` rename.
     * Emits real progress (`bytesRead`, `totalBytes`, `percent = 0..100`) on [Dispatchers.Main].
     * Skips downloading when [getCachedUpdateApk] already holds a valid APK.
     */
    suspend fun downloadApkWithProgress(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (DownloadProgress) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val cleanVersion = sanitizeVersionForFile(update.versionName)
        if (cleanVersion.isEmpty()) return@withContext null

        cleanupStaleApks(appContext, cleanVersion)

        getCachedUpdateApk(appContext, cleanVersion)?.let { cached ->
            val size = cached.length()
            withContext(Dispatchers.Main) {
                onProgress(DownloadProgress(bytesRead = size, totalBytes = size, percent = 100))
            }
            return@withContext cached
        }

        val apkUrl = update.apkDownloadUrl ?: return@withContext null
        val finalFile = File(updatesDir(appContext), "kazhdyy-v$cleanVersion.apk")
        val partFile = File(updatesDir(appContext), "kazhdyy-v$cleanVersion.apk.part")
        finalFile.parentFile?.mkdirs()
        if (partFile.exists()) runCatching { partFile.delete() }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 25_000
                setRequestProperty("User-Agent", "Kazhdyy-Android/${BuildConfig.VERSION_NAME}")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val totalBytes = connection.contentLengthLong
            var bytesRead = 0L
            var lastReportedPct = -1
            withContext(Dispatchers.Main) {
                onProgress(DownloadProgress(bytesRead = 0L, totalBytes = totalBytes, percent = 0))
            }

            connection.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        bytesRead += read
                        if (totalBytes > 0L) {
                            val pct = ((bytesRead * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                val snapBytes = bytesRead
                                withContext(Dispatchers.Main) {
                                    onProgress(
                                        DownloadProgress(
                                            bytesRead = snapBytes,
                                            totalBytes = totalBytes,
                                            percent = pct,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    output.flush()
                }
            }

            val valid = partFile.exists() &&
                partFile.length() > MIN_VALID_APK_BYTES &&
                runCatching {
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
            val finalSize = finalFile.length()
            withContext(Dispatchers.Main) {
                onProgress(DownloadProgress(bytesRead = finalSize, totalBytes = finalSize, percent = 100))
            }
            finalFile
        } catch (_: Exception) {
            runCatching { partFile.delete() }
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Finds the newest valid cached `kazhdyy-v*.apk` file in app-private storage that is newer
     * than [currentVersionName]. Used by the About dialog to show "Ready to restart (vX.Y)".
     */
    fun findCachedNewerApk(
        context: Context,
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): Pair<String, File>? {
        val dir = updatesDir(context)
        if (!dir.exists()) return null
        var best: Pair<String, File>? = null
        dir.listFiles()?.forEach { file ->
            val match = VERSION_EXTRACT_REGEX.matchEntire(file.name) ?: return@forEach
            val ver = match.groupValues[1]
            if (!isNewerVersion(ver, currentVersionName)) return@forEach
            val validFile = getCachedUpdateApk(context, ver) ?: return@forEach
            if (best == null || isNewerVersion(ver, best!!.first)) {
                best = ver to validFile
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
}
