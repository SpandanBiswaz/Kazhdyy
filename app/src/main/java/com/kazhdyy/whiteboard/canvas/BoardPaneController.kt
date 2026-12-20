package com.kazhdyy.whiteboard.canvas

import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import java.util.UUID
import kotlin.math.hypot

enum class BoardTool {
    SELECT,
    PEN,
    HIGHLIGHTER,
    ERASER,
    LASSO,
    PAN,
    SHAPE,
}

enum class PenStyle {
    STANDARD,
    MARKER,
    FOUNTAIN,
    LASER_POINTER,
}

enum class EraserStyle {
    STROKE,
    PIXEL,
}

enum class PalmEraseSensitivity(val label: String) {
    OFF("Off"),
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
}

data class IndexedStroke(
    val index: Int,
    val stroke: StrokeData,
)

sealed interface UndoEntry {
    data class AddStroke(val stroke: StrokeData) : UndoEntry
    data class AddBatch(val strokes: List<StrokeData>) : UndoEntry
    data class RemoveStrokes(val removed: List<IndexedStroke>) : UndoEntry
    data class ReplaceSnapshot(
        val before: List<StrokeData>,
        val after: List<StrokeData>,
    ) : UndoEntry
    data class ConvertToText(
        val removed: List<IndexedStroke>,
        val textItemId: String,
    ) : UndoEntry
}

data class PaneToolState(
    val selectedTool: BoardTool = BoardTool.PEN,
    val penStyle: PenStyle = PenStyle.STANDARD,
    val eraserStyle: EraserStyle = EraserStyle.STROKE,
    val shapePreset: BoardShapePreset = BoardShapePreset.SQUARE,
    val selectedColorArgb: Long = 0xFFF8FAFC,
    val penThicknessDp: Float = 4f,
    val highlighterThicknessDp: Float = 22f,
    val eraserThicknessDp: Float = 28f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val strokeCount: Int = 0,
    val hasLassoSelection: Boolean = false,
)

/**
 * Pure Kotlin state & history controller for one independent whiteboard pane.
 * In Dual Writing Mode, the Left Board and Right Board each own their own instance.
 */
class BoardPaneController(
    initialStrokes: List<StrokeData> = emptyList(),
    initialColorArgb: Long = 0xFFF8FAFC,
) {
    private val _strokes = ArrayList<StrokeData>(initialStrokes)
    private val undoStack = ArrayDeque<UndoEntry>()
    private val redoStack = ArrayDeque<UndoEntry>()

    private var pendingEraseBuffer: MutableList<IndexedStroke>? = null
    private var selectedStrokeIds = LinkedHashSet<String>()
    private var preTransformSnapshot: List<StrokeData>? = null

    var toolState: PaneToolState = PaneToolState(
        selectedColorArgb = initialColorArgb,
        strokeCount = _strokes.size,
    )
        private set

    val strokes: List<StrokeData>
        get() = _strokes

    val lassoSelectedIds: Set<String>
        get() = selectedStrokeIds

    var onChanged: (() -> Unit)? = null
    var onNeedsFullBitmapRebuild: (() -> Unit)? = null
    var onUndoConvertedText: ((textItemId: String) -> Unit)? = null
    var onRedoConvertedText: ((textItemId: String) -> Unit)? = null

    fun selectTool(tool: BoardTool) {
        if (toolState.selectedTool == tool) return
        if (tool != BoardTool.LASSO && tool != BoardTool.SELECT) {
            selectedStrokeIds.clear()
        }
        toolState = toolState.copy(
            selectedTool = tool,
            hasLassoSelection = selectedStrokeIds.isNotEmpty(),
        )
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
    }

    fun selectPenStyle(style: PenStyle) {
        selectedStrokeIds.clear()
        toolState = toolState.copy(
            selectedTool = BoardTool.PEN,
            penStyle = style,
            hasLassoSelection = false,
        )
        onChanged?.invoke()
    }

    fun selectEraserStyle(style: EraserStyle) {
        selectedStrokeIds.clear()
        toolState = toolState.copy(
            selectedTool = BoardTool.ERASER,
            eraserStyle = style,
            hasLassoSelection = false,
        )
        onChanged?.invoke()
    }

    fun selectShapeTool(preset: BoardShapePreset) {
        selectedStrokeIds.clear()
        toolState = toolState.copy(
            selectedTool = BoardTool.SHAPE,
            shapePreset = preset,
            hasLassoSelection = false,
        )
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
    }

    fun selectColor(colorArgb: Long) {
        val nextTool = if (toolState.selectedTool == BoardTool.ERASER || toolState.selectedTool == BoardTool.LASSO || toolState.selectedTool == BoardTool.SELECT || toolState.selectedTool == BoardTool.PAN) {
            BoardTool.PEN
        } else {
            toolState.selectedTool
        }
        val nextPenStyle = if (nextTool == BoardTool.PEN && toolState.penStyle == PenStyle.LASER_POINTER) {
            PenStyle.STANDARD
        } else {
            toolState.penStyle
        }
        selectedStrokeIds.clear()
        toolState = toolState.copy(
            selectedTool = nextTool,
            penStyle = nextPenStyle,
            selectedColorArgb = colorArgb,
            hasLassoSelection = false,
        )
        onChanged?.invoke()
    }

    fun setThicknessDp(dp: Float) {
        toolState = when (toolState.selectedTool) {
            BoardTool.PEN, BoardTool.SHAPE -> toolState.copy(penThicknessDp = dp)
            BoardTool.HIGHLIGHTER -> toolState.copy(highlighterThicknessDp = dp)
            BoardTool.ERASER -> toolState.copy(eraserThicknessDp = dp)
            BoardTool.SELECT, BoardTool.LASSO, BoardTool.PAN -> toolState
        }
        onChanged?.invoke()
    }

    fun activeThicknessDp(): Float = when (toolState.selectedTool) {
        BoardTool.PEN -> when (toolState.penStyle) {
            PenStyle.MARKER -> (toolState.penThicknessDp * 1.9f).coerceAtLeast(8f)
            PenStyle.FOUNTAIN -> (toolState.penThicknessDp * 1.25f).coerceAtLeast(4f)
            PenStyle.STANDARD, PenStyle.LASER_POINTER -> toolState.penThicknessDp
        }
        BoardTool.HIGHLIGHTER -> toolState.highlighterThicknessDp
        BoardTool.ERASER -> toolState.eraserThicknessDp
        BoardTool.SELECT, BoardTool.LASSO, BoardTool.PAN -> 2f
        BoardTool.SHAPE -> toolState.penThicknessDp
    }

    fun commitStroke(stroke: StrokeData) {
        if (stroke.points.isEmpty()) return
        _strokes.add(stroke)
        pushUndo(UndoEntry.AddStroke(stroke))
        syncCounters()
        onChanged?.invoke()
    }

    fun commitStrokeBatch(newStrokes: List<StrokeData>) {
        val valid = newStrokes.filter { it.points.isNotEmpty() }
        if (valid.isEmpty()) return
        _strokes.addAll(valid)
        pushUndo(UndoEntry.AddBatch(valid))
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
    }

    fun beginStrokeEraseGesture() {
        pendingEraseBuffer = mutableListOf()
    }

    fun eraseIntersectingStrokes(x: Float, y: Float, radiusPx: Float): Boolean {
        val buffer = pendingEraseBuffer ?: mutableListOf<IndexedStroke>().also { pendingEraseBuffer = it }
        var removedAny = false
        for (i in _strokes.indices.reversed()) {
            val stroke = _strokes[i]
            if (stroke.isEraser) continue
            if (strokeHitsCircle(stroke, x, y, radiusPx + stroke.strokeWidth * 0.5f)) {
                _strokes.removeAt(i)
                buffer.add(IndexedStroke(i, stroke))
                removedAny = true
            }
        }
        if (removedAny) {
            syncCounters()
            onNeedsFullBitmapRebuild?.invoke()
            onChanged?.invoke()
        }
        return removedAny
    }

    fun endStrokeEraseGesture() {
        val buffer = pendingEraseBuffer ?: return
        pendingEraseBuffer = null
        if (buffer.isNotEmpty()) {
            pushUndo(UndoEntry.RemoveStrokes(buffer.sortedBy { it.index }))
            syncCounters()
            onChanged?.invoke()
        }
    }

    /**
     * Erases all non-eraser strokes touched by a Scratch-Out scribble in one Undoable step.
     */
    fun eraseStrokesAlongPath(scribblePoints: List<StrokePoint>, radiusPx: Float): Boolean {
        if (scribblePoints.isEmpty()) return false
        val removed = mutableListOf<IndexedStroke>()
        for (i in _strokes.indices.reversed()) {
            val stroke = _strokes[i]
            if (stroke.isEraser) continue
            val hit = scribblePoints.any { pt ->
                strokeHitsCircle(stroke, pt.x, pt.y, radiusPx + stroke.strokeWidth * 0.5f)
            }
            if (hit) {
                _strokes.removeAt(i)
                removed.add(IndexedStroke(i, stroke))
            }
        }
        if (removed.isEmpty()) return false
        pushUndo(UndoEntry.RemoveStrokes(removed.sortedBy { it.index }))
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
        return true
    }

    fun selectStrokesByLasso(polygon: List<StrokePoint>): Boolean {
        selectedStrokeIds.clear()
        for (stroke in _strokes) {
            if (stroke.isEraser || stroke.points.isEmpty()) continue
            val anyInside = stroke.points.any { pt ->
                ShapeRecognizer.pointInPolygon(pt.x, pt.y, polygon)
            }
            if (anyInside) {
                selectedStrokeIds.add(stroke.id)
            }
        }
        syncCounters()
        onChanged?.invoke()
        return selectedStrokeIds.isNotEmpty()
    }

    fun selectStrokeAt(x: Float, y: Float, radiusPx: Float): Boolean {
        selectedStrokeIds.clear()
        for (i in _strokes.indices.reversed()) {
            val stroke = _strokes[i]
            if (stroke.isEraser || stroke.points.isEmpty()) continue
            if (strokeHitsCircle(stroke, x, y, radiusPx + stroke.strokeWidth * 0.5f)) {
                selectedStrokeIds.add(stroke.id)
                break
            }
        }
        syncCounters()
        onChanged?.invoke()
        return selectedStrokeIds.isNotEmpty()
    }

    fun selectStrokesInRect(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        selectedStrokeIds.clear()
        val l = minOf(left, right)
        val r = maxOf(left, right)
        val t = minOf(top, bottom)
        val b = maxOf(top, bottom)
        for (stroke in _strokes) {
            if (stroke.isEraser || stroke.points.isEmpty()) continue
            val anyInside = stroke.points.any { pt ->
                pt.x in l..r && pt.y in t..b
            }
            if (anyInside) {
                selectedStrokeIds.add(stroke.id)
            }
        }
        syncCounters()
        onChanged?.invoke()
        return selectedStrokeIds.isNotEmpty()
    }

    fun recolorSelectedStrokes(newColorArgb: Long): Boolean {
        if (selectedStrokeIds.isEmpty()) return false
        val before = _strokes.toList()
        var changed = false
        for (i in _strokes.indices) {
            val s = _strokes[i]
            if (s.id in selectedStrokeIds && s.colorArgb != newColorArgb) {
                _strokes[i] = s.copy(colorArgb = newColorArgb)
                changed = true
            }
        }
        if (!changed) return false
        pushUndo(UndoEntry.ReplaceSnapshot(before = before, after = _strokes.toList()))
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
        return true
    }

    fun selectionBounds(): FloatArray? {
        if (selectedStrokeIds.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var found = false
        for (stroke in _strokes) {
            if (stroke.id !in selectedStrokeIds) continue
            for (pt in stroke.points) {
                found = true
                if (pt.x < minX) minX = pt.x
                if (pt.y < minY) minY = pt.y
                if (pt.x > maxX) maxX = pt.x
                if (pt.y > maxY) maxY = pt.y
            }
        }
        return if (found) floatArrayOf(minX, minY, maxX, maxY) else null
    }

    fun beginLassoTransform() {
        preTransformSnapshot = _strokes.toList()
    }

    fun moveSelectedStrokes(dx: Float, dy: Float) {
        if (selectedStrokeIds.isEmpty()) return
        for (i in _strokes.indices) {
            val s = _strokes[i]
            if (s.id in selectedStrokeIds) {
                _strokes[i] = s.copy(
                    points = s.points.map { it.copy(x = it.x + dx, y = it.y + dy) }
                )
            }
        }
        onNeedsFullBitmapRebuild?.invoke()
    }

    fun scaleSelectedStrokes(scaleFactor: Float, pivotX: Float, pivotY: Float) {
        if (selectedStrokeIds.isEmpty()) return
        for (i in _strokes.indices) {
            val s = _strokes[i]
            if (s.id in selectedStrokeIds) {
                _strokes[i] = s.copy(
                    strokeWidth = (s.strokeWidth * scaleFactor).coerceIn(1.5f, 90f),
                    points = s.points.map {
                        it.copy(
                            x = pivotX + (it.x - pivotX) * scaleFactor,
                            y = pivotY + (it.y - pivotY) * scaleFactor,
                        )
                    },
                )
            }
        }
        onNeedsFullBitmapRebuild?.invoke()
    }

    fun endLassoTransform() {
        val before = preTransformSnapshot ?: return
        preTransformSnapshot = null
        val after = _strokes.toList()
        if (before != after) {
            pushUndo(UndoEntry.ReplaceSnapshot(before = before, after = after))
            syncCounters()
            onChanged?.invoke()
        }
    }

    fun duplicateSelectedStrokes(offsetPx: Float): Boolean {
        if (selectedStrokeIds.isEmpty()) return false
        val copies = mutableListOf<StrokeData>()
        val newIds = LinkedHashSet<String>()
        for (s in _strokes) {
            if (s.id in selectedStrokeIds) {
                val newId = UUID.randomUUID().toString()
                newIds.add(newId)
                copies.add(
                    s.copy(
                        id = newId,
                        points = s.points.map { it.copy(x = it.x + offsetPx, y = it.y + offsetPx) },
                    )
                )
            }
        }
        if (copies.isEmpty()) return false
        _strokes.addAll(copies)
        selectedStrokeIds = newIds
        pushUndo(UndoEntry.AddBatch(copies))
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
        return true
    }

    fun selectedStrokes(): List<StrokeData> =
        if (selectedStrokeIds.isEmpty()) emptyList()
        else _strokes.filter { it.id in selectedStrokeIds }

    fun replaceStrokesWithTextConversion(strokeIds: Set<String>, textItemId: String): Boolean {
        if (strokeIds.isEmpty()) return false
        val removed = mutableListOf<IndexedStroke>()
        for (i in _strokes.indices.reversed()) {
            val s = _strokes[i]
            if (s.id in strokeIds) {
                _strokes.removeAt(i)
                removed.add(IndexedStroke(i, s))
            }
        }
        selectedStrokeIds.removeAll(strokeIds)
        if (removed.isEmpty()) return false
        pushUndo(UndoEntry.ConvertToText(removed.sortedBy { it.index }, textItemId))
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
        return true
    }

    fun panAllStrokes(dx: Float, dy: Float) {
        if (_strokes.isEmpty() || (dx == 0f && dy == 0f)) return
        for (i in _strokes.indices) {
            val s = _strokes[i]
            _strokes[i] = s.copy(
                points = s.points.map { it.copy(x = it.x + dx, y = it.y + dy) }
            )
        }
        onNeedsFullBitmapRebuild?.invoke()
    }

    fun deleteSelectedStrokes(): Boolean {
        if (selectedStrokeIds.isEmpty()) return false
        val removed = mutableListOf<IndexedStroke>()
        for (i in _strokes.indices.reversed()) {
            val s = _strokes[i]
            if (s.id in selectedStrokeIds) {
                _strokes.removeAt(i)
                removed.add(IndexedStroke(i, s))
            }
        }
        selectedStrokeIds.clear()
        if (removed.isEmpty()) return false
        pushUndo(UndoEntry.RemoveStrokes(removed.sortedBy { it.index }))
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
        return true
    }

    fun clearLassoSelection() {
        if (selectedStrokeIds.isEmpty()) return
        selectedStrokeIds.clear()
        syncCounters()
        onChanged?.invoke()
    }

    fun clearBoard(): Boolean {
        if (_strokes.isEmpty()) return false
        val snapshot = _strokes.mapIndexed { idx, s -> IndexedStroke(idx, s) }
        _strokes.clear()
        selectedStrokeIds.clear()
        pushUndo(UndoEntry.RemoveStrokes(snapshot))
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
        return true
    }

    fun undo(): Boolean {
        val entry = undoStack.removeLastOrNull() ?: return false
        selectedStrokeIds.clear()
        when (entry) {
            is UndoEntry.AddStroke -> {
                val idx = _strokes.indexOfLast { it.id == entry.stroke.id }
                if (idx >= 0) _strokes.removeAt(idx)
            }
            is UndoEntry.AddBatch -> {
                val ids = entry.strokes.mapTo(HashSet()) { it.id }
                _strokes.removeAll { it.id in ids }
            }
            is UndoEntry.RemoveStrokes -> {
                for (item in entry.removed.sortedBy { it.index }) {
                    val safeIdx = item.index.coerceIn(0, _strokes.size)
                    _strokes.add(safeIdx, item.stroke)
                }
            }
            is UndoEntry.ReplaceSnapshot -> {
                _strokes.clear()
                _strokes.addAll(entry.before)
            }
            is UndoEntry.ConvertToText -> {
                for (item in entry.removed.sortedBy { it.index }) {
                    val safeIdx = item.index.coerceIn(0, _strokes.size)
                    _strokes.add(safeIdx, item.stroke)
                }
                onUndoConvertedText?.invoke(entry.textItemId)
            }
        }
        redoStack.addLast(entry)
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
        return true
    }

    fun redo(): Boolean {
        val entry = redoStack.removeLastOrNull() ?: return false
        selectedStrokeIds.clear()
        when (entry) {
            is UndoEntry.AddStroke -> _strokes.add(entry.stroke)
            is UndoEntry.AddBatch -> _strokes.addAll(entry.strokes)
            is UndoEntry.RemoveStrokes -> {
                val ids = entry.removed.mapTo(HashSet()) { it.stroke.id }
                _strokes.removeAll { it.id in ids }
            }
            is UndoEntry.ReplaceSnapshot -> {
                _strokes.clear()
                _strokes.addAll(entry.after)
            }
            is UndoEntry.ConvertToText -> {
                val ids = entry.removed.mapTo(HashSet()) { it.stroke.id }
                _strokes.removeAll { it.id in ids }
                onRedoConvertedText?.invoke(entry.textItemId)
            }
        }
        undoStack.addLast(entry)
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
        return true
    }

    fun loadStrokes(newStrokes: List<StrokeData>, resetHistory: Boolean = true) {
        _strokes.clear()
        _strokes.addAll(newStrokes)
        selectedStrokeIds.clear()
        if (resetHistory) {
            undoStack.clear()
            redoStack.clear()
        }
        pendingEraseBuffer = null
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
    }

    fun syncToolFrom(source: PaneToolState) {
        val nextTool = if (source.selectedTool == BoardTool.SELECT || source.selectedTool == BoardTool.LASSO || source.selectedTool == BoardTool.SHAPE || source.selectedTool == BoardTool.PAN) {
            BoardTool.PEN
        } else {
            source.selectedTool
        }
        toolState = toolState.copy(
            selectedTool = nextTool,
            penStyle = source.penStyle,
            eraserStyle = source.eraserStyle,
            shapePreset = source.shapePreset,
            selectedColorArgb = source.selectedColorArgb,
            penThicknessDp = source.penThicknessDp,
            highlighterThicknessDp = source.highlighterThicknessDp,
            eraserThicknessDp = source.eraserThicknessDp,
        )
    }

    fun currentToolKindForDrawing(): StrokeToolKind = when (toolState.selectedTool) {
        BoardTool.PEN -> when (toolState.penStyle) {
            PenStyle.STANDARD -> StrokeToolKind.PEN_STANDARD
            PenStyle.MARKER -> StrokeToolKind.PEN_MARKER
            PenStyle.FOUNTAIN -> StrokeToolKind.PEN_FOUNTAIN
            PenStyle.LASER_POINTER -> StrokeToolKind.PEN_STANDARD
        }
        BoardTool.HIGHLIGHTER -> StrokeToolKind.HIGHLIGHTER
        BoardTool.ERASER -> StrokeToolKind.ERASER_PIXEL
        BoardTool.SELECT, BoardTool.LASSO, BoardTool.PAN -> StrokeToolKind.PEN_STANDARD
        BoardTool.SHAPE -> StrokeToolKind.PEN_GEOMETRIC
    }

    private fun pushUndo(entry: UndoEntry) {
        undoStack.addLast(entry)
        if (undoStack.size > MAX_HISTORY) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    fun mergeStrokesFromSecondary(secondaryStrokes: List<StrokeData>, offsetX: Float = 0f) {
        val valid = secondaryStrokes
            .filter { it.points.isNotEmpty() }
            .map { stroke ->
                if (offsetX == 0f) {
                    stroke
                } else {
                    stroke.copy(
                        points = stroke.points.map { pt -> pt.copy(x = pt.x + offsetX) },
                    )
                }
            }
        if (valid.isEmpty()) return

        _strokes.addAll(valid)
        pushUndo(UndoEntry.AddBatch(valid))
        syncCounters()
        onNeedsFullBitmapRebuild?.invoke()
        onChanged?.invoke()
    }

    private fun syncCounters() {
        toolState = toolState.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            strokeCount = _strokes.size,
            hasLassoSelection = selectedStrokeIds.isNotEmpty(),
        )
    }

    companion object {
        private const val MAX_HISTORY = 100

        fun strokeHitsCircle(
            stroke: StrokeData,
            cx: Float,
            cy: Float,
            radius: Float,
        ): Boolean {
            val pts = stroke.points
            if (pts.isEmpty()) return false
            if (pts.size == 1) {
                return hypot(pts[0].x - cx, pts[0].y - cy) <= radius
            }
            for (i in 0 until pts.size - 1) {
                val ax = pts[i].x
                val ay = pts[i].y
                val bx = pts[i + 1].x
                val by = pts[i + 1].y
                if (distancePointToSegment(cx, cy, ax, ay, bx, by) <= radius) {
                    return true
                }
            }
            return false
        }

        private fun distancePointToSegment(
            px: Float,
            py: Float,
            ax: Float,
            ay: Float,
            bx: Float,
            by: Float,
        ): Float {
            val abx = bx - ax
            val aby = by - ay
            val lenSq = abx * abx + aby * aby
            if (lenSq <= 0.0001f) {
                return hypot(px - ax, py - ay)
            }
            val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
            val projX = ax + t * abx
            val projY = ay + t * aby
            return hypot(px - projX, py - projY)
        }
    }
}
