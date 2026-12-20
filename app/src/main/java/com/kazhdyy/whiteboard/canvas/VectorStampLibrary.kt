package com.kazhdyy.whiteboard.canvas

import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import java.util.UUID
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class BoardShapePreset(val label: String) {
    LINE("Line"),
    ARROW("Arrow"),
    CIRCLE("Circle"),
    OVAL("Oval"),
    SQUARE("Square"),
    RECTANGLE("Rectangle"),
    TRIANGLE("Triangle"),
    RIGHT_TRIANGLE("Right Triangle"),
    PENTAGON("Pentagon"),
    CUBOID("Cube"),
    CYLINDER("Cylinder"),
    CONE("Cone"),
    SPHERE("Sphere"),
    PRISM("Prism"),
    VENN("Venn"),
}

object VectorStampLibrary {

    fun buildShapeStrokes(
        preset: BoardShapePreset,
        cx: Float,
        cy: Float,
        sizePx: Float,
        colorArgb: Long,
        strokeWidthPx: Float,
    ): List<StrokeData> {
        val half = sizePx * 0.5f
        val (hx, hy) = when (preset) {
            BoardShapePreset.RECTANGLE -> half to (half * 0.68f)
            BoardShapePreset.OVAL -> half to (half * 0.62f)
            BoardShapePreset.ARROW, BoardShapePreset.LINE -> half to 0f
            else -> half to half
        }
        return buildShapeStrokesInBounds(
            preset = preset,
            startX = cx - hx,
            startY = cy - hy,
            endX = cx + hx,
            endY = cy + hy,
            colorArgb = colorArgb,
            strokeWidthPx = strokeWidthPx,
        )
    }

    /**
     * Builds exact sharp-cornered geometric strokes inside the user's dragged region
     * from (startX, startY) to (endX, endY).
     */
    fun buildShapeStrokesInBounds(
        preset: BoardShapePreset,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        colorArgb: Long,
        strokeWidthPx: Float,
    ): List<StrokeData> {
        fun stroke(pts: List<StrokePoint>) = StrokeData(
            id = UUID.randomUUID().toString(),
            colorArgb = colorArgb,
            strokeWidth = strokeWidthPx,
            toolKind = StrokeToolKind.PEN_GEOMETRIC,
            points = pts,
        )

        val l = min(startX, endX)
        val t = min(startY, endY)
        val r = max(startX, endX)
        val b = max(startY, endY)
        val w = (r - l).coerceAtLeast(24f)
        val h = (b - t).coerceAtLeast(24f)
        val cx = (l + r) * 0.5f
        val cy = (t + b) * 0.5f

        return when (preset) {
            BoardShapePreset.LINE -> listOf(
                stroke(listOf(StrokePoint(startX, startY), StrokePoint(endX, endY)))
            )

            BoardShapePreset.ARROW -> {
                val dx = endX - startX
                val dy = endY - startY
                val len = hypot(dx, dy).coerceAtLeast(1f)
                val angle = atan2(dy.toDouble(), dx.toDouble())
                val headLen = (len * 0.24f).coerceIn(14f, 44f)
                val wing = 0.45
                val hx1 = endX - (headLen * cos(angle - wing)).toFloat()
                val hy1 = endY - (headLen * sin(angle - wing)).toFloat()
                val hx2 = endX - (headLen * cos(angle + wing)).toFloat()
                val hy2 = endY - (headLen * sin(angle + wing)).toFloat()
                listOf(
                    stroke(listOf(StrokePoint(startX, startY), StrokePoint(endX, endY))),
                    stroke(listOf(StrokePoint(hx1, hy1), StrokePoint(endX, endY), StrokePoint(hx2, hy2))),
                )
            }

            BoardShapePreset.CIRCLE -> {
                val side = max(w, h)
                val radius = side * 0.5f
                val scx = if (endX >= startX) startX + radius else startX - radius
                val scy = if (endY >= startY) startY + radius else startY - radius
                listOf(stroke(ShapeRecognizer.buildCirclePoints(scx, scy, radius)))
            }

            BoardShapePreset.OVAL -> listOf(
                stroke(ellipsePoints(cx, cy, w * 0.5f, h * 0.5f))
            )

            BoardShapePreset.SQUARE -> {
                val side = max(w, h)
                val sl = if (endX >= startX) startX else startX - side
                val st = if (endY >= startY) startY else startY - side
                val sr = sl + side
                val sb = st + side
                listOf(
                    stroke(
                        listOf(
                            StrokePoint(sl, st),
                            StrokePoint(sr, st),
                            StrokePoint(sr, sb),
                            StrokePoint(sl, sb),
                            StrokePoint(sl, st),
                        )
                    )
                )
            }

            BoardShapePreset.RECTANGLE -> listOf(
                stroke(
                    listOf(
                        StrokePoint(l, t),
                        StrokePoint(r, t),
                        StrokePoint(r, b),
                        StrokePoint(l, b),
                        StrokePoint(l, t),
                    )
                )
            )

            BoardShapePreset.TRIANGLE -> listOf(
                stroke(
                    listOf(
                        StrokePoint(cx, t),
                        StrokePoint(r, b),
                        StrokePoint(l, b),
                        StrokePoint(cx, t),
                    )
                )
            )

            BoardShapePreset.RIGHT_TRIANGLE -> listOf(
                stroke(
                    listOf(
                        StrokePoint(l, t),
                        StrokePoint(l, b),
                        StrokePoint(r, b),
                        StrokePoint(l, t),
                    )
                )
            )

            BoardShapePreset.PENTAGON -> {
                val rx = w * 0.5f
                val ry = h * 0.5f
                val pts = (0..5).map { idx ->
                    val a = -PI / 2.0 + (2.0 * PI * idx / 5.0)
                    StrokePoint(cx + (rx * cos(a)).toFloat(), cy + (ry * sin(a)).toFloat())
                }
                listOf(stroke(pts))
            }

            BoardShapePreset.CUBOID -> {
                val d = min(w, h) * 0.28f
                val fl = l
                val ft = t + d
                val fr = r - d
                val fb = b
                val f1 = StrokePoint(fl, ft)
                val f2 = StrokePoint(fr, ft)
                val f3 = StrokePoint(fr, fb)
                val f4 = StrokePoint(fl, fb)
                val b1 = StrokePoint(fl + d, t)
                val b2 = StrokePoint(r, t)
                val b3 = StrokePoint(r, fb - d)
                val b4 = StrokePoint(fl + d, fb - d)
                listOf(
                    stroke(listOf(f1, f2, f3, f4, f1)),
                    stroke(listOf(b1, b2, b3, b4, b1)),
                    stroke(listOf(f1, b1)),
                    stroke(listOf(f2, b2)),
                    stroke(listOf(f3, b3)),
                    stroke(listOf(f4, b4)),
                )
            }

            BoardShapePreset.CYLINDER -> {
                val rx = w * 0.5f
                val ry = (h * 0.16f).coerceIn(4f, rx * 0.5f)
                val topY = t + ry
                val botY = b - ry
                listOf(
                    stroke(runCatching { ellipsePoints(cx, topY, rx, ry) }.getOrDefault(listOf(StrokePoint(cx, topY)))),
                    stroke(runCatching { ellipsePoints(cx, botY, rx, ry) }.getOrDefault(listOf(StrokePoint(cx, botY)))),
                    stroke(listOf(StrokePoint(l, topY), StrokePoint(l, botY))),
                    stroke(listOf(StrokePoint(r, topY), StrokePoint(r, botY))),
                )
            }

            BoardShapePreset.CONE -> {
                val rx = w * 0.5f
                val ry = (h * 0.16f).coerceIn(4f, rx * 0.5f)
                val baseY = b - ry
                listOf(
                    stroke(runCatching { ellipsePoints(cx, baseY, rx, ry) }.getOrDefault(listOf(StrokePoint(cx, baseY)))),
                    stroke(listOf(StrokePoint(l, baseY), StrokePoint(cx, t), StrokePoint(r, baseY))),
                )
            }

            BoardShapePreset.SPHERE -> {
                val radius = min(w, h) * 0.5f
                listOf(
                    stroke(ShapeRecognizer.buildCirclePoints(cx, cy, radius)),
                    stroke(ellipsePoints(cx, cy, radius, radius * 0.30f)),
                )
            }

            BoardShapePreset.PRISM -> {
                val d = min(w, h) * 0.30f
                val ft = t + d * 0.7f
                val fr = r - d
                val f1 = StrokePoint((l + fr) * 0.5f, ft)
                val f2 = StrokePoint(fr, b)
                val f3 = StrokePoint(l, b)
                val b1 = StrokePoint(f1.x + d, t)
                val b2 = StrokePoint(r, b - d * 0.7f)
                val b3 = StrokePoint(l + d, b - d * 0.7f)
                listOf(
                    stroke(listOf(f1, f2, f3, f1)),
                    stroke(listOf(b1, b2, b3, b1)),
                    stroke(listOf(f1, b1)),
                    stroke(listOf(f2, b2)),
                    stroke(listOf(f3, b3)),
                )
            }

            BoardShapePreset.VENN -> {
                val radius = min(w * 0.34f, h * 0.5f)
                val sep = radius * 0.58f
                listOf(
                    stroke(ShapeRecognizer.buildCirclePoints(cx - sep, cy, radius)),
                    stroke(ShapeRecognizer.buildCirclePoints(cx + sep, cy, radius)),
                )
            }
        }
    }

    fun buildTableStrokes(
        rows: Int,
        cols: Int,
        cx: Float,
        cy: Float,
        totalW: Float,
        totalH: Float,
        colorArgb: Long,
        strokeWidthPx: Float,
    ): List<StrokeData> {
        val left = cx - totalW * 0.5f
        val top = cy - totalH * 0.5f
        val list = mutableListOf<StrokeData>()
        for (r in 0..rows) {
            val y = top + (totalH * r / rows)
            list.add(
                StrokeData(
                    id = UUID.randomUUID().toString(),
                    colorArgb = colorArgb,
                    strokeWidth = strokeWidthPx,
                    toolKind = StrokeToolKind.PEN_GEOMETRIC,
                    points = listOf(StrokePoint(left, y), StrokePoint(left + totalW, y)),
                )
            )
        }
        for (c in 0..cols) {
            val x = left + (totalW * c / cols)
            list.add(
                StrokeData(
                    id = UUID.randomUUID().toString(),
                    colorArgb = colorArgb,
                    strokeWidth = strokeWidthPx,
                    toolKind = StrokeToolKind.PEN_GEOMETRIC,
                    points = listOf(StrokePoint(x, top), StrokePoint(x, top + totalH)),
                )
            )
        }
        return list
    }

    fun buildCoordinateAxesAndGraphStrokes(
        equation: String?,
        cx: Float,
        cy: Float,
        axisHalfSpanPx: Float,
        axisColorArgb: Long,
        curveColorArgb: Long,
        strokeWidthPx: Float,
    ): List<StrokeData> {
        val result = mutableListOf<StrokeData>()
        result.add(
            StrokeData(
                id = UUID.randomUUID().toString(),
                colorArgb = axisColorArgb,
                strokeWidth = strokeWidthPx,
                toolKind = StrokeToolKind.PEN_GEOMETRIC,
                points = listOf(StrokePoint(cx - axisHalfSpanPx, cy), StrokePoint(cx + axisHalfSpanPx, cy)),
            )
        )
        result.add(
            StrokeData(
                id = UUID.randomUUID().toString(),
                colorArgb = axisColorArgb,
                strokeWidth = strokeWidthPx,
                toolKind = StrokeToolKind.PEN_GEOMETRIC,
                points = listOf(StrokePoint(cx, cy - axisHalfSpanPx), StrokePoint(cx, cy + axisHalfSpanPx)),
            )
        )
        val unitPx = axisHalfSpanPx / 6f
        for (i in -5..5) {
            if (i == 0) continue
            val tx = cx + i * unitPx
            val ty = cy - i * unitPx
            result.add(
                StrokeData(
                    id = UUID.randomUUID().toString(),
                    colorArgb = axisColorArgb,
                    strokeWidth = strokeWidthPx * 0.8f,
                    toolKind = StrokeToolKind.PEN_GEOMETRIC,
                    points = listOf(StrokePoint(tx, cy - 6f), StrokePoint(tx, cy + 6f)),
                )
            )
            result.add(
                StrokeData(
                    id = UUID.randomUUID().toString(),
                    colorArgb = axisColorArgb,
                    strokeWidth = strokeWidthPx * 0.8f,
                    toolKind = StrokeToolKind.PEN_GEOMETRIC,
                    points = listOf(StrokePoint(cx - 6f, ty), StrokePoint(cx + 6f, ty)),
                )
            )
        }

        if (!equation.isNullOrBlank()) {
            var currentSegment = mutableListOf<StrokePoint>()
            val steps = 120
            for (s in 0..steps) {
                val mathX = -6.0 + (12.0 * s / steps)
                val mathY = MathExpressionEvaluator.evaluate(equation, mathX)
                if (mathY != null && mathY in -6.5..6.5) {
                    val px = cx + (mathX * unitPx).toFloat()
                    val py = cy - (mathY * unitPx).toFloat()
                    currentSegment.add(StrokePoint(px, py))
                } else {
                    if (currentSegment.size >= 2) {
                        result.add(
                            StrokeData(
                                id = UUID.randomUUID().toString(),
                                colorArgb = curveColorArgb,
                                strokeWidth = strokeWidthPx * 1.35f,
                                points = currentSegment,
                            )
                        )
                    }
                    currentSegment = mutableListOf()
                }
            }
            if (currentSegment.size >= 2) {
                result.add(
                    StrokeData(
                        id = UUID.randomUUID().toString(),
                        colorArgb = curveColorArgb,
                        strokeWidth = strokeWidthPx * 1.35f,
                        points = currentSegment,
                    )
                )
            }
        }
        return result
    }

    private fun ellipsePoints(cx: Float, cy: Float, rx: Float, ry: Float, segments: Int = 48): List<StrokePoint> {
        return (0..segments).map { i ->
            val a = (2.0 * PI * i) / segments
            StrokePoint(cx + (rx * cos(a)).toFloat(), cy + (ry * sin(a)).toFloat())
        }
    }
}
