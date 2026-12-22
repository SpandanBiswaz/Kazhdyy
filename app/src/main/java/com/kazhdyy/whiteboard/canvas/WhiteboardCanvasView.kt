package com.kazhdyy.whiteboard.canvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.SparseArray
import android.view.MotionEvent
import android.view.View
import com.kazhdyy.whiteboard.R
import com.kazhdyy.whiteboard.model.BackgroundTemplate
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_BACKGROUND_ARGB
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class SnapEdge(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
)

/**
 * Low-latency two-layer drawing View built for low-end smartboards and Android 7+ devices:
 * - Static Layer: cached transparent ink Bitmap holding committed strokes
 * - Active Layer: live quadratic Bezier smoothed strokes with MotionEvent historical points
 * - Background Templates (Ruled, Grid, Dots) & custom image background
 * - Simultaneous multi-touch via pointerId tracking
 * - Temporary Palm-to-Erase without switching active tool mode
 * - QuickShape (draw & hold), Scratch-Out to Erase, Lasso Select, and Ruler/Set-Square edge snap
 * - Vanishing Laser Pointer trail (not persisted, not in Undo stack)
 * - Instant 2-finger Undo / 3-finger Redo gestures firing on ACTION_POINTER_UP
 */
class WhiteboardCanvasView(context: Context) : View(context) {

    private var controller: BoardPaneController? = null

    private var backgroundArgb: Int = DEFAULT_BOARD_BACKGROUND_ARGB.toInt()
    private var backgroundTemplate: BackgroundTemplate = BackgroundTemplate.NONE
    private var backgroundImagePath: String? = null
    private var backgroundImageBitmap: Bitmap? = null

    private var palmSensitivity: PalmEraseSensitivity = PalmEraseSensitivity.MEDIUM
    private var gesturesEnabled: Boolean = true
    private var twoFingerZoomEnabled: Boolean = true
    private var multiWriteEnabled: Boolean = true
    private var quickShapeEnabled: Boolean = true
    private var scratchOutEnabled: Boolean = true
    private var snapEdges: List<SnapEdge> = emptyList()
    private var watermarkTopOffsetPx: Float = 16f * resources.displayMetrics.density

    private var zoomScale: Float = 1f
    private var panOffsetX: Float = 0f
    private var panOffsetY: Float = 0f

    // 2-finger pinch-zoom & pan tracking
    private var pinchActive = false
    private var pinchMoved = false
    private var pinchStartSpan = 1f
    private var pinchLastSpan = 1f
    private var pinchLastMidX = 0f
    private var pinchLastMidY = 0f
    private var pinchStartMidX = 0f
    private var pinchStartMidY = 0f

    var onStrokeCommitted: (() -> Unit)? = null
    var onGestureFeedback: ((GestureFeedback) -> Unit)? = null
    var onPaneInteracted: (() -> Unit)? = null
    var onInkStrokeAdded: ((strokeId: String) -> Unit)? = null
    var onViewportChanged: ((zoom: Float, panX: Float, panY: Float) -> Unit)? = null
    var onSelectionRect: ((left: Float, top: Float, right: Float, bottom: Float) -> Unit)? = null
    var onSelectionPolygon: ((polygon: List<StrokePoint>) -> Unit)? = null
    var onSelectionCleared: (() -> Unit)? = null

    enum class GestureFeedback {
        UNDO,
        REDO,
        UNDO_EMPTY,
        REDO_EMPTY,
        SHAPE_SNAPPED,
        SCRATCH_ERASED,
    }

    private val density = resources.displayMetrics.density
    private val mainHandler = Handler(Looper.getMainLooper())

    // Static layer: offscreen ink bitmap (transparent background so bg/templates/watermark show cleanly)
    private var staticInkBitmap: Bitmap? = null
    private var staticInkCanvas: Canvas? = null
    private var bitmapScale: Float = 1f

    // Faint top-center outlined grey-line K watermark bitmap (no glow)
    private val watermarkSource: Bitmap? = runCatching {
        BitmapFactory.decodeResource(resources, R.drawable.ic_watermark)
    }.getOrNull()
    private val palmIconBitmap: Bitmap? = runCatching {
        BitmapFactory.decodeResource(resources, R.drawable.ic_eraser_palm)
    }.getOrNull()
    private val palmIconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val palmIconDstRect = RectF()
    private val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val watermarkDstRect = RectF()
    private val bgImageRect = RectF()

    // Template & lasso paints
    private val templatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val lassoPathPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.rgb(96, 165, 250)
        pathEffect = DashPathEffect(floatArrayOf(10f * density, 7f * density), 0f)
    }
    private val selectionBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        color = Color.rgb(59, 130, 246)
        pathEffect = DashPathEffect(floatArrayOf(8f * density, 5f * density), 0f)
    }
    private val marqueeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(30, 59, 130, 246)
    }
    private val selectionHandlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(59, 130, 246)
    }
    private val selectionHandleCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    // Reusable stroke paints
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val laserHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val laserCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val palmOverlayFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(46, 248, 250, 252)
    }
    private val palmOverlayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.argb(190, 56, 189, 248)
    }
    private val reusablePath = Path()

    private enum class SessionMode {
        INK,
        SHAPE_DRAW,
        PIXEL_ERASE,
        STROKE_ERASE,
        PALM_ERASE,
        LASER,
        LASSO_DRAW,
        SELECT_BOX,
        LASSO_MOVE,
        LASSO_RESIZE,
        BOARD_PAN,
    }

    private class ActiveSession(
        val id: String,
        var mode: SessionMode,
        val toolKind: StrokeToolKind,
        val colorArgb: Long,
        var strokeWidthPx: Float,
        val downTimeMs: Long,
        val startX: Float,
        val startY: Float,
        var lastX: Float,
        var lastY: Float,
        var lastTimeMs: Long,
        var palmRadiusPx: Float = 48f,
        var snappedEdge: SnapEdge? = null,
        var shapeSnapped: Boolean = false,
        var lassoPivotX: Float = 0f,
        var lassoPivotY: Float = 0f,
        var lassoLastDist: Float = 1f,
        val points: MutableList<StrokePoint> = mutableListOf(),
        val path: Path = Path(),
    )

    private val activeSessions = SparseArray<ActiveSession>()

    // QuickShape draw-and-hold runnable
    private var quickShapeRunnable: Runnable? = null

    // Vanishing laser pointer trails
    private data class LaserNode(
        val x: Float,
        val y: Float,
        val createdAtMs: Long,
        val colorArgb: Long,
    )

    private val laserTrails = mutableListOf<MutableList<LaserNode>>()
    private val activeLaserTrailsByPointer = SparseArray<MutableList<LaserNode>>()

    // Instant 2-finger Undo / 3-finger Redo detector
    private var gestureActive = false
    private var gestureDownAtMs = 0L
    private var maxPointerCountThisGesture = 0
    private var gestureDisqualified = false
    private var gestureFired = false
    private val gestureDownX = SparseArray<Float>()
    private val gestureDownY = SparseArray<Float>()

    private val bitmapRebuildCallback: () -> Unit = {
        rebuildStaticBitmap()
        invalidate()
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        updateThemeTints()
    }

    fun bindController(newController: BoardPaneController) {
        if (controller === newController) return
        controller?.onNeedsFullBitmapRebuild = null
        controller = newController
        newController.onNeedsFullBitmapRebuild = bitmapRebuildCallback
        activeSessions.clear()
        rebuildStaticBitmap()
        invalidate()
    }

    fun setBoardBackgroundColor(argb: Long) {
        val next = argb.toInt()
        if (backgroundArgb != next) {
            backgroundArgb = next
            updateThemeTints()
            invalidate()
        }
    }

    fun setBackgroundTemplate(template: BackgroundTemplate) {
        if (backgroundTemplate != template) {
            backgroundTemplate = template
            invalidate()
        }
    }

    fun setBackgroundImagePath(path: String?) {
        if (backgroundImagePath == path) return
        backgroundImagePath = path
        backgroundImageBitmap = null
        if (!path.isNullOrBlank() && File(path).exists()) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 1 }
            backgroundImageBitmap = runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull()
        }
        invalidate()
    }

    fun setPalmSensitivity(sensitivity: PalmEraseSensitivity) {
        palmSensitivity = sensitivity
    }

    fun setGesturesEnabled(enabled: Boolean) {
        gesturesEnabled = enabled
    }

    fun setTwoFingerZoomEnabled(enabled: Boolean) {
        twoFingerZoomEnabled = enabled
    }

    fun setMultiWriteEnabled(enabled: Boolean) {
        multiWriteEnabled = enabled
    }

    fun setQuickShapeEnabled(enabled: Boolean) {
        quickShapeEnabled = enabled
    }

    fun setScratchOutEnabled(enabled: Boolean) {
        scratchOutEnabled = enabled
    }

    fun setSnapEdges(edges: List<SnapEdge>) {
        snapEdges = edges
    }

    fun setWatermarkTopOffsetDp(dp: Float) {
        val next = dp * density
        if (abs(watermarkTopOffsetPx - next) > 0.5f) {
            watermarkTopOffsetPx = next
            invalidate()
        }
    }

    fun setViewportTransform(zoom: Float, panX: Float, panY: Float) {
        val clampedZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (abs(zoomScale - clampedZoom) > 0.001f ||
            abs(panOffsetX - panX) > 0.5f ||
            abs(panOffsetY - panY) > 0.5f
        ) {
            zoomScale = clampedZoom
            panOffsetX = panX
            panOffsetY = panY
            invalidate()
        }
    }

    private fun screenToWorldX(sx: Float): Float = (sx - panOffsetX) / zoomScale.coerceAtLeast(0.25f)
    private fun screenToWorldY(sy: Float): Float = (sy - panOffsetY) / zoomScale.coerceAtLeast(0.25f)

    fun refreshFromController() {
        rebuildStaticBitmap()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        allocateStaticBitmap(w, h)
        rebuildStaticBitmap()
    }

    override fun onDetachedFromWindow() {
        cancelQuickShapeTimer()
        controller?.onNeedsFullBitmapRebuild = null
        releaseStaticBitmap()
        super.onDetachedFromWindow()
    }

    private fun allocateStaticBitmap(w: Int, h: Int) {
        // Commit strokes at full screen resolution (1:1) so they stay crisp on smartboards
        // after lift-off. Only downscale as a last-resort OOM fallback.
        val bw = w.coerceAtLeast(1)
        val bh = h.coerceAtLeast(1)
        if (staticInkBitmap?.width == bw && staticInkBitmap?.height == bh) return

        releaseStaticBitmap()
        bitmapScale = 1f
        val bmp = try {
            Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        } catch (_: OutOfMemoryError) {
            bitmapScale = 0.5f
            val fbW = (w * 0.5f).toInt().coerceAtLeast(1)
            val fbH = (h * 0.5f).toInt().coerceAtLeast(1)
            runCatching { Bitmap.createBitmap(fbW, fbH, Bitmap.Config.ARGB_8888) }.getOrNull()
        }
        if (bmp != null) {
            staticInkBitmap = bmp
            staticInkCanvas = Canvas(bmp).apply {
                scale(bitmapScale, bitmapScale)
            }
        }
    }

    private fun releaseStaticBitmap() {
        staticInkCanvas = null
        staticInkBitmap = null
    }

    private fun updateThemeTints() {
        val r = Color.red(backgroundArgb)
        val g = Color.green(backgroundArgb)
        val b = Color.blue(backgroundArgb)
        val luminance = (r * 299 + g * 587 + b * 114) / 1000
        val contrastColor = if (luminance < 128) Color.WHITE else Color.rgb(18, 18, 18)
        val watermarkTint = if (luminance < 128) Color.rgb(185, 192, 204) else Color.rgb(90, 96, 108)
        watermarkPaint.colorFilter = PorterDuffColorFilter(watermarkTint, PorterDuff.Mode.SRC_IN)
        watermarkPaint.alpha = 32
        templatePaint.color = contrastColor
        templatePaint.alpha = if (luminance < 128) 26 else 32
    }

    private fun rebuildStaticBitmap() {
        val canvas = staticInkCanvas ?: return
        val bmp = staticInkBitmap ?: return
        bmp.eraseColor(Color.TRANSPARENT)
        val strokes = controller?.strokes ?: return
        for (stroke in strokes) {
            drawStrokeToCanvas(canvas, stroke)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 1. Solid board background
        canvas.drawColor(backgroundArgb)

        // 2. Optional custom background image
        backgroundImageBitmap?.let { img ->
            if (!img.isRecycled && width > 0 && height > 0) {
                bgImageRect.set(0f, 0f, width.toFloat(), height.toFloat())
                canvas.drawBitmap(img, null, bgImageRect, null)
            }
        }

        // 3. Optional Background Template (Ruled / Grid / Dots)
        drawBackgroundTemplate(canvas)

        // 4. Very faint top-center grey-line K watermark (no glow)
        watermarkSource?.let { logo ->
            if (watermarkTopOffsetPx >= 0f) {
                val targetSize = 40f * density
                val cx = width * 0.5f
                val top = watermarkTopOffsetPx
                watermarkDstRect.set(
                    cx - targetSize * 0.5f,
                    top,
                    cx + targetSize * 0.5f,
                    top + targetSize,
                )
                canvas.drawBitmap(logo, null, watermarkDstRect, watermarkPaint)
            }
        }

        // Apply zoom & pan transform symmetrically to ink, live sessions, selection & laser
        canvas.save()
        canvas.translate(panOffsetX, panOffsetY)
        canvas.scale(zoomScale, zoomScale)

        // 5. Committed ink layer:
        //    - At default 1x unpanned view, use ultra-fast cached staticInkBitmap.
        //    - When zoomed or panned, draw vector strokes directly so the canvas is truly
        //      infinite in every direction with zero clipping and razor-sharp zoom!
        val isTransformed = abs(zoomScale - 1f) > 0.002f ||
            abs(panOffsetX) > 0.5f ||
            abs(panOffsetY) > 0.5f
        if (!isTransformed) {
            staticInkBitmap?.let { bmp ->
                if (!bmp.isRecycled) {
                    bgImageRect.set(0f, 0f, width.toFloat(), height.toFloat())
                    canvas.drawBitmap(bmp, null, bgImageRect, null)
                }
            }
        } else {
            val strokes = controller?.strokes
            if (!strokes.isNullOrEmpty()) {
                val hasEraser = strokes.any { it.isEraser }
                if (hasEraser) {
                    val saveLayer = canvas.saveLayer(null, null)
                    for (stroke in strokes) {
                        drawStrokeToCanvas(canvas, stroke)
                    }
                    canvas.restoreToCount(saveLayer)
                } else {
                    for (stroke in strokes) {
                        drawStrokeToCanvas(canvas, stroke)
                    }
                }
            }
        }

        // 6. Active live strokes / Lasso loop / Eraser cursor
        for (i in 0 until activeSessions.size()) {
            val session = activeSessions.valueAt(i)
            when (session.mode) {
                SessionMode.INK -> drawActiveInkSession(canvas, session)
                SessionMode.SHAPE_DRAW -> {
                    val preset = controller?.toolState?.shapePreset ?: BoardShapePreset.SQUARE
                    if (hypot(session.lastX - session.startX, session.lastY - session.startY) >= 6f * density) {
                        val preview = VectorStampLibrary.buildShapeStrokesInBounds(
                            preset = preset,
                            startX = session.startX,
                            startY = session.startY,
                            endX = session.lastX,
                            endY = session.lastY,
                            colorArgb = session.colorArgb,
                            strokeWidthPx = session.strokeWidthPx,
                        )
                        for (s in preview) {
                            drawStrokeToCanvas(canvas, s)
                        }
                    }
                }
                SessionMode.SELECT_BOX -> {
                    val ml = min(session.startX, session.lastX)
                    val mt = min(session.startY, session.lastY)
                    val mr = max(session.startX, session.lastX)
                    val mb = max(session.startY, session.lastY)
                    if (hypot(mr - ml, mb - mt) >= 6f * density) {
                        canvas.drawRoundRect(ml, mt, mr, mb, 4f * density, 4f * density, marqueeFillPaint)
                        canvas.drawRoundRect(ml, mt, mr, mb, 4f * density, 4f * density, lassoPathPaint)
                    }
                }
                SessionMode.LASSO_DRAW -> {
                    if (session.points.size >= 2) {
                        canvas.drawPath(session.path, lassoPathPaint)
                    }
                }
                SessionMode.PALM_ERASE -> {
                    val bmp = palmIconBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        val r = session.palmRadiusPx
                        palmIconDstRect.set(
                            session.lastX - r,
                            session.lastY - r,
                            session.lastX + r,
                            session.lastY + r,
                        )
                        palmIconPaint.alpha = 215
                        canvas.drawBitmap(bmp, null, palmIconDstRect, palmIconPaint)
                    } else {
                        canvas.drawCircle(session.lastX, session.lastY, session.palmRadiusPx, palmOverlayFillPaint)
                        canvas.drawCircle(session.lastX, session.lastY, session.palmRadiusPx, palmOverlayStrokePaint)
                    }
                }
                SessionMode.PIXEL_ERASE -> {
                    canvas.drawCircle(session.lastX, session.lastY, session.strokeWidthPx * 0.5f, palmOverlayStrokePaint)
                }
                SessionMode.STROKE_ERASE -> {
                    canvas.drawCircle(
                        session.lastX,
                        session.lastY,
                        max(16f * density, session.strokeWidthPx * 0.5f),
                        palmOverlayStrokePaint,
                    )
                }
                SessionMode.LASER, SessionMode.LASSO_MOVE, SessionMode.LASSO_RESIZE, SessionMode.BOARD_PAN -> Unit
            }
        }

        // 7. Selection bounding marquee & resize handle
        controller?.selectionBounds()?.let { bounds ->
            val pad = 10f * density
            val l = bounds[0] - pad
            val t = bounds[1] - pad
            val r = bounds[2] + pad
            val b = bounds[3] + pad
            canvas.drawRoundRect(l, t, r, b, 8f * density, 8f * density, selectionBoxPaint)
            canvas.drawCircle(r, b, 8.5f * density, selectionHandlePaint)
            canvas.drawCircle(r, b, 3.5f * density, selectionHandleCorePaint)
        }

        // 8. Vanishing Laser Pointer trails (animated fade)
        if (laserTrails.isNotEmpty()) {
            val now = SystemClock.uptimeMillis()
            if (drawLaserTrails(canvas, now)) {
                postInvalidateOnAnimation()
            }
        }

        canvas.restore()
    }

    private fun drawBackgroundTemplate(canvas: Canvas) {
        when (backgroundTemplate) {
            BackgroundTemplate.NONE -> return
            BackgroundTemplate.RULED -> {
                val step = 36f * density
                var y = step
                while (y < height) {
                    canvas.drawLine(0f, y, width.toFloat(), y, templatePaint)
                    y += step
                }
            }
            BackgroundTemplate.GRAPH -> {
                val step = 28f * density
                var x = step
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height.toFloat(), templatePaint)
                    x += step
                }
                var y = step
                while (y < height) {
                    canvas.drawLine(0f, y, width.toFloat(), y, templatePaint)
                    y += step
                }
            }
            BackgroundTemplate.DOTS -> {
                val step = 26f * density
                val r = 1.4f * density
                var y = step * 0.5f
                while (y < height) {
                    var x = step * 0.5f
                    while (x < width) {
                        canvas.drawCircle(x, y, r, templatePaint)
                        x += step
                    }
                    y += step
                }
            }
        }
    }

    private fun drawActiveInkSession(canvas: Canvas, session: ActiveSession) {
        if (session.points.isEmpty()) return
        if (session.toolKind == StrokeToolKind.PEN_FOUNTAIN && session.points.size >= 2 && !session.shapeSnapped) {
            drawFountainSegments(canvas, session.points, session.colorArgb.toInt(), session.strokeWidthPx)
            return
        }
        configureInkPaint(strokePaint, session.toolKind, session.colorArgb.toInt(), session.strokeWidthPx)
        if (session.points.size == 1) {
            val pt = session.points[0]
            canvas.drawPoint(pt.x, pt.y, strokePaint)
        } else {
            canvas.drawPath(session.path, strokePaint)
        }
    }

    private fun drawStrokeToCanvas(canvas: Canvas, stroke: StrokeData) {
        val pts = stroke.points
        if (pts.isEmpty()) return

        if (stroke.isEraser) {
            clearPaint.strokeWidth = stroke.strokeWidth
            if (pts.size == 1) {
                canvas.drawPoint(pts[0].x, pts[0].y, clearPaint)
            } else {
                buildSmoothPath(pts, reusablePath)
                canvas.drawPath(reusablePath, clearPaint)
            }
            return
        }

        if (stroke.toolKind == StrokeToolKind.PEN_FOUNTAIN && pts.size >= 2) {
            drawFountainSegments(canvas, pts, stroke.colorArgb.toInt(), stroke.strokeWidth)
            return
        }

        configureInkPaint(strokePaint, stroke.toolKind, stroke.colorArgb.toInt(), stroke.strokeWidth)
        if (pts.size == 1) {
            canvas.drawPoint(pts[0].x, pts[0].y, strokePaint)
        } else {
            if (stroke.toolKind == StrokeToolKind.PEN_GEOMETRIC) {
                buildSharpPath(pts, reusablePath)
            } else {
                buildSmoothPath(pts, reusablePath)
            }
            canvas.drawPath(reusablePath, strokePaint)
        }
    }

    private fun drawFountainSegments(
        canvas: Canvas,
        pts: List<StrokePoint>,
        colorInt: Int,
        baseWidth: Float,
    ) {
        strokePaint.color = colorInt
        strokePaint.alpha = 255
        strokePaint.xfermode = null
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val midScale = (a.widthScale + b.widthScale) * 0.5f
            strokePaint.strokeWidth = (baseWidth * midScale).coerceAtLeast(1.5f)
            canvas.drawLine(a.x, a.y, b.x, b.y, strokePaint)
        }
    }

    private fun configureInkPaint(
        paint: Paint,
        toolKind: StrokeToolKind,
        colorInt: Int,
        strokeWidthPx: Float,
    ) {
        paint.xfermode = null
        paint.color = colorInt
        paint.strokeWidth = strokeWidthPx
        paint.alpha = when (toolKind) {
            StrokeToolKind.HIGHLIGHTER -> 92
            StrokeToolKind.PEN_MARKER -> 238
            StrokeToolKind.PEN_STANDARD, StrokeToolKind.PEN_FOUNTAIN, StrokeToolKind.PEN_GEOMETRIC -> 255
            StrokeToolKind.ERASER_PIXEL -> 255
        }
        paint.strokeJoin = if (toolKind == StrokeToolKind.PEN_GEOMETRIC) Paint.Join.MITER else Paint.Join.ROUND
    }

    private fun buildSharpPath(pts: List<StrokePoint>, outPath: Path) {
        outPath.reset()
        if (pts.isEmpty()) return
        outPath.moveTo(pts[0].x, pts[0].y)
        if (pts.size == 1) return
        val closed = pts.size >= 4 &&
            abs(pts.first().x - pts.last().x) < 0.5f &&
            abs(pts.first().y - pts.last().y) < 0.5f
        val limit = if (closed) pts.size - 1 else pts.size
        for (i in 1 until limit) {
            outPath.lineTo(pts[i].x, pts[i].y)
        }
        if (closed) {
            outPath.close()
        }
    }

    private fun buildSmoothPath(pts: List<StrokePoint>, outPath: Path) {
        outPath.reset()
        if (pts.isEmpty()) return
        outPath.moveTo(pts[0].x, pts[0].y)
        if (pts.size == 1) return
        var prevX = pts[0].x
        var prevY = pts[0].y
        for (i in 1 until pts.size) {
            val curX = pts[i].x
            val curY = pts[i].y
            val midX = (prevX + curX) * 0.5f
            val midY = (prevY + curY) * 0.5f
            outPath.quadTo(prevX, prevY, midX, midY)
            prevX = curX
            prevY = curY
        }
        outPath.lineTo(prevX, prevY)
    }

    private fun drawLaserTrails(canvas: Canvas, nowMs: Long): Boolean {
        val iterator = laserTrails.iterator()
        while (iterator.hasNext()) {
            val trail = iterator.next()
            trail.removeAll { nowMs - it.createdAtMs > LASER_LIFETIME_MS }
            if (trail.isEmpty()) {
                iterator.remove()
                continue
            }

            if (trail.size == 1) {
                val node = trail[0]
                val life = 1f - ((nowMs - node.createdAtMs).toFloat() / LASER_LIFETIME_MS).coerceIn(0f, 1f)
                laserHaloPaint.color = node.colorArgb.toInt()
                laserHaloPaint.alpha = (150 * life).toInt()
                laserHaloPaint.strokeWidth = 16f * density * life
                canvas.drawPoint(node.x, node.y, laserHaloPaint)

                laserCorePaint.color = Color.WHITE
                laserCorePaint.alpha = (255 * life).toInt()
                laserCorePaint.strokeWidth = 5f * density * life
                canvas.drawPoint(node.x, node.y, laserCorePaint)
                continue
            }

            for (i in 0 until trail.size - 1) {
                val a = trail[i]
                val b = trail[i + 1]
                val age = nowMs - b.createdAtMs
                val life = 1f - (age.toFloat() / LASER_LIFETIME_MS).coerceIn(0f, 1f)
                if (life <= 0f) continue

                laserHaloPaint.color = b.colorArgb.toInt()
                laserHaloPaint.alpha = (140 * life).toInt()
                laserHaloPaint.strokeWidth = (14f * density * life).coerceAtLeast(1.5f)
                canvas.drawLine(a.x, a.y, b.x, b.y, laserHaloPaint)

                laserCorePaint.color = Color.WHITE
                laserCorePaint.alpha = (255 * life).toInt()
                laserCorePaint.strokeWidth = (4.5f * density * life).coerceAtLeast(1f)
                canvas.drawLine(a.x, a.y, b.x, b.y, laserCorePaint)
            }
        }
        return laserTrails.isNotEmpty()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val ctrl = controller ?: return false
        val actionMasked = event.actionMasked
        val actionIndex = event.actionIndex

        // Allow 2-finger pinch-zoom & pan when enabled (and not in pure Multi-Write with gestures OFF).
        val allowPinchZoom = ctrl.toolState.selectedTool == BoardTool.PAN ||
            (twoFingerZoomEnabled && (gesturesEnabled || !multiWriteEnabled))
        if (allowPinchZoom && handlePinchZoomEvent(event)) {
            invalidate()
            return true
        }

        if (gesturesEnabled && handleMultiTapGestureEvent(event)) {
            invalidate()
            return true
        }

        when (actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                if (actionMasked == MotionEvent.ACTION_DOWN) {
                    onPaneInteracted?.invoke()
                }
                val pointerId = event.getPointerId(actionIndex)
                startPointerSession(ctrl, event, actionIndex, pointerId)
                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                for (p in 0 until event.pointerCount) {
                    val pointerId = event.getPointerId(p)
                    val session = activeSessions.get(pointerId) ?: continue
                    processPointerMove(ctrl, event, p, session)
                }
                invalidate()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                cancelQuickShapeTimer()
                val pointerId = event.getPointerId(actionIndex)
                finishPointerSession(ctrl, pointerId)
                invalidate()
            }

            MotionEvent.ACTION_CANCEL -> {
                cancelQuickShapeTimer()
                activeSessions.clear()
                activeLaserTrailsByPointer.clear()
                ctrl.endStrokeEraseGesture()
                ctrl.endLassoTransform()
                rebuildStaticBitmap()
                invalidate()
            }
        }
        return true
    }

    private fun handlePinchZoomEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount == 2) {
                    val x0 = event.getX(0)
                    val y0 = event.getY(0)
                    val x1 = event.getX(1)
                    val y1 = event.getY(1)
                    val span = hypot(x1 - x0, y1 - y0).coerceAtLeast(10f)
                    val midX = (x0 + x1) * 0.5f
                    val midY = (y0 + y1) * 0.5f
                    pinchActive = true
                    pinchMoved = false
                    pinchStartSpan = span
                    pinchLastSpan = span
                    pinchStartMidX = midX
                    pinchStartMidY = midY
                    pinchLastMidX = midX
                    pinchLastMidY = midY
                    return false // Let tap-gesture detector also observe pointer down
                } else if (event.pointerCount >= 3) {
                    // 3rd+ finger down => cancel pinch immediately so 3-finger Redo tap works cleanly
                    pinchActive = false
                    pinchMoved = false
                    return false
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (!pinchActive || maxPointerCountThisGesture >= 3 || event.pointerCount != 2) return false
                val x0 = event.getX(0)
                val y0 = event.getY(0)
                val x1 = event.getX(1)
                val y1 = event.getY(1)
                val span = hypot(x1 - x0, y1 - y0).coerceAtLeast(10f)
                val midX = (x0 + x1) * 0.5f
                val midY = (y0 + y1) * 0.5f

                if (!pinchMoved) {
                    val spanDelta = abs(span - pinchStartSpan)
                    val midDelta = hypot(midX - pinchStartMidX, midY - pinchStartMidY)
                    // Start pinching/panning once fingers move meaningfully (> 18dp)
                    // so staggered 3-finger Redo taps have headroom to land cleanly.
                    if (spanDelta < 18f * density && midDelta < 18f * density) {
                        return false
                    }
                    pinchMoved = true
                    // Cancel any in-progress single-finger stroke & tap gesture cleanly
                    // (without pushing to undo stack, preserving redo stack).
                    cancelQuickShapeTimer()
                    activeSessions.clear()
                    activeLaserTrailsByPointer.clear()
                    gestureDisqualified = true
                    pinchLastSpan = span
                    pinchLastMidX = midX
                    pinchLastMidY = midY
                    return true
                }

                val factor = (span / pinchLastSpan).coerceIn(0.6f, 1.6f)
                val newZoom = (zoomScale * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
                val scaleChange = newZoom / zoomScale
                val dMidX = midX - pinchLastMidX
                val dMidY = midY - pinchLastMidY

                panOffsetX = midX - (midX - panOffsetX) * scaleChange + dMidX
                panOffsetY = midY - (midY - panOffsetY) * scaleChange + dMidY
                zoomScale = newZoom

                pinchLastSpan = span
                pinchLastMidX = midX
                pinchLastMidY = midY
                onViewportChanged?.invoke(zoomScale, panOffsetX, panOffsetY)
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (pinchActive && pinchMoved) {
                    pinchActive = false
                    if (event.pointerCount <= 2) {
                        onViewportChanged?.invoke(zoomScale, panOffsetX, panOffsetY)
                    }
                    return true
                }
                pinchActive = false
                return false
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val consumed = pinchMoved
                pinchActive = false
                pinchMoved = false
                if (consumed && maxPointerCountThisGesture < 3) {
                    gestureActive = false
                    maxPointerCountThisGesture = 0
                    gestureDisqualified = false
                    gestureFired = false
                    onViewportChanged?.invoke(zoomScale, panOffsetX, panOffsetY)
                }
                return consumed && maxPointerCountThisGesture < 3
            }
        }
        return false
    }

    private fun handleMultiTapGestureEvent(event: MotionEvent): Boolean {
        val now = event.eventTime
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gestureActive = true
                gestureDownAtMs = now
                maxPointerCountThisGesture = 1
                gestureDisqualified = false
                gestureFired = false
                pinchActive = false
                pinchMoved = false
                gestureDownX.clear()
                gestureDownY.clear()
                val pid = event.getPointerId(0)
                gestureDownX.put(pid, event.getX(0))
                gestureDownY.put(pid, event.getY(0))
                return false
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (!gestureActive || gestureFired) return false
                // Track maxPointerCountThisGesture across every ACTION_POINTER_DOWN before ACTION_UP,
                // never reset by pinch/pan flags when the 3rd finger lands slightly after fingers 1 & 2.
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                gestureDownX.put(pid, event.getX(idx))
                gestureDownY.put(pid, event.getY(idx))
                maxPointerCountThisGesture = max(maxPointerCountThisGesture, event.pointerCount)

                // Cancel any stray single-finger stroke/dot immediately without committing or
                // clearing the Redo stack.
                if (maxPointerCountThisGesture >= 2 && activeSessions.size() > 0) {
                    cancelQuickShapeTimer()
                    activeSessions.clear()
                    activeLaserTrailsByPointer.clear()
                }

                // Allow promoting 2-finger -> 3-finger chord even if an early micro-jiggle
                // tripped pinch/disqualify inside the chord window.
                val withinChordWindow = (now - gestureDownAtMs) <= GESTURE_CHORD_WINDOW_MS
                if (!withinChordWindow || event.pointerCount > 3) {
                    gestureDisqualified = true
                    return false
                }
                if (gestureDisqualified && event.pointerCount == 3) {
                    gestureDisqualified = false
                } else if (gestureDisqualified) {
                    return false
                }
                // Only reject giant flat palms, NOT normal smartboard IR touch fingers
                for (p in 0 until event.pointerCount) {
                    val majorPx = max(event.getTouchMajor(p), event.getToolMajor(p))
                    if (majorPx >= 120f * density) {
                        gestureDisqualified = true
                        return false
                    }
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!gestureActive || gestureDisqualified || gestureFired) return false
                if (maxPointerCountThisGesture >= 2) {
                    val slopPx = 48f * density
                    for (p in 0 until event.pointerCount) {
                        val pid = event.getPointerId(p)
                        val startX = gestureDownX.get(pid, event.getX(p))
                        val startY = gestureDownY.get(pid, event.getY(p))
                        if (hypot(event.getX(p) - startX, event.getY(p) - startY) > slopPx) {
                            gestureDisqualified = true
                            return false
                        }
                    }
                    return true
                }
                return false
            }

            MotionEvent.ACTION_POINTER_UP -> {
                // Consume pointer-up during an active 2/3-finger chord so a 3rd finger
                // lifting doesn't prematurely trigger 2-finger Undo.
                return gestureActive && !gestureDisqualified && maxPointerCountThisGesture >= 2
            }

            MotionEvent.ACTION_UP -> {
                var handled = gestureFired
                if (gestureActive && !gestureDisqualified && !gestureFired && maxPointerCountThisGesture in 2..3) {
                    if (now - gestureDownAtMs <= GESTURE_MAX_TAP_DURATION_MS) {
                        gestureFired = true
                        handled = true
                        if (maxPointerCountThisGesture == 2) {
                            if (controller?.undo() == true) {
                                onStrokeCommitted?.invoke()
                                onGestureFeedback?.invoke(GestureFeedback.UNDO)
                            } else {
                                onGestureFeedback?.invoke(GestureFeedback.UNDO_EMPTY)
                            }
                        } else if (maxPointerCountThisGesture == 3) {
                            onThreeFingerRedo()
                        }
                    }
                }
                gestureActive = false
                maxPointerCountThisGesture = 0
                gestureDisqualified = false
                gestureFired = false
                pinchActive = false
                pinchMoved = false
                gestureDownX.clear()
                gestureDownY.clear()
                return handled
            }

            MotionEvent.ACTION_CANCEL -> {
                val handled = gestureFired
                gestureActive = false
                maxPointerCountThisGesture = 0
                gestureDisqualified = false
                gestureFired = false
                pinchActive = false
                pinchMoved = false
                gestureDownX.clear()
                gestureDownY.clear()
                return handled
            }
        }
        return false
    }

    private fun startPointerSession(
        ctrl: BoardPaneController,
        event: MotionEvent,
        pointerIndex: Int,
        pointerId: Int,
    ) {
        var x = screenToWorldX(event.getX(pointerIndex))
        var y = screenToWorldY(event.getY(pointerIndex))
        val isPalm = isPalmPointer(event, pointerIndex)
        val isHardwareEraser = event.getToolType(pointerIndex) == MotionEvent.TOOL_TYPE_ERASER

        val mode: SessionMode
        val toolKind: StrokeToolKind
        val widthPx: Float
        val palmRadius: Float
        var snappedEdge: SnapEdge? = null

        if (isPalm) {
            mode = SessionMode.PALM_ERASE
            toolKind = StrokeToolKind.ERASER_PIXEL
            // Store the palm radius in WORLD units (screen px / zoomScale) so the on-screen
            // eraser circle stays a fixed screen-relative size regardless of zoomScale.
            palmRadius = computePalmRadiusPx(event, pointerIndex) / zoomScale.coerceAtLeast(0.25f)
            widthPx = palmRadius * 2f
        } else if (isHardwareEraser) {
            mode = SessionMode.PIXEL_ERASE
            toolKind = StrokeToolKind.ERASER_PIXEL
            palmRadius = 0f
            widthPx = ctrl.toolState.eraserThicknessDp * density
        } else {
            val state = ctrl.toolState
            when (state.selectedTool) {
                BoardTool.PEN -> {
                    if (state.penStyle == PenStyle.LASER_POINTER) {
                        mode = SessionMode.LASER
                        toolKind = StrokeToolKind.PEN_STANDARD
                        widthPx = 6f * density
                    } else {
                        mode = SessionMode.INK
                        toolKind = ctrl.currentToolKindForDrawing()
                        widthPx = ctrl.activeThicknessDp() * density
                        snappedEdge = findNearestSnapEdge(x, y)
                        if (snappedEdge != null) {
                            val proj = projectOntoSegment(x, y, snappedEdge)
                            x = proj.first
                            y = proj.second
                        }
                    }
                }
                BoardTool.HIGHLIGHTER -> {
                    mode = SessionMode.INK
                    toolKind = StrokeToolKind.HIGHLIGHTER
                    widthPx = ctrl.activeThicknessDp() * density
                }
                BoardTool.ERASER -> {
                    mode = if (state.eraserStyle == EraserStyle.STROKE) {
                        SessionMode.STROKE_ERASE
                    } else {
                        SessionMode.PIXEL_ERASE
                    }
                    toolKind = StrokeToolKind.ERASER_PIXEL
                    widthPx = ctrl.activeThicknessDp() * density
                }
                BoardTool.SELECT, BoardTool.LASSO -> {
                    toolKind = StrokeToolKind.PEN_STANDARD
                    widthPx = 2f * density
                    val drawMode = if (state.selectedTool == BoardTool.SELECT) {
                        SessionMode.SELECT_BOX
                    } else {
                        SessionMode.LASSO_DRAW
                    }
                    val bounds = ctrl.selectionBounds()
                    if (bounds != null) {
                        val pad = 12f * density
                        val l = bounds[0] - pad
                        val t = bounds[1] - pad
                        val r = bounds[2] + pad
                        val b = bounds[3] + pad
                        if (hypot(x - r, y - b) <= 26f * density) {
                            mode = SessionMode.LASSO_RESIZE
                            ctrl.beginLassoTransform()
                        } else if (x in l..r && y in t..b) {
                            mode = SessionMode.LASSO_MOVE
                            ctrl.beginLassoTransform()
                        } else {
                            ctrl.clearLassoSelection()
                            onSelectionCleared?.invoke()
                            mode = drawMode
                        }
                    } else {
                        mode = drawMode
                    }
                }
                BoardTool.PAN -> {
                    mode = SessionMode.BOARD_PAN
                    toolKind = StrokeToolKind.PEN_STANDARD
                    widthPx = 2f * density
                    // Store screen-space start for smooth viewport panning
                    x = event.getX(pointerIndex)
                    y = event.getY(pointerIndex)
                }
                BoardTool.SHAPE -> {
                    mode = SessionMode.SHAPE_DRAW
                    toolKind = StrokeToolKind.PEN_GEOMETRIC
                    widthPx = ctrl.activeThicknessDp() * density
                }
            }
            palmRadius = 0f
        }

        if (mode == SessionMode.LASER) {
            val trail = mutableListOf(
                LaserNode(x, y, SystemClock.uptimeMillis(), ctrl.toolState.selectedColorArgb)
            )
            laserTrails.add(trail)
            activeLaserTrailsByPointer.put(pointerId, trail)
            activeSessions.put(
                pointerId,
                ActiveSession(
                    id = UUID.randomUUID().toString(),
                    mode = mode,
                    toolKind = toolKind,
                    colorArgb = ctrl.toolState.selectedColorArgb,
                    strokeWidthPx = widthPx,
                    downTimeMs = event.eventTime,
                    startX = x,
                    startY = y,
                    lastX = x,
                    lastY = y,
                    lastTimeMs = event.eventTime,
                ),
            )
            postInvalidateOnAnimation()
            return
        }

        val session = ActiveSession(
            id = UUID.randomUUID().toString(),
            mode = mode,
            toolKind = toolKind,
            colorArgb = ctrl.toolState.selectedColorArgb,
            strokeWidthPx = widthPx,
            downTimeMs = event.eventTime,
            startX = x,
            startY = y,
            lastX = x,
            lastY = y,
            lastTimeMs = event.eventTime,
            palmRadiusPx = palmRadius,
            snappedEdge = snappedEdge,
        )
        if (mode == SessionMode.LASSO_RESIZE) {
            val bounds = ctrl.selectionBounds()
            if (bounds != null) {
                session.lassoPivotX = (bounds[0] + bounds[2]) * 0.5f
                session.lassoPivotY = (bounds[1] + bounds[3]) * 0.5f
                session.lassoLastDist = hypot(x - session.lassoPivotX, y - session.lassoPivotY).coerceAtLeast(10f)
            }
        }
        session.points.add(StrokePoint(x, y, 1f, event.eventTime))
        session.path.moveTo(x, y)
        activeSessions.put(pointerId, session)

        when (mode) {
            SessionMode.STROKE_ERASE -> {
                ctrl.beginStrokeEraseGesture()
                ctrl.eraseIntersectingStrokes(x, y, max(16f * density, widthPx * 0.5f))
            }
            SessionMode.PIXEL_ERASE, SessionMode.PALM_ERASE -> {
                staticInkCanvas?.let { inkCanvas ->
                    clearPaint.strokeWidth = widthPx
                    inkCanvas.drawPoint(x, y, clearPaint)
                }
            }
            else -> Unit
        }
    }

    private fun processPointerMove(
        ctrl: BoardPaneController,
        event: MotionEvent,
        pointerIndex: Int,
        session: ActiveSession,
    ) {
        if (session.mode == SessionMode.INK &&
            event.eventTime - session.downTimeMs <= 90L &&
            isPalmPointer(event, pointerIndex)
        ) {
            cancelQuickShapeTimer()
            val radius = computePalmRadiusPx(event, pointerIndex)
            session.mode = SessionMode.PALM_ERASE
            session.palmRadiusPx = radius
            session.strokeWidthPx = radius * 2f
            session.points.clear()
            session.path.reset()
            val curX = screenToWorldX(event.getX(pointerIndex))
            val curY = screenToWorldY(event.getY(pointerIndex))
            session.points.add(StrokePoint(curX, curY, 1f, event.eventTime))
            session.lastX = curX
            session.lastY = curY
            staticInkCanvas?.let { inkCanvas ->
                clearPaint.strokeWidth = session.strokeWidthPx
                inkCanvas.drawPoint(curX, curY, clearPaint)
            }
            return
        }

        val pointerId = event.getPointerId(pointerIndex)
        for (h in 0 until event.historySize) {
            val hx = if (session.mode == SessionMode.BOARD_PAN) event.getHistoricalX(pointerIndex, h) else screenToWorldX(event.getHistoricalX(pointerIndex, h))
            val hy = if (session.mode == SessionMode.BOARD_PAN) event.getHistoricalY(pointerIndex, h) else screenToWorldY(event.getHistoricalY(pointerIndex, h))
            appendMovePoint(
                ctrl,
                pointerId,
                session,
                hx,
                hy,
                event.getHistoricalEventTime(h),
            )
        }

        val cx = if (session.mode == SessionMode.BOARD_PAN) event.getX(pointerIndex) else screenToWorldX(event.getX(pointerIndex))
        val cy = if (session.mode == SessionMode.BOARD_PAN) event.getY(pointerIndex) else screenToWorldY(event.getY(pointerIndex))
        appendMovePoint(
            ctrl,
            pointerId,
            session,
            cx,
            cy,
            event.eventTime,
        )

        if (session.mode == SessionMode.PALM_ERASE) {
            // Keep the palm eraser at a fixed screen-relative size regardless of zoom:
            // store radius in world units so screen size = world * zoomScale = constant.
            val nextRadius = computePalmRadiusPx(event, pointerIndex) / zoomScale.coerceAtLeast(0.25f)
            session.palmRadiusPx = session.palmRadiusPx * 0.7f + nextRadius * 0.3f
            session.strokeWidthPx = session.palmRadiusPx * 2f
        }
    }

    private fun appendMovePoint(
        ctrl: BoardPaneController,
        pointerId: Int,
        session: ActiveSession,
        rawX: Float,
        rawY: Float,
        eventTimeMs: Long,
    ) {
        var x = rawX
        var y = rawY
        session.snappedEdge?.let { edge ->
            val proj = projectOntoSegment(rawX, rawY, edge)
            x = proj.first
            y = proj.second
        }

        val dx = x - session.lastX
        val dy = y - session.lastY
        val dist = hypot(dx, dy)
        if (dist < 1.0f) return

        when (session.mode) {
            SessionMode.LASER -> {
                activeLaserTrailsByPointer.get(pointerId)?.add(
                    LaserNode(x, y, SystemClock.uptimeMillis(), session.colorArgb)
                )
                session.lastX = x
                session.lastY = y
                session.lastTimeMs = eventTimeMs
                postInvalidateOnAnimation()
            }

            SessionMode.STROKE_ERASE -> {
                ctrl.eraseIntersectingStrokes(x, y, max(16f * density, session.strokeWidthPx * 0.5f))
                session.lastX = x
                session.lastY = y
                session.lastTimeMs = eventTimeMs
            }

            SessionMode.PIXEL_ERASE, SessionMode.PALM_ERASE -> {
                staticInkCanvas?.let { inkCanvas ->
                    clearPaint.strokeWidth = session.strokeWidthPx
                    inkCanvas.drawLine(session.lastX, session.lastY, x, y, clearPaint)
                }
                session.points.add(StrokePoint(x, y, 1f))
                session.lastX = x
                session.lastY = y
                session.lastTimeMs = eventTimeMs
            }

            SessionMode.LASSO_DRAW -> {
                val midX = (session.lastX + x) * 0.5f
                val midY = (session.lastY + y) * 0.5f
                session.path.quadTo(session.lastX, session.lastY, midX, midY)
                session.points.add(StrokePoint(x, y, 1f))
                session.lastX = x
                session.lastY = y
            }

            SessionMode.SELECT_BOX -> {
                session.lastX = x
                session.lastY = y
            }

            SessionMode.BOARD_PAN -> {
                panOffsetX += dx
                panOffsetY += dy
                session.lastX = x
                session.lastY = y
                session.lastTimeMs = eventTimeMs
                onViewportChanged?.invoke(zoomScale, panOffsetX, panOffsetY)
            }

            SessionMode.LASSO_MOVE -> {
                ctrl.moveSelectedStrokes(dx, dy)
                session.lastX = x
                session.lastY = y
            }

            SessionMode.LASSO_RESIZE -> {
                val newDist = hypot(x - session.lassoPivotX, y - session.lassoPivotY).coerceAtLeast(10f)
                val factor = (newDist / session.lassoLastDist).coerceIn(0.8f, 1.25f)
                ctrl.scaleSelectedStrokes(factor, session.lassoPivotX, session.lassoPivotY)
                session.lassoLastDist = newDist
                session.lastX = x
                session.lastY = y
            }

            SessionMode.SHAPE_DRAW -> {
                session.lastX = x
                session.lastY = y
                session.lastTimeMs = eventTimeMs
            }

            SessionMode.INK -> {
                if (session.shapeSnapped) {
                    session.lastX = x
                    session.lastY = y
                    return
                }
                val dt = max(1L, eventTimeMs - session.lastTimeMs).toFloat()
                val velocity = dist / dt
                val widthScale = if (session.toolKind == StrokeToolKind.PEN_FOUNTAIN) {
                    (1.35f - velocity * 0.25f).coerceIn(0.55f, 1.35f)
                } else {
                    1f
                }
                val midX = (session.lastX + x) * 0.5f
                val midY = (session.lastY + y) * 0.5f
                session.path.quadTo(session.lastX, session.lastY, midX, midY)
                session.points.add(StrokePoint(x, y, widthScale, eventTimeMs))
                session.lastX = x
                session.lastY = y
                session.lastTimeMs = eventTimeMs

                if (quickShapeEnabled && session.snappedEdge == null && activeSessions.size() == 1) {
                    if (quickShapeRunnable == null || dist >= 6f * density) {
                        scheduleQuickShapeHold(session)
                    }
                }
            }
        }
    }

    private fun scheduleQuickShapeHold(session: ActiveSession) {
        cancelQuickShapeTimer()
        val task = Runnable {
            if (session.mode == SessionMode.INK && !session.shapeSnapped) {
                val snapped = ShapeRecognizer.trySnapShape(session.points)
                if (snapped != null) {
                    session.points.clear()
                    session.points.addAll(snapped)
                    buildSharpPath(snapped, session.path)
                    session.shapeSnapped = true
                    onGestureFeedback?.invoke(GestureFeedback.SHAPE_SNAPPED)
                    invalidate()
                }
            }
        }
        quickShapeRunnable = task
        mainHandler.postDelayed(task, QUICK_SHAPE_HOLD_MS)
    }

    private fun cancelQuickShapeTimer() {
        quickShapeRunnable?.let { mainHandler.removeCallbacks(it) }
        quickShapeRunnable = null
    }

    private fun finishPointerSession(ctrl: BoardPaneController, pointerId: Int) {
        val session = activeSessions.get(pointerId) ?: return
        activeSessions.remove(pointerId)

        when (session.mode) {
            SessionMode.LASER -> {
                activeLaserTrailsByPointer.remove(pointerId)
                postInvalidateOnAnimation()
            }

            SessionMode.STROKE_ERASE -> {
                ctrl.endStrokeEraseGesture()
                onStrokeCommitted?.invoke()
            }

            SessionMode.SELECT_BOX -> {
                val dist = hypot(session.lastX - session.startX, session.lastY - session.startY)
                if (dist < 10f * density) {
                    ctrl.selectStrokeAt(session.lastX, session.lastY, 22f * density)
                    onSelectionRect?.invoke(
                        session.lastX - 24f * density,
                        session.lastY - 24f * density,
                        session.lastX + 24f * density,
                        session.lastY + 24f * density,
                    )
                } else {
                    ctrl.selectStrokesInRect(session.startX, session.startY, session.lastX, session.lastY)
                    onSelectionRect?.invoke(
                        min(session.startX, session.lastX),
                        min(session.startY, session.lastY),
                        max(session.startX, session.lastX),
                        max(session.startY, session.lastY),
                    )
                }
            }

            SessionMode.LASSO_DRAW -> {
                if (session.points.size >= 4) {
                    ctrl.selectStrokesByLasso(session.points)
                    onSelectionPolygon?.invoke(session.points.toList())
                } else {
                    ctrl.selectStrokeAt(session.lastX, session.lastY, 22f * density)
                }
            }

            SessionMode.BOARD_PAN -> {
                onViewportChanged?.invoke(zoomScale, panOffsetX, panOffsetY)
            }

            SessionMode.LASSO_MOVE, SessionMode.LASSO_RESIZE -> {
                ctrl.endLassoTransform()
                onStrokeCommitted?.invoke()
            }

            SessionMode.SHAPE_DRAW -> {
                if (hypot(session.lastX - session.startX, session.lastY - session.startY) >= 8f * density) {
                    val strokes = VectorStampLibrary.buildShapeStrokesInBounds(
                        preset = ctrl.toolState.shapePreset,
                        startX = session.startX,
                        startY = session.startY,
                        endX = session.lastX,
                        endY = session.lastY,
                        colorArgb = session.colorArgb,
                        strokeWidthPx = session.strokeWidthPx,
                    )
                    ctrl.commitStrokeBatch(strokes)
                    onStrokeCommitted?.invoke()
                }
            }

            SessionMode.PIXEL_ERASE, SessionMode.PALM_ERASE -> {
                if (session.points.isNotEmpty()) {
                    val committed = StrokeData(
                        id = session.id,
                        colorArgb = 0x00000000L,
                        strokeWidth = session.strokeWidthPx,
                        toolKind = StrokeToolKind.ERASER_PIXEL,
                        points = session.points.toList(),
                    )
                    ctrl.commitStroke(committed)
                    onStrokeCommitted?.invoke()
                }
            }

            SessionMode.INK -> {
                if (session.points.isNotEmpty()) {
                    // Check Scratch-Out to Erase before committing handwriting
                    if (scratchOutEnabled &&
                        !session.shapeSnapped &&
                        session.snappedEdge == null &&
                        session.toolKind != StrokeToolKind.HIGHLIGHTER &&
                        ShapeRecognizer.isScratchOutGesture(session.points, density)
                    ) {
                        if (ctrl.eraseStrokesAlongPath(session.points, 16f * density)) {
                            onGestureFeedback?.invoke(GestureFeedback.SCRATCH_ERASED)
                            onStrokeCommitted?.invoke()
                            return
                        }
                    }

                    val committed = StrokeData(
                        id = session.id,
                        colorArgb = session.colorArgb,
                        strokeWidth = session.strokeWidthPx,
                        toolKind = if (session.shapeSnapped) StrokeToolKind.PEN_GEOMETRIC else session.toolKind,
                        points = session.points.toList(),
                    )
                    staticInkCanvas?.let { inkCanvas ->
                        drawStrokeToCanvas(inkCanvas, committed)
                    }
                    ctrl.commitStroke(committed)
                    onStrokeCommitted?.invoke()
                    if (!session.shapeSnapped && session.toolKind != StrokeToolKind.HIGHLIGHTER) {
                        onInkStrokeAdded?.invoke(committed.id)
                    }
                }
            }
        }
    }

    private fun findNearestSnapEdge(x: Float, y: Float): SnapEdge? {
        if (snapEdges.isEmpty()) return null
        val maxDist = 26f * density
        var best: SnapEdge? = null
        var bestDist = maxDist
        for (edge in snapEdges) {
            val proj = projectOntoSegment(x, y, edge)
            val d = hypot(x - proj.first, y - proj.second)
            if (d < bestDist) {
                bestDist = d
                best = edge
            }
        }
        return best
    }

    private fun projectOntoSegment(px: Float, py: Float, edge: SnapEdge): Pair<Float, Float> {
        val abx = edge.x2 - edge.x1
        val aby = edge.y2 - edge.y1
        val lenSq = abx * abx + aby * aby
        if (lenSq <= 0.001f) return edge.x1 to edge.y1
        val t = (((px - edge.x1) * abx + (py - edge.y1) * aby) / lenSq).coerceIn(0f, 1f)
        return (edge.x1 + t * abx) to (edge.y1 + t * aby)
    }

    private fun isPalmPointer(event: MotionEvent, pointerIndex: Int): Boolean {
        val majorPx = max(event.getTouchMajor(pointerIndex), event.getToolMajor(pointerIndex))
        val sizeNorm = event.getSize(pointerIndex)
        return when (palmSensitivity) {
            PalmEraseSensitivity.OFF -> false
            PalmEraseSensitivity.LOW -> majorPx >= 92f * density || (majorPx == 0f && sizeNorm >= 0.65f)
            PalmEraseSensitivity.MEDIUM -> majorPx >= 64f * density || (majorPx == 0f && sizeNorm >= 0.52f)
            PalmEraseSensitivity.HIGH -> majorPx >= 46f * density || (majorPx == 0f && sizeNorm >= 0.40f)
        }
    }

    private fun computePalmRadiusPx(event: MotionEvent, pointerIndex: Int): Float {
        val majorPx = max(event.getTouchMajor(pointerIndex), event.getToolMajor(pointerIndex))
        val raw = if (majorPx > 0f) majorPx * 0.52f else 48f * density
        return raw.coerceIn(34f * density, 88f * density)
    }

    private fun onThreeFingerRedo() {
        if (controller?.redo() == true) {
            onStrokeCommitted?.invoke()
            onGestureFeedback?.invoke(GestureFeedback.REDO)
        } else {
            onGestureFeedback?.invoke(GestureFeedback.REDO_EMPTY)
        }
    }

    companion object {
        private const val LASER_LIFETIME_MS = 1400L
        private const val QUICK_SHAPE_HOLD_MS = 1000L
        private const val GESTURE_CHORD_WINDOW_MS = 450L
        private const val GESTURE_MAX_TAP_DURATION_MS = 500L
        private const val MIN_ZOOM = 0.25f
        private const val MAX_ZOOM = 5.0f
    }
}
