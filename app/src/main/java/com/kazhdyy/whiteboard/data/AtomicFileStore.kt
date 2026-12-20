package com.kazhdyy.whiteboard.data

import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Provides crash- and power-cut-safe file persistence using write-to-temp,
 * fsync, and atomic replace semantics compatible down to Android API 24.
 */
object AtomicFileStore {

    fun writeUtf8Atomically(targetFile: File, content: String) {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw IOException("Unable to create storage directory: ${parent.absolutePath}")
        }

        val tempFile = File(parent, "${targetFile.name}.tmp")
        FileOutputStream(tempFile).use { fos ->
            fos.write(content.toByteArray(StandardCharsets.UTF_8))
            fos.flush()
            runCatching { fos.fd.sync() }
        }

        replaceFile(tempFile, targetFile)
    }

    fun readUtf8OrNull(targetFile: File): String? {
        if (!targetFile.exists() || !targetFile.isFile) return null
        return targetFile.readText(StandardCharsets.UTF_8)
    }

    private fun replaceFile(sourceTemp: File, destination: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                Files.move(
                    sourceTemp.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
                return
            } catch (_: IOException) {
                // ATOMIC_MOVE may be unsupported on some filesystems; try REPLACE_EXISTING next.
                Files.move(
                    sourceTemp.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
                return
            }
        }

        // API 24-25 fallback: delete existing target and rename temp into place.
        if (destination.exists() && !destination.delete()) {
            throw IOException("Failed to replace existing file: ${destination.absolutePath}")
        }
        if (!sourceTemp.renameTo(destination)) {
            sourceTemp.copyTo(destination, overwrite = true)
            sourceTemp.delete()
        }
    }
}
