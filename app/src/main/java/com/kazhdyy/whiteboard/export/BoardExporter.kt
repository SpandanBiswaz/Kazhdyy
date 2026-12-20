package com.kazhdyy.whiteboard.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.kazhdyy.whiteboard.model.BackgroundTemplate
import com.kazhdyy.whiteboard.model.BoardDocument
import com.kazhdyy.whiteboard.model.BoardPage
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object BoardExporter {

    private const val EXPORT_W = 1280
    private const val EXPORT_H = 720

    suspend fun exportPageAsPng(
        context: Context,
        document: BoardDocument,
        pageIndex: Int,
        sourceCanvasW: Int,
        sourceCanvasH: Int,
    ): File = withContext(Dispatchers.IO) {
        val page = document.pages.getOrElse(pageIndex) { document.pages.first() }
        val bmp = renderPageToBitmap(document, page, sourceCanvasW, sourceCanvasH)

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeTitle = document.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Board" }
        val outFile = File(exportsDir, "${safeTitle}_p${pageIndex + 1}.png")

        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            fos.flush()
        }

        // Also save to device Pictures/Kazhdyy on Android 10+ so it appears in Gallery cleanly
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, outFile.name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Kazhdyy")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                }
            }
        }
        bmp.recycle()
        outFile
    }

    suspend fun exportAllPagesAsPdf(
        context: Context,
        document: BoardDocument,
        sourceCanvasW: Int,
        sourceCanvasH: Int,
    ): File = withContext(Dispatchers.IO) {
        val pdfDoc = PdfDocument()
        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeTitle = document.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Board" }
        val outFile = File(exportsDir, "${safeTitle}.pdf")

        try {
            document.pages.forEachIndexed { idx, page ->
                val pageInfo = PdfDocument.PageInfo.Builder(EXPORT_W, EXPORT_H, idx + 1).create()
                val pdfPage = pdfDoc.startPage(pageInfo)
                val bmp = renderPageToBitmap(document, page, sourceCanvasW, sourceCanvasH)
                pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                bmp.recycle()
                pdfDoc.finishPage(pdfPage)
            }

            FileOutputStream(outFile).use { fos ->
                pdfDoc.writeTo(fos)
                fos.flush()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, outFile.name)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Kazhdyy")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            outFile.inputStream().use { input -> input.copyTo(out) }
                        }
                    }
                }
            }
        } finally {
            pdfDoc.close()
        }
        outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }

    private fun renderPageToBitmap(
        document: BoardDocument,
        page: BoardPage,
        sourceCanvasW: Int,
        sourceCanvasH: Int,
    ): Bitmap {
        val outBmp = Bitmap.createBitmap(EXPORT_W, EXPORT_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        val bgInt = document.backgroundColorArgb.toInt()
        canvas.drawColor(bgInt)

        // Background image
        document.backgroundImagePath?.let { path ->
            if (File(path).exists()) {
                runCatching { BitmapFactory.decodeFile(path) }.getOrNull()?.let { img ->
                    canvas.drawBitmap(img, null, RectF(0f, 0f, EXPORT_W.toFloat(), EXPORT_H.toFloat()), null)
                    img.recycle()
                }
            }
        }

        // Template lines
        drawTemplate(canvas, bgInt, document.backgroundTemplate)

        // Image snips
        for (snip in page.imageSnips) {
            if (File(snip.imagePath).exists()) {
                runCatching { BitmapFactory.decodeFile(snip.imagePath) }.getOrNull()?.let { img ->
                    val w = EXPORT_W * snip.widthFraction
                    val aspect = img.height.toFloat() / img.width.coerceAtLeast(1).toFloat()
                    val h = w * aspect
                    val l = EXPORT_W * snip.xFraction
                    val t = EXPORT_H * snip.yFraction
                    canvas.drawBitmap(img, null, RectF(l, t, l + w, t + h), null)
                    img.recycle()
                }
            }
        }

        // Ink layer scaled from source canvas coordinates into 1280x720
        val inkBmp = Bitmap.createBitmap(EXPORT_W, EXPORT_H, Bitmap.Config.ARGB_8888)
        val inkCanvas = Canvas(inkBmp)
        val sx = EXPORT_W.toFloat() / sourceCanvasW.coerceAtLeast(1).toFloat()
        val sy = EXPORT_H.toFloat() / sourceCanvasH.coerceAtLeast(1).toFloat()
        inkCanvas.save()
        inkCanvas.scale(sx, sy)
        drawStrokes(inkCanvas, page.strokes)
        if (page.secondaryStrokes.isNotEmpty()) {
            inkCanvas.save()
            inkCanvas.translate(sourceCanvasW * 0.5f, 0f)
            drawStrokes(inkCanvas, page.secondaryStrokes)
            inkCanvas.restore()
        }
        inkCanvas.restore()
        canvas.drawBitmap(inkBmp, 0f, 0f, null)
        inkBmp.recycle()

        // Text items
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isSubpixelText = true
        }
        for (item in page.textItems) {
            textPaint.color = item.colorArgb.toInt()
            textPaint.textSize = item.fontSizeSp * 1.6f
            canvas.drawText(item.text, EXPORT_W * item.xFraction, EXPORT_H * item.yFraction + textPaint.textSize, textPaint)
        }

        return outBmp
    }

    private fun drawTemplate(canvas: Canvas, bgInt: Int, template: BackgroundTemplate) {
        if (template == BackgroundTemplate.NONE) return
        val lum = (Color.red(bgInt) * 299 + Color.green(bgInt) * 587 + Color.blue(bgInt) * 114) / 1000
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (lum < 128) Color.WHITE else Color.rgb(18, 18, 18)
            alpha = 32
            strokeWidth = 1.5f
        }
        when (template) {
            BackgroundTemplate.RULED -> {
                var y = 48f
                while (y < EXPORT_H) {
                    canvas.drawLine(0f, y, EXPORT_W.toFloat(), y, paint)
                    y += 48f
                }
            }
            BackgroundTemplate.GRAPH -> {
                var x = 40f
                while (x < EXPORT_W) {
                    canvas.drawLine(x, 0f, x, EXPORT_H.toFloat(), paint)
                    x += 40f
                }
                var y = 40f
                while (y < EXPORT_H) {
                    canvas.drawLine(0f, y, EXPORT_W.toFloat(), y, paint)
                    y += 40f
                }
            }
            BackgroundTemplate.DOTS -> {
                var y = 20f
                while (y < EXPORT_H) {
                    var x = 20f
                    while (x < EXPORT_W) {
                        canvas.drawCircle(x, y, 2f, paint)
                        x += 36f
                    }
                    y += 36f
                }
            }
            BackgroundTemplate.NONE -> Unit
        }
    }

    private fun drawStrokes(canvas: Canvas, strokes: List<StrokeData>) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val path = Path()
        for (s in strokes) {
            if (s.points.isEmpty()) continue
            if (s.isEraser) {
                clearPaint.strokeWidth = s.strokeWidth
                buildPath(s.points, path)
                canvas.drawPath(path, clearPaint)
            } else {
                paint.color = s.colorArgb.toInt()
                paint.strokeWidth = s.strokeWidth
                paint.alpha = when (s.toolKind) {
                    StrokeToolKind.HIGHLIGHTER -> 92
                    StrokeToolKind.PEN_MARKER -> 238
                    else -> 255
                }
                paint.strokeJoin = if (s.toolKind == StrokeToolKind.PEN_GEOMETRIC) {
                    Paint.Join.MITER
                } else {
                    Paint.Join.ROUND
                }
                if (s.points.size == 1) {
                    canvas.drawPoint(s.points[0].x, s.points[0].y, paint)
                } else {
                    if (s.toolKind == StrokeToolKind.PEN_GEOMETRIC) {
                        buildSharpPath(s.points, path)
                    } else {
                        buildPath(s.points, path)
                    }
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    private fun buildSharpPath(pts: List<StrokePoint>, path: Path) {
        path.reset()
        path.moveTo(pts[0].x, pts[0].y)
        val closed = pts.size >= 4 &&
            kotlin.math.abs(pts.first().x - pts.last().x) < 0.5f &&
            kotlin.math.abs(pts.first().y - pts.last().y) < 0.5f
        val limit = if (closed) pts.size - 1 else pts.size
        for (i in 1 until limit) {
            path.lineTo(pts[i].x, pts[i].y)
        }
        if (closed) {
            path.close()
        }
    }

    private fun buildPath(pts: List<StrokePoint>, path: Path) {
        path.reset()
        path.moveTo(pts[0].x, pts[0].y)
        var px = pts[0].x
        var py = pts[0].y
        for (i in 1 until pts.size) {
            val cx = pts[i].x
            val cy = pts[i].y
            path.quadTo(px, py, (px + cx) * 0.5f, (py + cy) * 0.5f)
            px = cx
            py = cy
        }
        path.lineTo(px, py)
    }
}
