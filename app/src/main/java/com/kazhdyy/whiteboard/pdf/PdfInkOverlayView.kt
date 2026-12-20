package com.kazhdyy.whiteboard.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.SystemClock
import android.util.SparseArray
import android.view.MotionEvent
import android.view.View
import com.kazhdyy.whiteboard.canvas.BoardPaneController
import com.kazhdyy.whiteboard.canvas.BoardTool
import com.kazhdyy.whiteboard.canvas.EraserStyle
import com.kazhdyy.whiteboard.canvas.PalmEraseSensitivity
import com.kazhdyy.whiteboard.canvas.PenStyle
import com.kazhdyy.whiteboard.canvas.ShapeRecognizer
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max

/**
 * Transparent ink overlay bound directly to the floating PDF page.
 * All strokes are stored in normalized [0f..1f] page coordinates (with strokeWidth
 * relative to a 400f reference width) so resizing or moving the PDF window keeps
 * annotations aligned to the underlying PDF content.
 */
class PdfInkOverlayView(context: Context) : View(context) {

    private var controller: BoardPaneController? = null
    private var palmSensitivity: PalmEraseSensitivity = PalmEraseSensitivity.MEDIUM
    private var gesturesEnabled: Boolean = true
    private var interactionEnabled: Boolean = true
    private var scratchOutEnabled: Boolean = true
    private var viewportScale: Float = 1f
    private var viewportPanX: Float = 0f
    private var viewportPanY: Float = 0f

    var onStrokeCommitted: (() -> Unit)? = null
    var onUndoTriggered: (() -> Unit)? = null
    var onRedoTriggered: (() -> Unit)? = null

    private val density = resources.displayMetrics.density

    private var staticInkBitmap: Bitmap? = null
    private var staticInkCanvas: Canvas? = null
    private val bitmapDstRect = RectF()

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
    private val palmOverlayFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(40, 59, 130, 246)
    }
    private val palmOverlayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        color = Color.argb(200, 59, 130, 246)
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
    private val reusablePath = Path()

    private enum class SessionMode {
        INK,
        PIXEL_ERASE,
        STROKE_ERASE,
        PALM_ERASE,
        LASER,
    }

    private class ActiveSession(
        val id: String,
        var mode: SessionMode,
        val toolKind: StrokeToolKind,
        val colorArgb: Long,
        var normStrokeWidth: Float,
        var pixelStrokeWidth: Float,
        val downTimeMs: Long,
        var lastPxX: Float,
        var lastPxY: Float,
        var lastTimeMs: Long,
        var palmRadiusPx: Float = 44f,
        val normPoints: MutableList<StrokePoint> = mutableListOf(),
        val pixelPath: Path = Path(),
    )

    private val activeSessions = SparseArray<ActiveSession>()

    private data class LaserNode(
        val x: Float,
        val y: Float,
        val createdAtMs: Long,
        val colorArgb: Long,
    )

    private val laserTrails = mutableListOf<MutableList<LaserNode>>()
    private val activeLaserByPointer = SparseArray<MutableList<LaserNode>>()

    private var gestureActive = false
    private var gestureDownAtMs = 0L
    private var maxPointerCountThisGesture = 0
    private var gestureDisqualified = false
    private var gestureFired = false
    private val gestureDownX = SparseArray<Float>()
    private val gestureDownY = SparseArray<Float>()

    private val rebuildCallback: () -> Unit = {
        rebuildStaticBitmap()
        invalidate()
    }

    fun bindController(newController: BoardPaneController) {
        if (controller !== newController) {
            controller?.onNeedsFullBitmapRebuild = null
            controller = newController
        }
        newController.onNeedsFullBitmapRebuild = rebuildCallback
        activeSessions.clear()
        rebuildStaticBitmap()
        invalidate()
    }

    fun setPalmSensitivity(sensitivity: PalmEraseSensitivity) {
        palmSensitivity = sensitivity
    }

    fun setGesturesEnabled(enabled: Boolean) {
        gesturesEnabled = enabled
    }

    fun setInteractionEnabled(enabled: Boolean) {
        if (interactionEnabled == enabled) return
        interactionEnabled = enabled
        if (!enabled) {
            cancelActiveDrawingSessions(controller)
        }
    }

    private fun cancelActiveDrawingSessions(ctrl: BoardPaneController?, resetGesture: Boolean = true) {
        val hadActive = activeSessions.size() > 0 || activeLaserByPointer.size() > 0
        activeSessions.clear()
        activeLaserByPointer.clear()
        if (resetGesture) {
            gestureActive = false
            maxPointerCountThisGesture = 0
            gestureDisqualified = false
            gestureFired = false
            gestureDownX.clear()
            gestureDownY.clear()
            ctrl?.endStrokeEraseGesture()
        }
        parent?.requestDisallowInterceptTouchEvent(false)
        if (hadActive) {
            rebuildStaticBitmap()
            invalidate()
        }
    }

    private fun isPanOrNonDrawingTool(ctrl: BoardPaneController, event: MotionEvent): Boolean {
        val tool = ctrl.toolState.selectedTool
        val isHardwareEraser = event.pointerCount > 0 && event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER
        if (isHardwareEraser) return false
        return tool == BoardTool.LASSO || tool == BoardTool.SELECT || tool == BoardTool.PAN
    }

    fun setScratchOutEnabled(enabled: Boolean) {
        scratchOutEnabled = enabled
    }

    fun setViewportTransform(scale: Float, panX: Float, panY: Float) {
        viewportScale = scale.coerceAtLeast(0.01f)
        viewportPanX = panX
        viewportPanY = panY
    }

    fun refreshFromController() {
        rebuildStaticBitmap()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        // Cap offscreen ink bitmap at 1080×1440 to stay strictly under the 100 MB RAM budget even at 500% zoom.
        val scaleFactor = minOf(1f, MAX_INK_BITMAP_W.toFloat() / w.toFloat(), MAX_INK_BITMAP_H.toFloat() / h.toFloat())
        val bw = (w * scaleFactor).toInt().coerceAtLeast(1)
        val bh = (h * scaleFactor).toInt().coerceAtLeast(1)
        if (staticInkBitmap?.width != bw || staticInkBitmap?.height != bh) {
            releaseStaticBitmap()
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            staticInkBitmap = bmp
            staticInkCanvas = Canvas(bmp)
        }
        rebuildStaticBitmap()
    }

    override fun onDetachedFromWindow() {
        controller?.onNeedsFullBitmapRebuild = null
        releaseStaticBitmap()
        super.onDetachedFromWindow()
    }

    private fun releaseStaticBitmap() {
        staticInkCanvas = null
        staticInkBitmap?.recycle()
        staticInkBitmap = null
    }

    private fun rebuildStaticBitmap() {
        val canvas = staticInkCanvas ?: return
        val bmp = staticInkBitmap ?: return
        bmp.eraseColor(Color.TRANSPARENT)
        if (bmp.width <= 0 || bmp.height <= 0) return
        val strokes = controller?.strokes ?: return
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        for (stroke in strokes) {
            drawNormalizedStroke(canvas, stroke, bw, bh)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        staticInkBitmap?.let { bmp ->
            if (!bmp.isRecycled) {
                bitmapDstRect.set(0f, 0f, width.toFloat(), height.toFloat())
                canvas.drawBitmap(bmp, null, bitmapDstRect, null)
            }
        }

        val w = width.toFloat().coerceAtLeast(1f)
        for (i in 0 until activeSessions.size()) {
            val s = activeSessions.valueAt(i)
            when (s.mode) {
                SessionMode.INK -> {
                    configureInkPaint(strokePaint, s.toolKind, s.colorArgb.toInt(), s.pixelStrokeWidth)
                    if (s.normPoints.size == 1) {
                        canvas.drawPoint(s.lastPxX, s.lastPxY, strokePaint)
                    } else if (s.normPoints.size > 1) {
                        canvas.drawPath(s.pixelPath, strokePaint)
                    }
                }
                SessionMode.PALM_ERASE -> {
                    canvas.drawCircle(s.lastPxX, s.lastPxY, s.palmRadiusPx, palmOverlayFillPaint)
                    canvas.drawCircle(s.lastPxX, s.lastPxY, s.palmRadiusPx, palmOverlayStrokePaint)
                }
                SessionMode.PIXEL_ERASE -> {
                    canvas.drawCircle(s.lastPxX, s.lastPxY, s.pixelStrokeWidth * 0.5f, palmOverlayStrokePaint)
                }
                SessionMode.STROKE_ERASE -> {
                    canvas.drawCircle(
                        s.lastPxX,
                        s.lastPxY,
                        max(14f * density, s.pixelStrokeWidth * 0.5f),
                        palmOverlayStrokePaint,
                    )
                }
                SessionMode.LASER -> Unit
            }
        }

        if (laserTrails.isNotEmpty()) {
            if (drawLaserTrails(canvas, SystemClock.uptimeMillis())) {
                postInvalidateOnAnimation()
            }
        }
        @Suppress("UNUSED_VARIABLE")
        val unused = w
    }

    private fun drawNormalizedStroke(
        canvas: Canvas,
        stroke: StrokeData,
        w: Float = width.toFloat(),
        h: Float = height.toFloat(),
    ) {
        val pts = stroke.points
        if (pts.isEmpty() || w <= 0f || h <= 0f) return
        val pxWidth = (stroke.strokeWidth * (w / REF_NORM_WIDTH)).coerceAtLeast(1.5f)

        if (stroke.isEraser) {
            clearPaint.strokeWidth = pxWidth
            if (pts.size == 1) {
                canvas.drawPoint(pts[0].x * w, pts[0].y * h, clearPaint)
            } else {
                buildNormalizedPath(pts, w, h, reusablePath)
                canvas.drawPath(reusablePath, clearPaint)
            }
            return
        }

        configureInkPaint(strokePaint, stroke.toolKind, stroke.colorArgb.toInt(), pxWidth)
        if (pts.size == 1) {
            canvas.drawPoint(pts[0].x * w, pts[0].y * h, strokePaint)
        } else {
            buildNormalizedPath(pts, w, h, reusablePath)
            canvas.drawPath(reusablePath, strokePaint)
        }
    }

    private fun buildNormalizedPath(
        pts: List<StrokePoint>,
        w: Float,
        h: Float,
        outPath: Path,
    ) {
        outPath.reset()
        outPath.moveTo(pts[0].x * w, pts[0].y * h)
        if (pts.size == 1) return
        var prevX = pts[0].x * w
        var prevY = pts[0].y * h
        for (i in 1 until pts.size) {
            val curX = pts[i].x * w
            val curY = pts[i].y * h
            val midX = (prevX + curX) * 0.5f
            val midY = (prevY + curY) * 0.5f
            outPath.quadTo(prevX, prevY, midX, midY)
            prevX = curX
            prevY = curY
        }
        outPath.lineTo(prevX, prevY)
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
    }

    private fun drawLaserTrails(canvas: Canvas, nowMs: Long): Boolean {
        val iter = laserTrails.iterator()
        while (iter.hasNext()) {
            val trail = iter.next()
            trail.removeAll { nowMs - it.createdAtMs > LASER_LIFETIME_MS }
            if (trail.isEmpty()) {
                iter.remove()
                continue
            }
            for (i in 0 until trail.size - 1) {
                val a = trail[i]
                val b = trail[i + 1]
                val life = 1f - ((nowMs - b.createdAtMs).toFloat() / LASER_LIFETIME_MS).coerceIn(0f, 1f)
                if (life <= 0f) continue
                laserHaloPaint.color = b.colorArgb.toInt()
                laserHaloPaint.alpha = (140 * life).toInt()
                laserHaloPaint.strokeWidth = (12f * density * life).coerceAtLeast(1.5f)
                canvas.drawLine(a.x, a.y, b.x, b.y, laserHaloPaint)

                laserCorePaint.color = Color.WHITE
                laserCorePaint.alpha = (255 * life).toInt()
                laserCorePaint.strokeWidth = (4f * density * life).coerceAtLeast(1f)
                canvas.drawLine(a.x, a.y, b.x, b.y, laserCorePaint)
            }
        }
        return laserTrails.isNotEmpty()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val ctrl = controller ?: return false
        if (width <= 0 || height <= 0) return false

        // Strictly reject all touch events in Pan/Zoom mode (never draw, never intercept)
        if (!interactionEnabled || isPanOrNonDrawingTool(ctrl, event)) {
            cancelActiveDrawingSessions(ctrl)
            parent?.requestDisallowInterceptTouchEvent(false)
            return false
        }

        // If gestures are disabled, pass 2+ finger touches straight through for pinch-zoom.
        // If gestures are enabled, let onTouchEvent observe 2-3 finger quick taps for Undo/Redo,
        // and only release to parent pinch-zoom if movement exceeds slop or >3 fingers touch.
        if (!gesturesEnabled && event.pointerCount >= 2) {
            cancelActiveDrawingSessions(ctrl)
            parent?.requestDisallowInterceptTouchEvent(false)
            return false
        }

        return super.dispatchTouchEvent(event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val ctrl = controller ?: return false
        if (width <= 0 || height <= 0) return false

        // Strictly return false immediately in Pan/Zoom or non-drawing modes
        if (!interactionEnabled || isPanOrNonDrawingTool(ctrl, event)) {
            cancelActiveDrawingSessions(ctrl)
            parent?.requestDisallowInterceptTouchEvent(false)
            return false
        }

        if (gesturesEnabled && handleMultiTapGestureEvent(event)) {
            invalidate()
            return true
        }

        // Only accept single-pointer drawing touches; if a 2nd finger lands after gesture disqualification,
        // cancel any stray dot and pass through so pinch-to-zoom runs smoothly.
        if (event.pointerCount >= 2) {
            cancelActiveDrawingSessions(ctrl, resetGesture = false)
            parent?.requestDisallowInterceptTouchEvent(false)
            return false
        }

        val actionMasked = event.actionMasked
        val actionIndex = event.actionIndex

        when (actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                startPointerSession(ctrl, event, actionIndex, event.getPointerId(actionIndex))
                invalidate()
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                cancelActiveDrawingSessions(ctrl, resetGesture = false)
                parent?.requestDisallowInterceptTouchEvent(false)
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                for (p in 0 until event.pointerCount) {
                    val session = activeSessions.get(event.getPointerId(p)) ?: continue
                    processPointerMove(ctrl, event, p, session)
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                finishPointerSession(ctrl, event.getPointerId(actionIndex))
                if (event.actionMasked == MotionEvent.ACTION_UP && activeSessions.size() == 0) {
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelActiveDrawingSessions(ctrl)
                invalidate()
            }
        }
        return true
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
                gestureDownX.clear()
                gestureDownY.clear()
                val pid = event.getPointerId(0)
                gestureDownX.put(pid, event.getX(0))
                gestureDownY.put(pid, event.getY(0))
                return false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (!gestureActive || gestureFired) return false
                // Track maxPointerCountThisGesture across every ACTION_POINTER_DOWN before ACTION_UP
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                gestureDownX.put(pid, event.getX(idx))
                gestureDownY.put(pid, event.getY(idx))
                maxPointerCountThisGesture = max(maxPointerCountThisGesture, event.pointerCount)
                if (maxPointerCountThisGesture >= 2 && activeSessions.size() > 0) {
                    cancelActiveDrawingSessions(controller, resetGesture = false)
                }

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
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!gestureActive || gestureDisqualified || gestureFired) return false
                if (maxPointerCountThisGesture >= 2) {
                    val slopPx = 48f * density
                    for (p in 0 until event.pointerCount) {
                        val pid = event.getPointerId(p)
                        val sx = gestureDownX.get(pid, event.getX(p))
                        val sy = gestureDownY.get(pid, event.getY(p))
                        if (hypot(event.getX(p) - sx, event.getY(p) - sy) > slopPx) {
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
                            if (controller?.undo() == true) onUndoTriggered?.invoke()
                        } else if (maxPointerCountThisGesture == 3) {
                            onThreeFingerRedo()
                        }
                    }
                }
                gestureActive = false
                maxPointerCountThisGesture = 0
                gestureDisqualified = false
                gestureFired = false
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
        val px = (event.getX(pointerIndex) - viewportPanX) / viewportScale
        val py = (event.getY(pointerIndex) - viewportPanY) / viewportScale
        val w = width.toFloat()
        val h = height.toFloat()
        val normX = (px / w).coerceIn(0f, 1f)
        val normY = (py / h).coerceIn(0f, 1f)
        val timeMs = event.eventTime

        val isPalm = isPalmPointer(event, pointerIndex)
        val isHardwareEraser = event.getToolType(pointerIndex) == MotionEvent.TOOL_TYPE_ERASER

        val mode: SessionMode
        val toolKind: StrokeToolKind
        val pxWidth: Float
        val palmRadius: Float

        if (isPalm) {
            mode = SessionMode.PALM_ERASE
            toolKind = StrokeToolKind.ERASER_PIXEL
            palmRadius = computePalmRadiusPx(event, pointerIndex)
            pxWidth = palmRadius * 2f
        } else if (isHardwareEraser) {
            mode = SessionMode.PIXEL_ERASE
            toolKind = StrokeToolKind.ERASER_PIXEL
            palmRadius = 0f
            pxWidth = ctrl.toolState.eraserThicknessDp * density
        } else {
            val state = ctrl.toolState
            when (state.selectedTool) {
                BoardTool.PEN -> {
                    if (state.penStyle == PenStyle.LASER_POINTER) {
                        mode = SessionMode.LASER
                        toolKind = StrokeToolKind.PEN_STANDARD
                        pxWidth = 5f * density
                    } else {
                        mode = SessionMode.INK
                        toolKind = ctrl.currentToolKindForDrawing()
                        pxWidth = ctrl.activeThicknessDp() * density
                    }
                }
                BoardTool.HIGHLIGHTER -> {
                    mode = SessionMode.INK
                    toolKind = StrokeToolKind.HIGHLIGHTER
                    pxWidth = ctrl.activeThicknessDp() * density
                }
                BoardTool.ERASER -> {
                    mode = if (state.eraserStyle == EraserStyle.STROKE) {
                        SessionMode.STROKE_ERASE
                    } else {
                        SessionMode.PIXEL_ERASE
                    }
                    toolKind = StrokeToolKind.ERASER_PIXEL
                    pxWidth = ctrl.activeThicknessDp() * density
                }
                BoardTool.SELECT, BoardTool.LASSO, BoardTool.PAN, BoardTool.SHAPE -> {
                    mode = SessionMode.INK
                    toolKind = StrokeToolKind.PEN_STANDARD
                    pxWidth = state.penThicknessDp * density
                }
            }
            palmRadius = 0f
        }

        if (mode == SessionMode.LASER) {
            val trail = mutableListOf(LaserNode(px, py, SystemClock.uptimeMillis(), ctrl.toolState.selectedColorArgb))
            laserTrails.add(trail)
            activeLaserByPointer.put(pointerId, trail)
            activeSessions.put(
                pointerId,
                ActiveSession(
                    id = UUID.randomUUID().toString(),
                    mode = mode,
                    toolKind = toolKind,
                    colorArgb = ctrl.toolState.selectedColorArgb,
                    normStrokeWidth = pxWidth * (REF_NORM_WIDTH / w),
                    pixelStrokeWidth = pxWidth,
                    downTimeMs = event.eventTime,
                    lastPxX = px,
                    lastPxY = py,
                    lastTimeMs = event.eventTime,
                ),
            )
            postInvalidateOnAnimation()
            return
        }

        val normWidth = pxWidth * (REF_NORM_WIDTH / w)
        val session = ActiveSession(
            id = UUID.randomUUID().toString(),
            mode = mode,
            toolKind = toolKind,
            colorArgb = ctrl.toolState.selectedColorArgb,
            normStrokeWidth = normWidth,
            pixelStrokeWidth = pxWidth,
            downTimeMs = event.eventTime,
            lastPxX = px,
            lastPxY = py,
            lastTimeMs = timeMs,
            palmRadiusPx = palmRadius,
        )
        session.normPoints.add(StrokePoint(normX, normY, 1f, timeMs))
        session.pixelPath.moveTo(px, py)
        activeSessions.put(pointerId, session)

        when (mode) {
            SessionMode.STROKE_ERASE -> {
                ctrl.beginStrokeEraseGesture()
                val normRadius = max(14f * density, pxWidth * 0.5f) / w
                ctrl.eraseIntersectingStrokes(normX, normY, normRadius)
            }
            SessionMode.PIXEL_ERASE, SessionMode.PALM_ERASE -> {
                staticInkBitmap?.let { bmp ->
                    val inkCanvas = staticInkCanvas ?: return@let
                    val sx = bmp.width.toFloat() / w.coerceAtLeast(1f)
                    val sy = bmp.height.toFloat() / h.coerceAtLeast(1f)
                    clearPaint.strokeWidth = pxWidth * sx
                    inkCanvas.drawPoint(px * sx, py * sy, clearPaint)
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
        val pointerId = event.getPointerId(pointerIndex)
        for (h in 0 until event.historySize) {
            val px = (event.getHistoricalX(pointerIndex, h) - viewportPanX) / viewportScale
            val py = (event.getHistoricalY(pointerIndex, h) - viewportPanY) / viewportScale
            appendMovePoint(
                ctrl,
                pointerId,
                session,
                px,
                py,
                event.getHistoricalEventTime(h),
            )
        }
        val currentPx = (event.getX(pointerIndex) - viewportPanX) / viewportScale
        val currentPy = (event.getY(pointerIndex) - viewportPanY) / viewportScale
        appendMovePoint(
            ctrl,
            pointerId,
            session,
            currentPx,
            currentPy,
            event.eventTime,
        )
    }

    private fun appendMovePoint(
        ctrl: BoardPaneController,
        pointerId: Int,
        session: ActiveSession,
        x: Float,
        y: Float,
        eventTimeMs: Long,
    ) {
        if (hypot(x - session.lastPxX, y - session.lastPxY) < 1f) return
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)

        when (session.mode) {
            SessionMode.LASER -> {
                activeLaserByPointer.get(pointerId)?.add(
                    LaserNode(x, y, SystemClock.uptimeMillis(), session.colorArgb)
                )
                session.lastPxX = x
                session.lastPxY = y
                postInvalidateOnAnimation()
            }
            SessionMode.STROKE_ERASE -> {
                val normRadius = max(14f * density, session.pixelStrokeWidth * 0.5f) / w
                val nx = (x / w).coerceIn(0f, 1f)
                val ny = (y / h).coerceIn(0f, 1f)
                ctrl.eraseIntersectingStrokes(nx, ny, normRadius)
                session.lastPxX = x
                session.lastPxY = y
            }
            SessionMode.PIXEL_ERASE, SessionMode.PALM_ERASE -> {
                staticInkBitmap?.let { bmp ->
                    val inkCanvas = staticInkCanvas ?: return@let
                    val sx = bmp.width.toFloat() / w.coerceAtLeast(1f)
                    val sy = bmp.height.toFloat() / h.coerceAtLeast(1f)
                    clearPaint.strokeWidth = session.pixelStrokeWidth * sx
                    inkCanvas.drawLine(session.lastPxX * sx, session.lastPxY * sy, x * sx, y * sy, clearPaint)
                }
                session.normPoints.add(StrokePoint((x / w).coerceIn(0f, 1f), (y / h).coerceIn(0f, 1f), 1f, eventTimeMs))
                session.lastPxX = x
                session.lastPxY = y
            }
            SessionMode.INK -> {
                val midX = (session.lastPxX + x) * 0.5f
                val midY = (session.lastPxY + y) * 0.5f
                session.pixelPath.quadTo(session.lastPxX, session.lastPxY, midX, midY)
                session.normPoints.add(StrokePoint((x / w).coerceIn(0f, 1f), (y / h).coerceIn(0f, 1f), 1f, eventTimeMs))
                session.lastPxX = x
                session.lastPxY = y
                session.lastTimeMs = eventTimeMs
            }
        }
    }

    private fun finishPointerSession(ctrl: BoardPaneController, pointerId: Int) {
        val session = activeSessions.get(pointerId) ?: return
        activeSessions.remove(pointerId)

        when (session.mode) {
            SessionMode.LASER -> {
                activeLaserByPointer.remove(pointerId)
                postInvalidateOnAnimation()
            }
            SessionMode.STROKE_ERASE -> {
                ctrl.endStrokeEraseGesture()
                onStrokeCommitted?.invoke()
            }
            SessionMode.PIXEL_ERASE, SessionMode.PALM_ERASE -> {
                if (session.normPoints.isNotEmpty()) {
                    ctrl.commitStroke(
                        StrokeData(
                            id = session.id,
                            colorArgb = 0x00000000L,
                            strokeWidth = session.normStrokeWidth,
                            toolKind = StrokeToolKind.ERASER_PIXEL,
                            points = session.normPoints.toList(),
                        )
                    )
                    onStrokeCommitted?.invoke()
                }
            }
            SessionMode.INK -> {
                if (session.normPoints.isNotEmpty()) {
                    // Strictly speed-based Scratch-Out to Erase (shared velocity detector)
                    val w = width.toFloat().coerceAtLeast(1f)
                    val h = height.toFloat().coerceAtLeast(1f)
                    if (scratchOutEnabled && session.toolKind != StrokeToolKind.HIGHLIGHTER && session.normPoints.size >= 10) {
                        val pxPoints = session.normPoints.map { pt ->
                            StrokePoint(pt.x * w, pt.y * h, pt.widthScale, pt.t)
                        }
                        if (ShapeRecognizer.isScratchOutGesture(pxPoints, density)) {
                            val normRadius = (16f * density) / w
                            if (ctrl.eraseStrokesAlongPath(session.normPoints, normRadius)) {
                                rebuildStaticBitmap()
                                invalidate()
                                onStrokeCommitted?.invoke()
                                return
                            }
                        }
                    }

                    val committed = StrokeData(
                        id = session.id,
                        colorArgb = session.colorArgb,
                        strokeWidth = session.normStrokeWidth,
                        toolKind = session.toolKind,
                        points = session.normPoints.toList(),
                    )
                    staticInkBitmap?.let { bmp ->
                        staticInkCanvas?.let { drawNormalizedStroke(it, committed, bmp.width.toFloat(), bmp.height.toFloat()) }
                    }
                    ctrl.commitStroke(committed)
                    onStrokeCommitted?.invoke()
                }
            }
        }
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
        val raw = if (majorPx > 0f) majorPx * 0.52f else 44f * density
        return raw.coerceIn(30f * density, 84f * density)
    }

    private fun onThreeFingerRedo() {
        if (controller?.redo() == true) {
            onRedoTriggered?.invoke()
        }
    }

    companion object {
        private const val REF_NORM_WIDTH = 400f
        private const val LASER_LIFETIME_MS = 1400L
        private const val GESTURE_CHORD_WINDOW_MS = 450L
        private const val GESTURE_MAX_TAP_DURATION_MS = 500L
        private const val MAX_INK_BITMAP_W = 1080
        private const val MAX_INK_BITMAP_H = 1440
    }
}
