package com.kazhdyy.whiteboard.canvas

import com.kazhdyy.whiteboard.model.StrokePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object ShapeRecognizer {

    private const val RESAMPLE_COUNT = 48
    private const val CLOSED_RATIO_THRESHOLD = 0.28f
    private const val LINE_AVG_DIST_RATIO = 0.08f
    private const val RDP_PERIMETER_RATIO = 0.026f
    private const val MERGE_SHALLOW_TURN_DEG = 35.0
    private const val CIRCLE_STD_DEV_RATIO = 0.085f
    private const val CIRCLE_MIN_ASPECT = 0.72f
    private const val SQUARE_MIN_ASPECT = 0.82f
    private const val RECT_FILL_RATIO_THRESHOLD = 0.86f
    private const val AXIS_ALIGN_TILT_DEG = 12.0

    /**
     * Clean, polygon-first geometric shape classifier:
     * 1. Resamples stroke to 48 evenly spaced points (speed-invariant).
     * 2. Open shapes: checks Arrow (V/hook tip reversal) then Straight Line.
     * 3. Closed shapes: checks Triangles and Rectangles/Squares FIRST via RDP + corner merging
     *    + rectangularity fill-ratio sanity check, then Circle (stdDev/r < 0.085) / Ellipse only
     *    as a fallback so squares/rectangles never get misclassified as circles.
     */
    fun trySnapShape(points: List<StrokePoint>): List<StrokePoint>? {
        if (points.size < 6) return null

        val rawBounds = computeBounds(points)
        val rawPathLen = computePathLength(points)
        if (rawBounds.diag < 28f || rawPathLen < 28f) return null

        val resampled = resample(points, RESAMPLE_COUNT)
        val bounds = computeBounds(resampled)
        val width = bounds.width
        val height = bounds.height
        val diag = bounds.diag
        val perimeter = 2f * (width + height)
        if (diag < 24f) return null

        val first = resampled.first()
        val last = resampled.last()
        val endDist = hypot(last.x - first.x, last.y - first.y)
        val resampledPathLen = computePathLength(resampled)

        // Open vs Closed check (< 28% of diag AND long enough loop so open C/U letters never close)
        val isClosed = endDist < diag * CLOSED_RATIO_THRESHOLD && resampledPathLen >= diag * 1.75f

        if (!isClosed) {
            // Check Arrow first (sharp V/hook reversal in the last ~20-28% of stroke)
            tryRecognizeArrow(resampled, diag)?.let { return it }

            // Check Straight Line (avg perpendicular distance from start->end < 8% of stroke length)
            val strokeLen = computePathLength(resampled).coerceAtLeast(1f)
            if (endDist > diag * 0.45f) {
                var sumDist = 0f
                for (p in resampled) {
                    sumDist += perpendicularDist(p, first, last)
                }
                val avgDist = sumDist / resampled.size
                if (avgDist < strokeLen * LINE_AVG_DIST_RATIO) {
                    return listOf(
                        StrokePoint(first.x, first.y),
                        StrokePoint(last.x, last.y),
                    )
                }
            }
            return null
        }

        // --- CLOSED SHAPE CLASSIFICATION (Polygons FIRST!) ---
        val closedLoop = resampled.dropLast(1) + resampled.first()
        val epsilon = max(perimeter * RDP_PERIMETER_RATIO, diag * 0.03f)
        val rawSimplified = rdpSimplifyClosed(closedLoop, epsilon)
        val corners = mergeShallowCorners(rawSimplified, MERGE_SHALLOW_TURN_DEG)

        val bboxArea = (width * height).coerceAtLeast(1f)
        val polyArea = abs(polygonSignedArea(resampled))
        val fillRatio = polyArea / bboxArea

        val cx = (bounds.minX + bounds.maxX) * 0.5f
        val cy = (bounds.minY + bounds.maxY) * 0.5f
        var sumR = 0f
        for (p in resampled) {
            sumR += hypot(p.x - cx, p.y - cy)
        }
        val avgR = sumR / resampled.size
        var variance = 0f
        for (p in resampled) {
            val diff = hypot(p.x - cx, p.y - cy) - avgR
            variance += diff * diff
        }
        val stdDev = sqrt(variance / resampled.size)
        val radialCv = if (avgR > 0.001f) stdDev / avgR else 1f
        val aspect = min(width, height) / max(width, height).coerceAtLeast(1f)

        // Compute bounding-box edge error vs circle radial error so real hand-drawn circles
        // never get mistaken for squares/rectangles and vice versa.
        val avgBoxErr = computeNormalizedBoxEdgeError(resampled, bounds)
        val avgCircleErr = if (avgR > 0.001f) {
            resampled.sumOf { abs(hypot(it.x - cx, it.y - cy) - avgR).toDouble() }.toFloat() /
                (resampled.size * avgR)
        } else 1f
        val looksLikeCircle = avgR > 12f &&
            radialCv < CIRCLE_STD_DEV_RATIO &&
            aspect >= CIRCLE_MIN_ASPECT &&
            fillRatio in 0.65f..0.855f &&
            avgCircleErr < avgBoxErr * 1.08f

        // 1. Triangle (3 sharp corners)
        if (corners.size == 3 && fillRatio < 0.72f) {
            val snapped = maybeSnapRightTriangle(corners)
            return listOf(snapped[0], snapped[1], snapped[2], snapped[0])
        }

        // 2. Rectangle / Square (4 sharp corners with roughly 55°–135° interior angles)
        if (corners.size == 4 && hasRectangularCorners(corners)) {
            if (fillRatio >= 0.80f || avgBoxErr < avgCircleErr * 1.15f) {
                return buildSnappedQuad(corners, bounds)
            }
        }

        // 3. Rectangularity sanity check: a real circle fills ~0.785 (pi/4);
        //    straight-edged squares/rectangles fill ~0.90–1.0.
        if (fillRatio > RECT_FILL_RATIO_THRESHOLD) {
            return buildAxisAlignedBox(bounds)
        }

        // 4. Circle / Ellipse fallback after polygons
        if (looksLikeCircle) {
            return buildCirclePoints(cx, cy, avgR)
        }

        // Ellipse fallback: no sharp 3/4 corners, and points hug the ellipse equation closely
        val rx = width * 0.5f
        val ry = height * 0.5f
        if (rx > 10f && ry > 10f && fillRatio in 0.62f..0.86f) {
            var sumSqErr = 0f
            for (p in resampled) {
                val nx = (p.x - cx) / rx
                val ny = (p.y - cy) / ry
                val normR = hypot(nx, ny)
                val err = normR - 1f
                sumSqErr += err * err
            }
            val rmsErr = sqrt(sumSqErr / resampled.size)
            if (rmsErr < 0.14f) {
                return buildEllipsePoints(cx, cy, rx, ry)
            }
        }

        return null
    }

    /**
     * Detects FAST back-and-forth scribble motions intended as Scratch-Out to Erase.
     * Strictly speed-gated using StrokePoint timestamps so slow zig-zags, hatching,
     * study marks, and letters (M/W/Z) never trigger erasure.
     */
    fun isScratchOutGesture(
        points: List<StrokePoint>,
        density: Float = 1f,
    ): Boolean {
        if (points.size < 16) return false

        val firstT = points.first().t
        val lastT = points.last().t
        val totalDurationMs = lastT - firstT
        // Hard gate: require real timestamps within a crisp rapid-scribble window (180ms–1200ms)
        if (firstT <= 0L && lastT <= 0L) return false
        if (totalDurationMs < 180L || totalDurationMs > 1200L) return false

        val safeDensity = density.coerceAtLeast(0.75f)
        val bounds = computeBounds(points)
        val pathLen = computePathLength(points)
        // Require a tight scribbled bounding box with substantial back-and-forth path length
        if (bounds.diag < 36f * safeDensity || pathLen < bounds.diag * 3.0f) {
            return false
        }

        // Count significant direction reversals along X or Y (ignore cursive loops/micro-curves)
        // and collect real per-segment speeds across reversal segments.
        val minStep = 6f * safeDensity
        var reversalsX = 0
        var reversalsY = 0
        var lastDirX = 0
        var lastDirY = 0
        val reversalSegmentSpeeds = mutableListOf<Float>()
        var lastReversalIndex = 0
        var segmentDistAccum = 0f
        var segmentTimeAccum = 0L

        for (i in 1 until points.size) {
            val dx = points[i].x - points[i - 1].x
            val dy = points[i].y - points[i - 1].y
            val dist = hypot(dx, dy)
            val dtMs = max(points[i].t - points[i - 1].t, 1L)
            segmentDistAccum += dist
            segmentTimeAccum += dtMs

            var reversed = false
            if (abs(dx) > minStep) {
                val dir = if (dx > 0f) 1 else -1
                if (lastDirX != 0 && dir != lastDirX) {
                    reversalsX++
                    reversed = true
                }
                lastDirX = dir
            }
            if (abs(dy) > minStep) {
                val dir = if (dy > 0f) 1 else -1
                if (lastDirY != 0 && dir != lastDirY) {
                    reversalsY++
                    reversed = true
                }
                lastDirY = dir
            }
            if (reversed && i > lastReversalIndex) {
                val segSpeed = segmentDistAccum / max(segmentTimeAccum, 1L).toFloat()
                reversalSegmentSpeeds.add(segSpeed)
                lastReversalIndex = i
                segmentDistAccum = 0f
                segmentTimeAccum = 0L
            }
        }

        // Require at least 5 tight direction reversals along the dominant axis
        val maxReversals = max(reversalsX, reversalsY)
        if (maxReversals < 5 || reversalSegmentSpeeds.size < 5) return false

        // Real speed across reversal segments (px/ms)
        val avgReversalSpeedPxPerMs = reversalSegmentSpeeds.average().toFloat()
        val overallAvgSpeedPxPerMs = pathLen / totalDurationMs.toFloat()

        // Hard gate: require brisk deliberate scribbling (>= 2.2f px/ms average reversal speed)
        val minSpeedPxPerMs = 2.2f
        if (avgReversalSpeedPxPerMs < minSpeedPxPerMs) return false
        if (overallAvgSpeedPxPerMs < minSpeedPxPerMs * 0.85f) return false

        return true
    }

    fun pointInPolygon(px: Float, py: Float, polygon: List<StrokePoint>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val xi = polygon[i].x
            val yi = polygon[i].y
            val xj = polygon[j].x
            val yj = polygon[j].y
            val intersect = ((yi > py) != (yj > py)) &&
                (px < (xj - xi) * (py - yi) / ((yj - yi).takeIf { abs(it) > 0.0001f } ?: 0.0001f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    fun buildCirclePoints(cx: Float, cy: Float, radius: Float, segments: Int = 48): List<StrokePoint> {
        val pts = ArrayList<StrokePoint>(segments + 1)
        for (i in 0..segments) {
            val angle = (2.0 * PI * i) / segments
            pts.add(
                StrokePoint(
                    x = cx + (radius * cos(angle)).toFloat(),
                    y = cy + (radius * sin(angle)).toFloat(),
                )
            )
        }
        return pts
    }

    fun buildEllipsePoints(cx: Float, cy: Float, rx: Float, ry: Float, segments: Int = 48): List<StrokePoint> {
        val pts = ArrayList<StrokePoint>(segments + 1)
        for (i in 0..segments) {
            val angle = (2.0 * PI * i) / segments
            pts.add(
                StrokePoint(
                    x = cx + (rx * cos(angle)).toFloat(),
                    y = cy + (ry * sin(angle)).toFloat(),
                )
            )
        }
        return pts
    }

    private fun tryRecognizeArrow(resampled: List<StrokePoint>, diag: Float): List<StrokePoint>? {
        if (resampled.size < 16) return null
        val n = resampled.size
        val start = resampled.first()
        // Locate the farthest point from start in the last ~35% (arrow tip)
        val searchStart = (n * 0.58f).toInt()
        var tipIdx = searchStart
        var maxDist = -1f
        for (i in searchStart until n - 2) {
            val d = hypot(resampled[i].x - start.x, resampled[i].y - start.y)
            if (d > maxDist) {
                maxDist = d
                tipIdx = i
            }
        }
        val tip = resampled[tipIdx]
        val end = resampled.last()
        val shaftLen = hypot(tip.x - start.x, tip.y - start.y)
        if (shaftLen < diag * 0.48f) return null

        // Verify the shaft portion (0..tipIdx) is fairly straight
        var sumShaftErr = 0f
        for (i in 0..tipIdx) {
            sumShaftErr += perpendicularDist(resampled[i], start, tip)
        }
        if (sumShaftErr / (tipIdx + 1) > shaftLen * 0.09f) return null

        // Verify the tail after the tip forms a sharp V/hook reversal (tipIdx..last)
        val tailLen = hypot(end.x - tip.x, end.y - tip.y)
        if (tailLen < shaftLen * 0.12f || tailLen > shaftLen * 0.55f) return null

        val angle = turnAngleDeg(start, tip, end)
        // Sharp reversal back toward shaft: turn angle roughly 105°..175°
        if (angle < 105.0 || angle > 175.0) return null

        // Build clean crisp arrow (shaft + both wings in one continuous polyline)
        val headSize = (shaftLen * 0.22f).coerceIn(14f, 44f)
        val dir = atan2((tip.y - start.y).toDouble(), (tip.x - start.x).toDouble())
        val wing1 = StrokePoint(
            x = tip.x - (headSize * cos(dir - 0.52)).toFloat(),
            y = tip.y - (headSize * sin(dir - 0.52)).toFloat(),
        )
        val wing2 = StrokePoint(
            x = tip.x - (headSize * cos(dir + 0.52)).toFloat(),
            y = tip.y - (headSize * sin(dir + 0.52)).toFloat(),
        )
        return listOf(start, tip, wing1, tip, wing2)
    }

    private fun hasRectangularCorners(corners: List<StrokePoint>): Boolean {
        if (corners.size != 4) return false
        for (i in 0 until 4) {
            val prev = corners[(i + 3) % 4]
            val curr = corners[i]
            val next = corners[(i + 1) % 4]
            val interior = interiorAngleDeg(prev, curr, next)
            if (interior < 55.0 || interior > 135.0) return false
        }
        return true
    }

    private fun maybeSnapRightTriangle(corners: List<StrokePoint>): List<StrokePoint> {
        if (corners.size != 3) return corners
        for (i in 0 until 3) {
            val prev = corners[(i + 2) % 3]
            val curr = corners[i]
            val next = corners[(i + 1) % 3]
            val interior = interiorAngleDeg(prev, curr, next)
            if (interior in 75.0..105.0) {
                // Project `next` onto the line perpendicular to `(prev - curr)` passing through `curr`
                val vx = prev.x - curr.x
                val vy = prev.y - curr.y
                val vLen = hypot(vx, vy).coerceAtLeast(1f)
                val px = -vy / vLen
                val py = vx / vLen
                val projLen = (next.x - curr.x) * px + (next.y - curr.y) * py
                val snappedNext = StrokePoint(curr.x + px * projLen, curr.y + py * projLen)
                val out = corners.toMutableList()
                out[(i + 1) % 3] = snappedNext
                return out
            }
        }
        return corners
    }

    private fun buildSnappedQuad(corners: List<StrokePoint>, bounds: Bounds): List<StrokePoint> {
        // Check dominant edge tilt relative to X/Y axes
        var minTilt = 90.0
        for (i in 0 until 4) {
            val a = corners[i]
            val b = corners[(i + 1) % 4]
            val ang = abs(atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble()) * 180.0 / PI)
            val mod90 = ang % 90.0
            val tilt = min(mod90, 90.0 - mod90)
            if (tilt < minTilt) minTilt = tilt
        }

        return if (minTilt < AXIS_ALIGN_TILT_DEG) {
            buildAxisAlignedBox(bounds)
        } else {
            // Preserve slight intentional rotation as a clean rectangle
            val c = corners
            listOf(c[0], c[1], c[2], c[3], c[0])
        }
    }

    private fun buildAxisAlignedBox(bounds: Bounds): List<StrokePoint> {
        val w = bounds.width
        val h = bounds.height
        val aspect = min(w, h) / max(w, h).coerceAtLeast(1f)
        val cx = (bounds.minX + bounds.maxX) * 0.5f
        val cy = (bounds.minY + bounds.maxY) * 0.5f
        val finalW: Float
        val finalH: Float
        if (aspect >= SQUARE_MIN_ASPECT) {
            val side = (w + h) * 0.5f
            finalW = side
            finalH = side
        } else {
            finalW = w
            finalH = h
        }
        val l = cx - finalW * 0.5f
        val r = cx + finalW * 0.5f
        val t = cy - finalH * 0.5f
        val b = cy + finalH * 0.5f
        return listOf(
            StrokePoint(l, t),
            StrokePoint(r, t),
            StrokePoint(r, b),
            StrokePoint(l, b),
            StrokePoint(l, t),
        )
    }

    private fun resample(points: List<StrokePoint>, count: Int): List<StrokePoint> {
        if (points.size <= 1) return points
        val totalLen = computePathLength(points)
        if (totalLen <= 0.001f) return points

        val interval = totalLen / (count - 1).coerceAtLeast(1)
        val result = ArrayList<StrokePoint>(count)
        result.add(points.first())

        var accum = 0f
        var i = 1
        var prev = points[0]
        while (i < points.size && result.size < count - 1) {
            val curr = points[i]
            val segLen = hypot(curr.x - prev.x, curr.y - prev.y)
            if (accum + segLen >= interval && segLen > 0.0001f) {
                val ratio = (interval - accum) / segLen
                val nx = prev.x + ratio * (curr.x - prev.x)
                val ny = prev.y + ratio * (curr.y - prev.y)
                val np = StrokePoint(nx, ny)
                result.add(np)
                prev = np
                accum = 0f
            } else {
                accum += segLen
                prev = curr
                i++
            }
        }
        result.add(points.last())
        return result
    }

    private fun rdpSimplifyClosed(points: List<StrokePoint>, epsilon: Float): List<StrokePoint> {
        if (points.size < 4) return points
        // Split at point farthest from start so RDP doesn't collapse a closed loop into 2 points
        val start = points.first()
        var splitIdx = points.size / 2
        var maxDist = -1f
        for (i in 1 until points.lastIndex) {
            val d = hypot(points[i].x - start.x, points[i].y - start.y)
            if (d > maxDist) {
                maxDist = d
                splitIdx = i
            }
        }
        val firstHalf = rdpSimplify(points.subList(0, splitIdx + 1), epsilon)
        val secondHalf = rdpSimplify(points.subList(splitIdx, points.size), epsilon)
        val merged = (firstHalf.dropLast(1) + secondHalf.dropLast(1)).toMutableList()
        return merged
    }

    private fun mergeShallowCorners(vertices: List<StrokePoint>, minTurnDeg: Double): List<StrokePoint> {
        if (vertices.size <= 3) return vertices
        val list = vertices.toMutableList()
        var changed = true
        while (changed && list.size > 3) {
            changed = false
            var i = 0
            while (i < list.size && list.size > 3) {
                val prev = list[(i + list.size - 1) % list.size]
                val curr = list[i]
                val next = list[(i + 1) % list.size]
                val turn = turnAngleDeg(prev, curr, next)
                if (turn < minTurnDeg) {
                    list.removeAt(i)
                    changed = true
                } else {
                    i++
                }
            }
        }
        return list
    }

    private fun turnAngleDeg(prev: StrokePoint, curr: StrokePoint, next: StrokePoint): Double {
        val v1x = (curr.x - prev.x).toDouble()
        val v1y = (curr.y - prev.y).toDouble()
        val v2x = (next.x - curr.x).toDouble()
        val v2y = (next.y - curr.y).toDouble()
        val m1 = hypot(v1x, v1y)
        val m2 = hypot(v2x, v2y)
        if (m1 < 0.001 || m2 < 0.001) return 0.0
        val dot = ((v1x * v2x + v1y * v2y) / (m1 * m2)).coerceIn(-1.0, 1.0)
        return acos(dot) * 180.0 / PI
    }

    private fun interiorAngleDeg(prev: StrokePoint, curr: StrokePoint, next: StrokePoint): Double =
        180.0 - turnAngleDeg(prev, curr, next)

    private fun polygonSignedArea(points: List<StrokePoint>): Float {
        if (points.size < 3) return 0f
        var sum = 0f
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            sum += a.x * b.y - b.x * a.y
        }
        return sum * 0.5f
    }

    private fun rdpSimplify(points: List<StrokePoint>, epsilon: Float): List<StrokePoint> {
        if (points.size < 3) return points
        var maxDist = 0f
        var index = 0
        val start = points.first()
        val end = points.last()

        for (i in 1 until points.lastIndex) {
            val d = perpendicularDist(points[i], start, end)
            if (d > maxDist) {
                maxDist = d
                index = i
            }
        }

        return if (maxDist > epsilon) {
            val left = rdpSimplify(points.subList(0, index + 1), epsilon)
            val right = rdpSimplify(points.subList(index, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(start, end)
        }
    }

    private fun perpendicularDist(p: StrokePoint, a: StrokePoint, b: StrokePoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val mag = hypot(dx, dy)
        if (mag < 0.0001f) return hypot(p.x - a.x, p.y - a.y)
        return abs(dy * p.x - dx * p.y + b.x * a.y - b.y * a.x) / mag
    }

    private fun computeNormalizedBoxEdgeError(points: List<StrokePoint>, bounds: Bounds): Float {
        val norm = (min(bounds.width, bounds.height) * 0.5f).coerceAtLeast(1f)
        var sum = 0f
        for (p in points) {
            val dLeft = abs(p.x - bounds.minX)
            val dRight = abs(bounds.maxX - p.x)
            val dTop = abs(p.y - bounds.minY)
            val dBottom = abs(bounds.maxY - p.y)
            sum += min(min(dLeft, dRight), min(dTop, dBottom)) / norm
        }
        return sum / points.size.coerceAtLeast(1)
    }

    private fun computePathLength(points: List<StrokePoint>): Float {
        var len = 0f
        for (i in 1 until points.size) {
            len += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return len
    }

    private data class Bounds(
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float,
    ) {
        val width: Float get() = maxX - minX
        val height: Float get() = maxY - minY
        val diag: Float get() = hypot(width, height)
    }

    private fun computeBounds(points: List<StrokePoint>): Bounds {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        return Bounds(minX, minY, maxX, maxY)
    }
}
