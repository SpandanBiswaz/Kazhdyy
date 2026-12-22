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
import org.json.JSONArray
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
    data class UpToDateTestBuild(
        val currentVersionName: String,
        val latestPublicTag: String? = null,
    ) : UpdateCheckResult()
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
    /** GitHub releases listing used for Kazhdyy TEST prerelease detection (`v1TEST`, `v2TEST`, …). */
    private const val TEST_RELEASES_URL =
        "https://api.github.com/repos/SpandanBiswaz/Kazhdyy/releases?per_page=15"
    private val VERSIONED_APK_REGEX =
        Regex("""^kazhdyy-v\d+(\.\d+)*\.apk$""", RegexOption.IGNORE_CASE)
    /** Matches Kazhdyy TEST prerelease assets such as `kazhdyy-v1TEST.apk` or `kazhdyy-v3.5TEST.apk`. */
    private val TEST_APK_REGEX =
        Regex("""^kazhdyy-v\d+(?:\.\d+)*TEST\.apk$""", RegexOption.IGNORE_CASE)
    /** Matches TEST tags such as `v1TEST`, `v3.5TEST`, or `V10test`, capturing the numeric version. */
    private val TEST_TAG_REGEX =
        Regex("""^v(\d+(?:\.\d+)*)TEST$""", RegexOption.IGNORE_CASE)
    private val VERSION_EXTRACT_REGEX =
        Regex("""^kazhdyy-v(\d+(?:\.\d+)*)\.apk$""", RegexOption.IGNORE_CASE)
    private const val UPDATES_SUBDIR = "updates"
    private const val MIN_VALID_APK_BYTES = 1_000_000L
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 5_000

    /**
     * Checks GitHub Releases on [Dispatchers.IO] and returns [AppUpdateInfo] if a newer
     * Kazhdyy TEST prerelease (`vXTEST`) exists, or `null` on up-to-date, offline, timeout,
     * rate-limit, or parse error.
     */
    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): AppUpdateInfo? = when (val result = checkForUpdateResult(currentVersionName)) {
        is UpdateCheckResult.UpdateAvailable -> result.info
        UpdateCheckResult.UpToDate,
        is UpdateCheckResult.UpToDateTestBuild,
        UpdateCheckResult.Error,
        -> null
    }

    /**
     * Checks GitHub Releases on [Dispatchers.IO] and distinguishes:
     * - prerelease test builds (`v1TEST`, `v2TEST`, …) comparing strictly against `vXTEST`
     *   prereleases (returning [UpdateCheckResult.UpToDateTestBuild] so test builds never falsely
     *   claim to be on the latest public release),
     * - public releases querying `/releases/latest` and comparing numeric semantic segments.
     */
    suspend fun checkForUpdateResult(
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val isTest = isTestBuild(currentVersionName)
            val targetUrl = if (isTest) TEST_RELEASES_URL else LATEST_RELEASE_URL

            connection = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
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
            if (isTest) {
                val releases = parseReleasesJson(body) ?: return@withContext UpdateCheckResult.Error
                return@withContext evaluateTestReleaseUpdate(releases, currentVersionName)
            }

            val latest = parseReleaseJson(body) ?: return@withContext UpdateCheckResult.Error
            if (isNewerVersion(latest.versionName, currentVersionName)) {
                UpdateCheckResult.UpdateAvailable(latest)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (_: Exception) {
            UpdateCheckResult.Error
        } finally {
            connection?.disconnect()
        }
    }

    internal fun evaluateTestReleaseUpdate(
        releases: List<ReleaseEntry>,
        currentVersionName: String,
    ): UpdateCheckResult {
        val currentParts = extractTestVersionParts(currentVersionName) ?: listOf(0)
        val bestTest = releases
            .filter { it.isPrerelease }
            .mapNotNull { release ->
                extractTestVersionParts(release.tagName)?.let { parts -> release to parts }
            }
            .filter { compareVersionParts(it.second, currentParts) > 0 }
            .maxWithOrNull { a, b -> compareVersionParts(a.second, b.second) }

        if (bestTest != null) {
            val (release, parts) = bestTest
            val cleanVersion = "${parts.joinToString(".")}TEST"
            val asset = findTestApkAsset(release.assets)
            val downloadUrl = asset?.takeIf { TEST_APK_REGEX.matches(it.name) }?.browser_download_url
                ?: asset?.browser_download_url
                ?: release.apkDownloadUrl
            return UpdateCheckResult.UpdateAvailable(
                AppUpdateInfo(
                    versionName = cleanVersion,
                    tagName = "v$cleanVersion",
                    releaseNotes = release.notes,
                    htmlUrl = release.htmlUrl,
                    apkDownloadUrl = downloadUrl,
                ),
            )
        }

        val latestPublicTag = releases
            .filter { !it.isPrerelease }
            .firstOrNull { parseNumericVersionParts(it.tagName).isNotEmpty() }
            ?.tagName
            ?.let { "v${normalizeTag(it)}" }
        return UpdateCheckResult.UpToDateTestBuild(
            currentVersionName = normalizeTag(currentVersionName.substringBefore('-').substringBefore('+')),
            latestPublicTag = latestPublicTag,
        )
    }

    /** Strips any number of leading `v`/`V` characters and trims whitespace (prevents `vv3TEST`). */
    fun normalizeTag(raw: String): String = raw.trim().trimStart('v', 'V').trim()

    /** Formats any tag/version consistently with exactly one leading lowercase `v`. */
    fun formatVersionLabel(raw: String): String {
        val clean = normalizeTag(raw)
        return if (clean.isEmpty()) "" else "v$clean"
    }

    internal fun isTestBuild(versionName: String): Boolean =
        extractTestVersionParts(versionName) != null

    internal data class ReleaseEntry(
        val tagName: String,
        val isPrerelease: Boolean,
        val notes: String,
        val htmlUrl: String,
        val apkDownloadUrl: String?,
        val assets: List<AssetEntry>,
    ) {
        internal data class AssetEntry(
            val name: String,
            val browser_download_url: String,
        )
    }

    /**
     * Parses the `/releases?per_page=N` JSON array into [ReleaseEntry] objects.
     */
    internal fun parseReleasesJson(jsonText: String): List<ReleaseEntry>? {
        return try {
            val array = JSONArray(jsonText)
            val result = ArrayList<ReleaseEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val tagName = obj.optString("tag_name", "").trim()
                if (tagName.isEmpty()) continue
                val notes = obj.optString("body", "").trim()
                val htmlUrl = obj.optString("html_url", "").trim()
                val isPrerelease = obj.optBoolean("prerelease", false)

                var preferredUrl: String? = null
                var fallbackApkUrl: String? = null
                val assets = ArrayList<ReleaseEntry.AssetEntry>()
                val rawAssets = obj.optJSONArray("assets")
                if (rawAssets != null) {
                    for (j in 0 until rawAssets.length()) {
                        val asset = rawAssets.optJSONObject(j) ?: continue
                        val name = asset.optString("name", "").trim()
                        val url = asset.optString("browser_download_url", "").trim()
                        if (url.isEmpty()) continue
                        assets.add(ReleaseEntry.AssetEntry(name, url))
                        if (preferredUrl == null && VERSIONED_APK_REGEX.matches(name)) {
                            preferredUrl = url
                        } else if (fallbackApkUrl == null && name.endsWith(".apk", ignoreCase = true)) {
                            fallbackApkUrl = url
                        }
                    }
                }

                result.add(
                    ReleaseEntry(
                        tagName = tagName,
                        isPrerelease = isPrerelease,
                        notes = notes,
                        htmlUrl = htmlUrl,
                        apkDownloadUrl = preferredUrl ?: fallbackApkUrl,
                        assets = assets,
                    )
                )
            }
            result
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses a single release's JSON object into [AppUpdateInfo].
     * Expected fields: tag_name (e.g. "v3"), assets array with .apk entries.
     */
    internal fun parseReleaseJson(jsonText: String): AppUpdateInfo? {
        val obj = JSONObject(jsonText)
        val tagName = obj.optString("tag_name", "").trim()
        if (tagName.isEmpty()) return null
        val assets = obj.optJSONArray("assets") ?: return null
        val result = ArrayList<Pair<String, String>>()
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val name = a.optString("name", "").trim()
            val url = a.optString("browser_download_url", "").trim()
            if (!url.isEmpty()) {
                result.add(Pair(name, url))
            }
        }
        val preferred = result.firstOrNull { VERSIONED_APK_REGEX.matches(it.first) }
            ?: result.firstOrNull { TEST_APK_REGEX.matches(it.first) }
            ?: result.firstOrNull { it.first.contains("kazhdyy-v", ignoreCase = true) && it.first.endsWith(".apk", ignoreCase = true) }
            ?: result.firstOrNull { it.first.endsWith(".apk", ignoreCase = true) }
        val asset = preferred ?: return null
        // Extract version from tag_name like "v3" -> "3", avoiding any duplicate leading "v".
        val versionName = normalizeTag(tagName)
        return AppUpdateInfo(
            versionName = versionName,
            tagName = "v$versionName",
            releaseNotes = obj.optString("body", ""),
            htmlUrl = obj.optString("html_url", ""),
            apkDownloadUrl = asset.second
        )
    }

    /**
     * Finds an asset matching [TEST_APK_REGEX] (`kazhdyy-vXTEST.apk`) within a release's assets,
     * preferring an exact TEST match before falling back to any `.apk`.
     */
    private fun findTestApkAsset(assets: List<ReleaseEntry.AssetEntry>): ReleaseEntry.AssetEntry? {
        return assets.firstOrNull { TEST_APK_REGEX.matches(it.name) }
            ?: assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
    }

    /**
     * Compares numeric semantic versions (`major.minor.patch`) so `2.2.10 > 2.2.3`.
     */
    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = parseNumericVersionParts(latest)
        val currentParts = parseNumericVersionParts(current)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false
        return compareVersionParts(latestParts, currentParts) > 0
    }

    private fun compareVersionParts(a: List<Int>, b: List<Int>): Int {
        val count = maxOf(a.size, b.size, 3)
        for (i in 0 until count) {
            val l = a.getOrElse(i) { 0 }
            val c = b.getOrElse(i) { 0 }
            if (l != c) return l.compareTo(c)
        }
        return 0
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
     * Extracts numeric segments from a Kazhdyy TEST prerelease tag such as
     * `v1TEST` (`[1]`), `v3.5TEST` (`[3, 5]`), or `V10test` (`[10]`).
     */
    internal fun extractTestVersionParts(version: String): List<Int>? {
        val cleaned = normalizeTag(version.substringBefore('-').substringBefore('+'))
        val m = TEST_TAG_REGEX.matchEntire("v$cleaned") ?: return null
        val parts = m.groupValues[1].split('.').mapNotNull { it.toIntOrNull() }
        return parts.takeIf { it.isNotEmpty() }
    }

    /**
     * Extracts the primary numeric TEST version from a tag like `v1TEST` / `V10test` / `1TEST`,
     * or returns null if it isn't a Kazhdyy TEST prerelease tag.
     */
    internal fun extractTestNumber(version: String): Int? =
        extractTestVersionParts(version)?.firstOrNull()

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
     * Finds the newest valid cached `kazhdyy-vXTEST.apk` (or `kazhdyy-vX.YTEST.apk`) file
     * newer than [currentVersionName]. Used by the About dialog to show "Ready to restart (vX.YTEST)".
     */
    fun findCachedNewerTestApk(
        context: Context,
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): Pair<String, File>? {
        val dir = updatesDir(context)
        if (!dir.exists()) return null
        val currentParts = extractTestVersionParts(currentVersionName) ?: listOf(0)
        var best: Pair<List<Int>, File>? = null
        dir.listFiles()?.forEach { file ->
            if (!TEST_APK_REGEX.matches(file.name)) return@forEach
            val verStr = file.name.removePrefix("kazhdyy-v").removeSuffix(".apk")
            val parts = extractTestVersionParts(verStr) ?: return@forEach
            if (compareVersionParts(parts, currentParts) <= 0) return@forEach
            val cleanVer = "${parts.joinToString(".")}TEST"
            val validFile = getCachedUpdateApk(context, cleanVer) ?: return@forEach
            if (best == null || compareVersionParts(parts, best!!.first) > 0) {
                best = parts to validFile
            }
        }
        return best?.let { "${it.first.joinToString(".")}TEST" to it.second }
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
