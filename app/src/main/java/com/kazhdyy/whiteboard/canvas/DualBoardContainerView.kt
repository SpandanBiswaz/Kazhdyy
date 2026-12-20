package com.kazhdyy.whiteboard.canvas

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.SparseIntArray
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import android.widget.FrameLayout

/**
 * Single multi-touch router that hosts Left and Right WhiteboardCanvasView panes side by side.
 *
 * Solves Android/Compose's single-view pointer locking bug: when Finger/Stylus A writes on the
 * Left board and Finger/Stylus B writes on the Right board simultaneously, each pointerId is
 * independently routed to its own pane in exact local coordinates with zero bleed or offset.
 */
class DualBoardContainerView(context: Context) : FrameLayout(context) {

    val leftView = WhiteboardCanvasView(context)
    val rightView = WhiteboardCanvasView(context)

    private val density = resources.displayMetrics.density
    private val dividerWidthPx = (3f * density).coerceAtLeast(2f)
    private val dividerGlowPx = (10f * density)

    private val dividerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(100, 116, 139)
        strokeWidth = dividerWidthPx
    }
    private val dividerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(65, 59, 130, 246)
    }

    private val pointerPaneMap = SparseIntArray() // pointerId -> PANE_LEFT / PANE_RIGHT
    private var leftDownTime = 0L
    private var rightDownTime = 0L
    private var leftHadActive = false
    private var rightHadActive = false

    init {
        setWillNotDraw(false)
        isMotionEventSplittingEnabled = true
        addView(leftView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(rightView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val w = right - left
        val h = bottom - top
        val half = w / 2
        val gapHalf = (dividerWidthPx * 0.5f).toInt()
        leftView.layout(0, 0, (half - gapHalf).coerceAtLeast(1), h)
        rightView.layout((half + gapHalf).coerceAtMost(w - 1), 0, w, h)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val cx = width * 0.5f
        canvas.drawRect(cx - dividerGlowPx * 0.5f, 0f, cx + dividerGlowPx * 0.5f, height.toFloat(), dividerGlowPaint)
        canvas.drawLine(cx, 0f, cx, height.toFloat(), dividerLinePaint)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val actionMasked = ev.actionMasked
        val actionIndex = ev.actionIndex
        val splitX = width * 0.5f
        val rightOffsetX = rightView.left.toFloat()

        when (actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointerPaneMap.clear()
                leftHadActive = false
                rightHadActive = false
                val pid = ev.getPointerId(0)
                val pane = if (ev.getX(0) < splitX) PANE_LEFT else PANE_RIGHT
                pointerPaneMap.put(pid, pane)
                if (pane == PANE_LEFT) {
                    leftDownTime = ev.eventTime
                    leftHadActive = true
                    dispatchFiltered(ev, PANE_LEFT, MotionEvent.ACTION_DOWN, 0, 0f, leftDownTime)
                } else {
                    rightDownTime = ev.eventTime
                    rightHadActive = true
                    dispatchFiltered(ev, PANE_RIGHT, MotionEvent.ACTION_DOWN, 0, -rightOffsetX, rightDownTime)
                }
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                val pid = ev.getPointerId(actionIndex)
                val pane = if (ev.getX(actionIndex) < splitX) PANE_LEFT else PANE_RIGHT
                pointerPaneMap.put(pid, pane)
                val isFirstForPane = (pane == PANE_LEFT && !leftHadActive) || (pane == PANE_RIGHT && !rightHadActive)
                if (pane == PANE_LEFT) {
                    if (isFirstForPane) {
                        leftDownTime = ev.eventTime
                        leftHadActive = true
                        dispatchFiltered(ev, PANE_LEFT, MotionEvent.ACTION_DOWN, pid, 0f, leftDownTime)
                    } else {
                        dispatchFiltered(ev, PANE_LEFT, MotionEvent.ACTION_POINTER_DOWN, pid, 0f, leftDownTime)
                    }
                } else {
                    if (isFirstForPane) {
                        rightDownTime = ev.eventTime
                        rightHadActive = true
                        dispatchFiltered(ev, PANE_RIGHT, MotionEvent.ACTION_DOWN, pid, -rightOffsetX, rightDownTime)
                    } else {
                        dispatchFiltered(ev, PANE_RIGHT, MotionEvent.ACTION_POINTER_DOWN, pid, -rightOffsetX, rightDownTime)
                    }
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (leftHadActive) {
                    dispatchFiltered(ev, PANE_LEFT, MotionEvent.ACTION_MOVE, -1, 0f, leftDownTime)
                }
                if (rightHadActive) {
                    dispatchFiltered(ev, PANE_RIGHT, MotionEvent.ACTION_MOVE, -1, -rightOffsetX, rightDownTime)
                }
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val pid = ev.getPointerId(actionIndex)
                val pane = pointerPaneMap.get(pid, PANE_LEFT)
                val countBefore = countPointersForPane(ev, pane)
                val targetAction = if (countBefore <= 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP
                if (pane == PANE_LEFT) {
                    dispatchFiltered(ev, PANE_LEFT, targetAction, pid, 0f, leftDownTime)
                    if (countBefore <= 1) leftHadActive = false
                } else {
                    dispatchFiltered(ev, PANE_RIGHT, targetAction, pid, -rightOffsetX, rightDownTime)
                    if (countBefore <= 1) rightHadActive = false
                }
                pointerPaneMap.delete(pid)
                return true
            }

            MotionEvent.ACTION_UP -> {
                val pid = ev.getPointerId(0)
                val pane = pointerPaneMap.get(pid, PANE_LEFT)
                if (pane == PANE_LEFT && leftHadActive) {
                    dispatchFiltered(ev, PANE_LEFT, MotionEvent.ACTION_UP, pid, 0f, leftDownTime)
                } else if (pane == PANE_RIGHT && rightHadActive) {
                    dispatchFiltered(ev, PANE_RIGHT, MotionEvent.ACTION_UP, pid, -rightOffsetX, rightDownTime)
                }
                pointerPaneMap.clear()
                leftHadActive = false
                rightHadActive = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                if (leftHadActive) {
                    dispatchFiltered(ev, PANE_LEFT, MotionEvent.ACTION_CANCEL, -1, 0f, leftDownTime)
                }
                if (rightHadActive) {
                    dispatchFiltered(ev, PANE_RIGHT, MotionEvent.ACTION_CANCEL, -1, -rightOffsetX, rightDownTime)
                }
                pointerPaneMap.clear()
                leftHadActive = false
                rightHadActive = false
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun countPointersForPane(ev: MotionEvent, pane: Int): Int {
        var count = 0
        for (i in 0 until ev.pointerCount) {
            val pid = ev.getPointerId(i)
            if (pointerPaneMap.get(pid, PANE_LEFT) == pane) count++
        }
        return count
    }

    private fun dispatchFiltered(
        src: MotionEvent,
        targetPane: Int,
        actionBase: Int,
        actionPointerId: Int,
        offsetX: Float,
        downTime: Long,
    ) {
        val indices = mutableListOf<Int>()
        for (i in 0 until src.pointerCount) {
            val pid = src.getPointerId(i)
            if (pointerPaneMap.get(pid, PANE_LEFT) == targetPane) {
                indices.add(i)
            }
        }
        if (indices.isEmpty()) return

        val count = indices.size
        val props = Array(count) { PointerProperties() }
        val coords = Array(count) { PointerCoords() }
        var actionIdxInFiltered = 0

        for (outIdx in indices.indices) {
            val srcIdx = indices[outIdx]
            src.getPointerProperties(srcIdx, props[outIdx])
            src.getPointerCoords(srcIdx, coords[outIdx])
            coords[outIdx].x += offsetX
            if (props[outIdx].id == actionPointerId) {
                actionIdxInFiltered = outIdx
            }
        }

        val action = when (actionBase) {
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP ->
                actionBase or (actionIdxInFiltered shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            else -> actionBase
        }

        val cloned = MotionEvent.obtain(
            downTime,
            src.eventTime,
            action,
            count,
            props,
            coords,
            src.metaState,
            src.buttonState,
            src.xPrecision,
            src.yPrecision,
            src.deviceId,
            src.edgeFlags,
            src.source,
            src.flags,
        )
        try {
            val targetView = if (targetPane == PANE_LEFT) leftView else rightView
            targetView.onTouchEvent(cloned)
        } finally {
            cloned.recycle()
        }
    }

    companion object {
        private const val PANE_LEFT = 0
        private const val PANE_RIGHT = 1
    }
}
