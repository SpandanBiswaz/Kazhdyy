package com.kazhdyy.whiteboard.pdf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.kazhdyy.whiteboard.data.AtomicFileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class RecentLocalPdf(
    val id: String,
    val displayName: String,
    val sourceUriOrPath: String,
    val addedAtMillis: Long,
)

class PdfLibraryManager(private val context: Context) {

    private val ncertCacheDir = File(context.filesDir, "ncert_cache").apply { mkdirs() }
    private val localCopyDir = File(context.filesDir, "local_pdfs").apply { mkdirs() }
    private val recentIndexFile = File(context.filesDir, "kazhdyy_pdfs/recent_pdfs.json")

    fun ncertFileFor(code: String): File = File(ncertCacheDir, "$code.pdf")

    fun isNcertCached(code: String): Boolean {
        val f = ncertFileFor(code)
        return f.exists() && f.length() > 1024L
    }

    suspend fun downloadNcertChapter(
        chapter: NcertChapter,
        onProgress: (Float) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        val target = ncertFileFor(chapter.code)
        if (target.exists() && target.length() > 1024L) {
            onProgress(1f)
            return@withContext target
        }

        val temp = File(ncertCacheDir, "${chapter.code}.pdf.tmp")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(chapter.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "KazhdyyWhiteboard/1.0 (Android)")
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("NCERT server returned HTTP $status")
            }
            val contentLength = connection.contentLengthLong.coerceAtLeast(0L)
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                val firstRead = input.read(buffer)
                if (firstRead <= 0) {
                    throw IOException("Empty response from NCERT server")
                }
                val header = String(buffer, 0, minOf(firstRead, 8), Charsets.US_ASCII)
                if (!header.startsWith("%PDF")) {
                    throw IOException("Downloaded file is not a valid PDF (check internet/portal)")
                }

                FileOutputStream(temp).use { fos ->
                    fos.write(buffer, 0, firstRead)
                    var totalBytes = firstRead.toLong()
                    if (contentLength > 0L) {
                        onProgress((totalBytes.toFloat() / contentLength).coerceIn(0f, 0.99f))
                    }
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        fos.write(buffer, 0, read)
                        totalBytes += read
                        if (contentLength > 0L) {
                            onProgress((totalBytes.toFloat() / contentLength).coerceIn(0f, 0.99f))
                        }
                    }
                    fos.flush()
                    runCatching { fos.fd.sync() }
                }
            }

            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            onProgress(1f)
            target
        } catch (e: Exception) {
            temp.delete()
            throw e
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun importLocalDocument(uri: Uri): RecentLocalPdf = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri) ?: "Document.pdf"
        var resolvedSource = uri.toString()

        // Try persistable read permission first; fallback to private copy so reboots never break access
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            true
        }.getOrDefault(false)

        if (!persisted) {
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(localCopyDir, "${UUID.randomUUID().toString().take(8)}_$safeName")
            val temp = File(localCopyDir, "${dest.name}.tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { fos ->
                    input.copyTo(fos)
                    fos.flush()
                }
            } ?: throw IOException("Unable to read selected PDF")
            if (!temp.renameTo(dest)) {
                temp.copyTo(dest, overwrite = true)
                temp.delete()
            }
            resolvedSource = dest.absolutePath
        }

        val entry = RecentLocalPdf(
            id = UUID.randomUUID().toString(),
            displayName = displayName,
            sourceUriOrPath = resolvedSource,
            addedAtMillis = System.currentTimeMillis(),
        )
        saveRecentEntry(entry)
        entry
    }

    suspend fun listRecentLocalPdfs(): List<RecentLocalPdf> = withContext(Dispatchers.IO) {
        val raw = AtomicFileStore.readUtf8OrNull(recentIndexFile) ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<RecentLocalPdf>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val source = obj.optString("sourceUriOrPath")
                if (source.isBlank()) continue
                // Skip private file entries if deleted
                if (!source.startsWith("content://") && !File(source).exists()) continue
                list.add(
                    RecentLocalPdf(
                        id = obj.optString("id"),
                        displayName = obj.optString("displayName", "Document.pdf"),
                        sourceUriOrPath = source,
                        addedAtMillis = obj.optLong("addedAtMillis", 0L),
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun saveRecentEntry(entry: RecentLocalPdf) {
        val existing = runCatching {
            val raw = AtomicFileStore.readUtf8OrNull(recentIndexFile) ?: return@runCatching emptyList()
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.getJSONObject(i) }
        }.getOrDefault(emptyList())

        val updated = JSONArray()
        updated.put(
            JSONObject().apply {
                put("id", entry.id)
                put("displayName", entry.displayName)
                put("sourceUriOrPath", entry.sourceUriOrPath)
                put("addedAtMillis", entry.addedAtMillis)
            }
        )
        var count = 1
        for (obj in existing) {
            if (count >= 12) break
            if (obj.optString("sourceUriOrPath") != entry.sourceUriOrPath) {
                updated.put(obj)
                count++
            }
        }
        AtomicFileStore.writeUtf8Atomically(recentIndexFile, updated.toString())
    }

    private fun queryDisplayName(uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
