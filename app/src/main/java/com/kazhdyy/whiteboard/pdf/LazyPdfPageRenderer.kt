package com.kazhdyy.whiteboard.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Lazy single-page PdfRenderer cache built for low-RAM devices (< 100 MB budget).
 *
 * - Only the currently visible PDF page is kept rendered; native
 *   [PdfRenderer.Page] handles are closed immediately after rendering.
 * - Renders at [Bitmap.Config.ARGB_8888] (PdfRenderer rejects RGB_565 and
 *   throws IllegalArgumentException) but caps the bitmap to window/screen
 *   size so peak RAM stays bounded (~1080 x 1440 x 4B ≈ 6.2 MB per page).
 * - Safe deferred recycling: a bitmap is only recycled after it has aged out
 *   of the [PENDING_RECYCLE_CAP] most-recent pending slots, so a bitmap
 *   currently bound to a Compose Image / ImageView is never recycled
 *   mid-draw ("Canvas: trying to use a recycled bitmap" guard).
 * - All native PdfRenderer / Page access is synchronized + try/catch-guarded
 *   so two calls can never touch the PdfRenderer or a closed Page at the
 *   same time (IllegalStateException guard).
 */
class LazyPdfPageRenderer(private val context: Context) {

    private val mutex = Mutex()
    private val renderLock = Any()

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var activeSource: String? = null
    private var activePageIndex: Int = -1
    private var activeBitmap: Bitmap? = null

    /**
     * Bitmaps no longer referenced by the UI, waiting for a safe recycle.
     * The oldest entries are recycled (on Dispatchers.IO only) once the
     * queue grows past [PENDING_RECYCLE_CAP], guaranteeing the two most
     * recent ones — which may still be on screen or mid-draw — are never
     * recycled while a Compose Image / ImageView references them.
     */
    private val pendingRecycle = ArrayDeque<Bitmap>()
    private val pendingLock = Any()

    /**
     * Opens (or reuses) the PDF at [sourceUriOrPath] and returns the page count.
     *
     * @throws IOException with a clean user-facing message when the file is
     * missing, empty, or corrupted/invalid — callers should catch this and
     * display the message instead of crashing.
     */
    suspend fun open(sourceUriOrPath: String): Int = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (activeSource == sourceUriOrPath && pdfRenderer != null) {
                return@withLock pdfRenderer!!.pageCount
            }
            // Switching sources: defer-recycle the old active bitmap (the old
            // page may still be on screen for one final frame).
            closeLocked(forceRecycle = false)

            val pfd: ParcelFileDescriptor = try {
                if (sourceUriOrPath.startsWith("content://")) {
                    context.contentResolver.openFileDescriptor(Uri.parse(sourceUriOrPath), "r")
                        ?: throw IOException("Unable to open PDF descriptor")
                } else {
                    val file = File(sourceUriOrPath)
                    when {
                        !file.exists() -> throw IOException("PDF file no longer exists on device")
                        file.length() == 0L -> throw IOException("PDF file is empty")
                        else -> ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
                }
            } catch (e: IOException) {
                throw e
            } catch (e: Exception) {
                throw IOException("Unable to open PDF: ${e.message}", e)
            }

            val renderer = try {
                synchronized(renderLock) {
                    PdfRenderer(pfd)
                }
            } catch (e: Exception) {
                runCatching { pfd.close() }
                throw IOException("Unsupported or corrupted PDF file", e)
            }

            fileDescriptor = pfd
            pdfRenderer = renderer
            activeSource = sourceUriOrPath
            synchronized(renderLock) {
                runCatching { renderer.pageCount }.getOrElse {
                    runCatching { renderer.close() }
                    pdfRenderer = null
                    fileDescriptor?.let { runCatching { it.close() } }
                    fileDescriptor = null
                    throw IOException("Corrupted PDF: unable to read page count")
                }
            }
        }
    }

    /**
     * Renders a single PDF page into a fresh [Bitmap.Config.ARGB_8888] bitmap
     * capped to [MAX_RENDER_WIDTH_PX] x [MAX_RENDER_HEIGHT_PX].
     *
     * The previous active bitmap is queued for safe deferred recycling and is
     * NEVER force-recycled here while the UI may still be drawing it.
     *
     * @return the rendered bitmap, or null if the renderer is closed, the
     * page index is invalid, or a native render failure occurred.
     */
    suspend fun renderPage(
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val renderer = pdfRenderer ?: return@withLock null
            val pageCount = try {
                synchronized(renderLock) { renderer.pageCount }
            } catch (e: Exception) {
                // Renderer closed or Page handle stale — clean up, don't crash.
                closeLocked(forceRecycle = false)
                return@withLock null
            }
            if (pageCount <= 0) return@withLock null

            val safePage = pageIndex.coerceIn(0, pageCount - 1)
            // Cap to the actual floating-window / screen size, never above it.
            val clampedWidth =
                targetWidthPx.coerceIn(MIN_RENDER_WIDTH_PX, MAX_RENDER_WIDTH_PX)

            if (activePageIndex == safePage &&
                activeBitmap != null &&
                !activeBitmap!!.isRecycled &&
                kotlin.math.abs(activeBitmap!!.width - clampedWidth) <= 80
            ) {
                return@withLock activeBitmap
            }

            // Defer-recycle the old active bitmap; the UI stops referencing
            // it on the next composition after this returns.
            val oldBmp = activeBitmap
            activeBitmap = null
            if (oldBmp != null && !oldBmp.isRecycled) {
                enqueueRecycle(oldBmp)
            }

            val newBitmap = synchronized(renderLock) {
                try {
                    val page = renderer.openPage(safePage)
                    try {
                        val aspect =
                            page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val outW = clampedWidth
                        val outH = (outW * aspect).toInt()
                            .coerceIn(MIN_RENDER_HEIGHT_PX, MAX_RENDER_HEIGHT_PX)
                        Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).apply {
                            eraseColor(Color.WHITE)
                            try {
                                page.render(
                                    this,
                                    null,
                                    null,
                                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                                )
                            } catch (e: Exception) {
                                if (!isRecycled) recycle()
                                throw IOException("Failed to render PDF page ${safePage + 1}", e)
                            }
                        }
                    } finally {
                        runCatching { page.close() }
                    }
                } catch (e: IllegalStateException) {
                    // Native Page / renderer handle was closed mid-call.
                    // Recover gracefully; the next call reopens lazily.
                    null
                }
            } ?: return@withLock null

            activeBitmap = newBitmap
            activePageIndex = safePage
            // Safe point: recycle aged-out pending bitmaps (IO thread only).
            trimPendingRecycle()
            newBitmap
        }
    }

    /**
     * Closes the renderer, descriptor, and recycles every retained bitmap.
     * Only call this when the UI has fully dropped its references
     * (window closed / renderer disposed) — the old page can no longer be
     * drawn.
     */
    suspend fun close() = withContext(Dispatchers.IO) {
        mutex.withLock {
            closeLocked(forceRecycle = true)
        }
    }

    private fun closeLocked(forceRecycle: Boolean) {
        activePageIndex = -1
        activeSource = null
        val active = activeBitmap
        activeBitmap = null
        if (active != null) {
            if (forceRecycle && !active.isRecycled) {
                active.recycle()
            } else {
                enqueueRecycle(active)
            }
        }
        if (forceRecycle) {
            synchronized(pendingLock) {
                while (pendingRecycle.isNotEmpty()) {
                    pendingRecycle.removeFirst().recycle()
                }
            }
        }
        runCatching {
            synchronized(renderLock) { pdfRenderer?.close() }
        }
        pdfRenderer = null
        runCatching { fileDescriptor?.close() }
        fileDescriptor = null
    }

    private fun enqueueRecycle(bmp: Bitmap) {
        if (bmp.isRecycled) return
        synchronized(pendingLock) {
            pendingRecycle.addLast(bmp)
        }
    }

    /**
     * Recycles the oldest pending bitmaps once the queue exceeds
     * [PENDING_RECYCLE_CAP]. The two most-recent entries (up to one more
     * page-flip behind the live UI bitmap) are never touched, so a bitmap
     * bound to a Compose Image / ImageView mid-draw cannot be recycled.
     *
     * Must only be called from Dispatchers.IO.
     */
    private fun trimPendingRecycle() {
        synchronized(pendingLock) {
            while (pendingRecycle.size > PENDING_RECYCLE_CAP) {
                pendingRecycle.removeFirst().recycle()
            }
        }
    }

    companion object {
        private const val MAX_RENDER_WIDTH_PX = 1080
        private const val MAX_RENDER_HEIGHT_PX = 1440
        private const val MIN_RENDER_WIDTH_PX = 420
        private const val MIN_RENDER_HEIGHT_PX = 320
        private const val PENDING_RECYCLE_CAP = 2
    }
}
