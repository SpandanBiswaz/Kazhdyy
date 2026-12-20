package com.kazhdyy.whiteboard

import com.kazhdyy.whiteboard.canvas.BoardPaneController
import com.kazhdyy.whiteboard.canvas.BoardTool
import com.kazhdyy.whiteboard.canvas.PenStyle
import com.kazhdyy.whiteboard.data.UiSizePreset
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardPaneControllerTest {

    @Test
    fun dualBoardsRemainCompletelyIndependent() {
        val left = BoardPaneController(initialColorArgb = 0xFFF8FAFC)
        val right = BoardPaneController(initialColorArgb = 0xFF38BDF8)

        left.selectPenStyle(PenStyle.MARKER)
        right.selectTool(BoardTool.HIGHLIGHTER)

        left.commitStroke(
            StrokeData(
                id = "l1",
                colorArgb = 0xFFF8FAFC,
                strokeWidth = 6f,
                toolKind = StrokeToolKind.PEN_MARKER,
                points = listOf(StrokePoint(0f, 0f), StrokePoint(50f, 50f)),
            )
        )
        right.commitStroke(
            StrokeData(
                id = "r1",
                colorArgb = 0xFF38BDF8,
                strokeWidth = 22f,
                toolKind = StrokeToolKind.HIGHLIGHTER,
                points = listOf(StrokePoint(10f, 10f), StrokePoint(80f, 20f)),
            )
        )

        assertTrue(left.undo())
        assertEquals(0, left.strokes.size)
        assertEquals(1, right.strokes.size)
        assertEquals(BoardTool.HIGHLIGHTER, right.toolState.selectedTool)

        assertTrue(right.clearBoard())
        assertEquals(0, right.strokes.size)
        assertTrue(left.redo())
        assertEquals(1, left.strokes.size)
    }

    @Test
    fun strokeEraserDeletesIntersectingStrokeAndSupportsUndoRedo() {
        val ctrl = BoardPaneController()
        val s1 = StrokeData(
            id = "s1",
            colorArgb = 0xFFFFFFFFL,
            strokeWidth = 4f,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(100f, 0f)),
        )
        val s2 = StrokeData(
            id = "s2",
            colorArgb = 0xFFFFFFFFL,
            strokeWidth = 4f,
            points = listOf(StrokePoint(0f, 200f), StrokePoint(100f, 200f)),
        )
        ctrl.commitStroke(s1)
        ctrl.commitStroke(s2)

        ctrl.beginStrokeEraseGesture()
        assertTrue(ctrl.eraseIntersectingStrokes(50f, 5f, 20f))
        ctrl.endStrokeEraseGesture()

        assertEquals(1, ctrl.strokes.size)
        assertEquals("s2", ctrl.strokes.first().id)

        assertTrue(ctrl.undo())
        assertEquals(2, ctrl.strokes.size)
        assertEquals("s1", ctrl.strokes[0].id)

        assertTrue(ctrl.redo())
        assertEquals(1, ctrl.strokes.size)
        assertFalse(ctrl.eraseIntersectingStrokes(50f, 5f, 20f))
    }

    @Test
    fun selectingColorSwitchesOutOfEraserAndLaser() {
        val ctrl = BoardPaneController()
        ctrl.selectPenStyle(PenStyle.LASER_POINTER)
        assertEquals(PenStyle.LASER_POINTER, ctrl.toolState.penStyle)

        ctrl.selectColor(0xFFFACC15)
        assertEquals(BoardTool.PEN, ctrl.toolState.selectedTool)
        assertEquals(PenStyle.STANDARD, ctrl.toolState.penStyle)
        assertEquals(0xFFFACC15L, ctrl.toolState.selectedColorArgb)
    }

    @Test
    fun pointerSelect_tapsBoxSelectsAndRecolorsStrokesWithUndo() {
        val ctrl = BoardPaneController()
        ctrl.commitStroke(
            StrokeData(
                id = "a",
                colorArgb = 0xFFF8FAFC,
                strokeWidth = 4f,
                points = listOf(StrokePoint(50f, 50f), StrokePoint(120f, 50f)),
            )
        )
        ctrl.commitStroke(
            StrokeData(
                id = "b",
                colorArgb = 0xFFF8FAFC,
                strokeWidth = 4f,
                points = listOf(StrokePoint(300f, 300f), StrokePoint(360f, 300f)),
            )
        )

        assertTrue(ctrl.selectStrokeAt(80f, 54f, 16f))
        assertEquals(setOf("a"), ctrl.lassoSelectedIds)

        assertTrue(ctrl.selectStrokesInRect(40f, 40f, 380f, 320f))
        assertEquals(setOf("a", "b"), ctrl.lassoSelectedIds)

        assertTrue(ctrl.recolorSelectedStrokes(0xFFEF4444))
        assertEquals(0xFFEF4444L, ctrl.strokes[0].colorArgb)
        assertEquals(0xFFEF4444L, ctrl.strokes[1].colorArgb)

        assertTrue(ctrl.undo())
        assertEquals(0xFFF8FAFCL, ctrl.strokes[0].colorArgb)
    }

    @Test
    fun uiSizePreset_parsesAndScalesMonotonically() {
        assertEquals(UiSizePreset.MEDIUM, UiSizePreset.fromName(null))
        assertEquals(UiSizePreset.XLARGE, UiSizePreset.fromName("XLARGE"))
        assertTrue(UiSizePreset.COMPACT.scale < UiSizePreset.MEDIUM.scale)
        assertTrue(UiSizePreset.MEDIUM.scale < UiSizePreset.LARGE.scale)
        assertTrue(UiSizePreset.LARGE.scale < UiSizePreset.XLARGE.scale)
    }
}
