package com.kazhdyy.whiteboard

import com.kazhdyy.whiteboard.canvas.BoardPaneController
import com.kazhdyy.whiteboard.canvas.BoardShapePreset
import com.kazhdyy.whiteboard.canvas.BoardTool
import com.kazhdyy.whiteboard.canvas.MathExpressionEvaluator
import com.kazhdyy.whiteboard.canvas.ShapeRecognizer
import com.kazhdyy.whiteboard.canvas.VectorStampLibrary
import com.kazhdyy.whiteboard.data.BoardRepository
import com.kazhdyy.whiteboard.model.BackgroundTemplate
import com.kazhdyy.whiteboard.model.BoardImageSnip
import com.kazhdyy.whiteboard.model.BoardPage
import com.kazhdyy.whiteboard.model.BoardTextItem
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import com.kazhdyy.whiteboard.model.StudyTapeItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Phase4ToolsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun mathTextFormatter_upgradesFormulasAndLeavesProseIntact() {
        assertEquals("a² + b² = c²", com.kazhdyy.whiteboard.canvas.MathTextFormatter.format("a^2 + b^2 = c^2"))
        assertEquals("H₂O", com.kazhdyy.whiteboard.canvas.MathTextFormatter.format("H_2O"))
        assertEquals("√(x + 1)", com.kazhdyy.whiteboard.canvas.MathTextFormatter.format("sqrt(x + 1)"))
        assertEquals("π × r²", com.kazhdyy.whiteboard.canvas.MathTextFormatter.format("pi * r^2"))
        assertEquals("x ≤ 5 ± 2", com.kazhdyy.whiteboard.canvas.MathTextFormatter.format("x <= 5 +- 2"))
        assertEquals("How are you", com.kazhdyy.whiteboard.canvas.MathTextFormatter.format("How are you"))
    }

    @Test
    fun mathExpressionEvaluator_parsesPolynomialsAndTrig() {
        assertEquals(7.0, MathExpressionEvaluator.evaluate("2*x + 1", 3.0)!!, 0.001)
        assertEquals(7.0, MathExpressionEvaluator.evaluate("2x + 1", 3.0)!!, 0.001)
        assertEquals(2.0, MathExpressionEvaluator.evaluate("y = x^2 - 2", 2.0)!!, 0.001)
        assertEquals(1.0, MathExpressionEvaluator.evaluate("sin(pi/2)", 0.0)!!, 0.001)
    }

    @Test
    fun shapeRecognizer_snapsSquareRectangleTriangleCircleAndArrow() {
        // Rough hand-drawn circle (with realistic finger wobble ~10% and slightly unequal axes)
        val circlePts = (0..34).map { i ->
            val a = 2.0 * PI * i / 36.0
            val wobble = 1f + 0.08f * sin(a * 3.0).toFloat()
            StrokePoint(
                (200f + 82f * wobble * cos(a)).toFloat(),
                (200f + 76f * wobble * sin(a)).toFloat(),
            )
        }
        val snappedCircle = ShapeRecognizer.trySnapShape(circlePts)
        assertNotNull("Wobbly hand-drawn circle should snap", snappedCircle)
        assertTrue("Expected circle (49 pts), got ${snappedCircle!!.size}", snappedCircle.size >= 40)

        // Slightly open finger-drawn oval / ellipse
        val ovalPts = (0..32).map { i ->
            val a = 2.0 * PI * i / 36.0
            StrokePoint((250f + 110f * cos(a)).toFloat(), (200f + 65f * sin(a)).toFloat())
        }
        val snappedOval = ShapeRecognizer.trySnapShape(ovalPts)
        assertNotNull("Hand-drawn oval should snap", snappedOval)
        assertTrue("Expected ellipse (49 pts), got ${snappedOval!!.size}", snappedOval.size >= 40)

        // Square must snap to 4-corner quad (5 closed points), NOT a circle!
        val squarePts = mutableListOf<StrokePoint>()
        for (i in 0..10) squarePts.add(StrokePoint(100f + i * 10f, 100f + if (i % 2 == 0) 1f else -1f))
        for (i in 1..10) squarePts.add(StrokePoint(200f + if (i % 2 == 0) 1f else -1f, 100f + i * 10f))
        for (i in 1..10) squarePts.add(StrokePoint(200f - i * 10f, 200f + if (i % 2 == 0) 1f else -1f))
        for (i in 1..10) squarePts.add(StrokePoint(100f + if (i % 2 == 0) 1f else -1f, 200f - i * 10f))
        val snappedSquare = ShapeRecognizer.trySnapShape(squarePts)
        assertNotNull(snappedSquare)
        assertEquals("Square should snap to 5-point closed quad, not circle", 5, snappedSquare!!.size)

        // Rectangle must snap to 4-corner quad (5 closed points)
        val rectPts = mutableListOf<StrokePoint>()
        for (i in 0..12) rectPts.add(StrokePoint(100f + i * 15f, 100f))
        for (i in 1..8) rectPts.add(StrokePoint(280f, 100f + i * 12f))
        for (i in 1..12) rectPts.add(StrokePoint(280f - i * 15f, 196f))
        for (i in 1..8) rectPts.add(StrokePoint(100f, 196f - i * 12f))
        val snappedRect = ShapeRecognizer.trySnapShape(rectPts)
        assertNotNull(snappedRect)
        assertEquals(5, snappedRect!!.size)

        // Triangle snaps to 4-point closed triangle
        val triPts = mutableListOf<StrokePoint>()
        for (i in 0..10) triPts.add(StrokePoint(200f + i * 10f, 100f + i * 12f))
        for (i in 1..10) triPts.add(StrokePoint(300f - i * 20f, 220f))
        for (i in 1..10) triPts.add(StrokePoint(100f + i * 10f, 220f - i * 12f))
        val snappedTri = ShapeRecognizer.trySnapShape(triPts)
        assertNotNull(snappedTri)
        assertEquals(4, snappedTri!!.size)

        // Straight line
        val linePts = (0..10).map { i -> StrokePoint(i * 20f, i * 10f + if (i % 2 == 0) 1f else -1f) }
        val snappedLine = ShapeRecognizer.trySnapShape(linePts)
        assertNotNull(snappedLine)
        assertEquals(2, snappedLine!!.size)
    }

    @Test
    fun scratchOutDetector_detectsFastScribbleAndIgnoresSlowZigZag() {
        // Fast back-and-forth scribble (20ms per segment => very fast)
        val fastScribble = mutableListOf<StrokePoint>()
        for (i in 0..20) {
            val x = if (i % 2 == 0) 100f else 220f
            val y = 100f + i * 2f
            fastScribble.add(StrokePoint(x, y, t = i * 20L))
        }
        assertTrue(ShapeRecognizer.isScratchOutGesture(fastScribble, density = 1f))

        // Same geometry drawn slowly (300ms per segment => study mark / slow zig-zag)
        val slowZigZag = mutableListOf<StrokePoint>()
        for (i in 0..20) {
            val x = if (i % 2 == 0) 100f else 220f
            val y = 100f + i * 2f
            slowZigZag.add(StrokePoint(x, y, t = i * 300L))
        }
        assertFalse(ShapeRecognizer.isScratchOutGesture(slowZigZag, density = 1f))

        val normalLine = (0..15).map { i -> StrokePoint(100f + i * 15f, 100f, t = i * 15L) }
        assertFalse(ShapeRecognizer.isScratchOutGesture(normalLine, density = 1f))

        // Fast S-curve / cursive wave with 3 reversals must NOT trigger scratch-out
        val sCurve = (0..20).map { i ->
            val t = i / 20f
            StrokePoint(100f + t * 80f, 100f + sin(t * 3.0 * PI).toFloat() * 40f, t = i * 15L)
        }
        assertFalse(ShapeRecognizer.isScratchOutGesture(sCurve, density = 1f))

        // Moderate-speed back-and-forth handwriting (~1.6 px/ms) must NOT trigger scratch-out
        val moderateWave = (0..20).map { i ->
            val x = if (i % 2 == 0) 100f else 180f
            val y = 100f + i * 3f
            StrokePoint(x, y, t = i * 50L)
        }
        assertFalse(ShapeRecognizer.isScratchOutGesture(moderateWave, density = 1f))

        // Long handwriting session (> 1200ms) must NOT trigger scratch-out
        val longCursive = (0..30).map { i ->
            val x = if (i % 2 == 0) 100f else 220f
            val y = 100f + i * 2f
            StrokePoint(x, y, t = i * 45L) // 1350ms total
        }
        assertFalse(ShapeRecognizer.isScratchOutGesture(longCursive, density = 1f))
    }

    @Test
    fun lassoSelect_movesDuplicatesDeletesAndUndoesCleanly() {
        val ctrl = BoardPaneController()
        ctrl.commitStroke(
            StrokeData(
                id = "s1",
                colorArgb = 0xFFFFFFFFL,
                strokeWidth = 4f,
                points = listOf(StrokePoint(120f, 120f), StrokePoint(160f, 160f)),
            )
        )
        val lassoPoly = listOf(
            StrokePoint(90f, 90f),
            StrokePoint(190f, 90f),
            StrokePoint(190f, 190f),
            StrokePoint(90f, 190f),
        )
        assertTrue(ctrl.selectStrokesByLasso(lassoPoly))
        assertTrue(ctrl.duplicateSelectedStrokes(30f))
        assertEquals(2, ctrl.strokes.size)

        assertTrue(ctrl.deleteSelectedStrokes())
        assertEquals(1, ctrl.strokes.size)

        assertTrue(ctrl.undo())
        assertEquals(2, ctrl.strokes.size)
    }

    @Test
    fun vectorStampLibrary_generates3DShapesTablesAndGraphs() {
        val cuboid = VectorStampLibrary.buildShapeStrokes(BoardShapePreset.CUBOID, 500f, 400f, 200f, 0xFFFFFFFFL, 4f)
        assertEquals(6, cuboid.size)

        val table = VectorStampLibrary.buildTableStrokes(3, 4, 500f, 400f, 300f, 200f, 0xFFFFFFFFL, 4f)
        assertEquals(4 + 5, table.size)

        val graph = VectorStampLibrary.buildCoordinateAxesAndGraphStrokes("x^2", 500f, 400f, 200f, 0xFF94A3B8, 0xFF38BDF8, 4f)
        assertTrue(graph.size > 10)

        val square = VectorStampLibrary.buildShapeStrokesInBounds(BoardShapePreset.SQUARE, 100f, 100f, 260f, 190f, 0xFFFFFFFFL, 4f)
        assertEquals(1, square.size)
        assertEquals(StrokeToolKind.PEN_GEOMETRIC, square[0].toolKind)
        assertEquals(5, square[0].points.size)
        // Exact 1:1 160x160 square corners from drag
        assertEquals(260f, square[0].points[1].x, 0.01f)
        assertEquals(260f, square[0].points[2].y, 0.01f)

        val ctrl = BoardPaneController()
        ctrl.selectShapeTool(BoardShapePreset.RECTANGLE)
        assertEquals(BoardTool.SHAPE, ctrl.toolState.selectedTool)
        assertEquals(BoardShapePreset.RECTANGLE, ctrl.toolState.shapePreset)
        assertEquals(StrokeToolKind.PEN_GEOMETRIC, ctrl.currentToolKindForDrawing())
    }

    @Test
    fun boardRepository_persistsPhase4TemplatesTextTapesAndSnips() = runTest {
        val repo = BoardRepository(tempFolder.root)
        val board = repo.createBoard("Geometry 10")
        val updated = board.copy(
            backgroundColorArgb = 0xFF0F291EL,
            backgroundTemplate = BackgroundTemplate.GRAPH,
            pages = listOf(
                BoardPage(
                    id = board.pages.first().id,
                    textItems = listOf(BoardTextItem("t1", "Pythagoras Theorem", 0.2f, 0.25f)),
                    studyTapes = listOf(StudyTapeItem("st1", 0.3f, 0.4f, 0.25f, 0.08f, isRevealed = true)),
                    imageSnips = listOf(BoardImageSnip("sn1", "/tmp/snip_1.png", 0.1f, 0.2f, 0.3f)),
                )
            ),
        )
        repo.saveBoard(updated)

        val reloaded = repo.loadBoard(board.id)!!
        assertEquals(BackgroundTemplate.GRAPH, reloaded.backgroundTemplate)
        assertEquals(0xFF0F291EL, reloaded.backgroundColorArgb)
        assertEquals(1, reloaded.pages[0].textItems.size)
        assertEquals("Pythagoras Theorem", reloaded.pages[0].textItems[0].text)
        assertTrue(reloaded.pages[0].studyTapes[0].isRevealed)
        assertEquals("/tmp/snip_1.png", reloaded.pages[0].imageSnips[0].imagePath)
    }
}
