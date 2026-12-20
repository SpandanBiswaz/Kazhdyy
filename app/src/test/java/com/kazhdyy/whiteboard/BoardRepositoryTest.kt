package com.kazhdyy.whiteboard

import com.kazhdyy.whiteboard.data.BoardRepository
import com.kazhdyy.whiteboard.model.BoardPage
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_BACKGROUND_ARGB
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_TITLE
import com.kazhdyy.whiteboard.model.PdfAttachment
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BoardRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun createBoard_defaultsToUntitledWhenBlankOrNull() = runTest {
        var now = 1_000L
        val repo = BoardRepository(tempFolder.root, clock = { now })

        val blankBoard = repo.createBoard("   ")
        now += 500L
        val nullBoard = repo.createBoard(null)

        assertEquals(DEFAULT_BOARD_TITLE, blankBoard.title)
        assertEquals(DEFAULT_BOARD_TITLE, nullBoard.title)
        assertEquals(DEFAULT_BOARD_BACKGROUND_ARGB, blankBoard.backgroundColorArgb)

        val listed = repo.listBoards()
        assertEquals(2, listed.size)
        assertTrue(repo.boardFile(blankBoard.id).exists())
        assertTrue(repo.boardFile(nullBoard.id).exists())
    }

    @Test
    fun subjectsAreIsolatedAndNeverOverwriteEachOther() = runTest {
        var now = 10_000L
        val repo = BoardRepository(tempFolder.root, clock = { now })

        val physics = repo.createBoard("  Physics  ")
        now += 1_000L
        val math = repo.createBoard("Mathematics")

        assertEquals("Physics", physics.title)
        assertEquals("Mathematics", math.title)

        val updatedPhysics = physics.copy(
            pages = listOf(
                BoardPage(
                    id = physics.pages.first().id,
                    strokes = listOf(
                        StrokeData(
                            id = "s1",
                            colorArgb = 0xFFFFFFFFL,
                            strokeWidth = 6f,
                            toolKind = StrokeToolKind.PEN_FOUNTAIN,
                            points = listOf(StrokePoint(1f, 2f, 0.9f), StrokePoint(10f, 20f, 1.2f)),
                        ),
                    ),
                    secondaryStrokes = listOf(
                        StrokeData(
                            id = "r1",
                            colorArgb = 0xFF38BDF8L,
                            strokeWidth = 20f,
                            toolKind = StrokeToolKind.HIGHLIGHTER,
                            points = listOf(StrokePoint(5f, 5f), StrokePoint(25f, 25f)),
                        ),
                    ),
                ),
                BoardPage(id = "page-2"),
            ),
        )
        now += 1_000L
        repo.saveBoard(updatedPhysics)

        val reloadedPhysics = repo.loadBoard(physics.id)
        val reloadedMath = repo.loadBoard(math.id)
        assertNotNull(reloadedPhysics)
        assertNotNull(reloadedMath)
        assertEquals(2, reloadedPhysics!!.pages.size)
        assertEquals(1, reloadedPhysics.pages[0].strokes.size)
        assertEquals(StrokeToolKind.PEN_FOUNTAIN, reloadedPhysics.pages[0].strokes[0].toolKind)
        assertEquals(1, reloadedPhysics.pages[0].secondaryStrokes.size)
        assertEquals(StrokeToolKind.HIGHLIGHTER, reloadedPhysics.pages[0].secondaryStrokes[0].toolKind)
        assertEquals(1, reloadedMath!!.pages.size)
        assertEquals(0, reloadedMath.pages[0].strokes.size)
    }

    @Test
    fun renameAndDelete_updatesIndexAndDeletesIsolatedFile() = runTest {
        var now = 5_000L
        val repo = BoardRepository(tempFolder.root, clock = { now })

        val created = repo.createBoard(null)
        now += 100L
        val renamed = repo.renameBoard(created.id, "Chemistry")
        assertNotNull(renamed)
        assertEquals("Chemistry", renamed!!.title)

        val reloaded = repo.loadBoard(created.id)
        assertEquals("Chemistry", reloaded?.title)

        val deleted = repo.deleteBoard(created.id)
        assertTrue(deleted)
        assertFalse(repo.boardFile(created.id).exists())
        assertNull(repo.loadBoard(created.id))
        assertTrue(repo.listBoards().isEmpty())
    }

    @Test
    fun listBoards_recoversFromMissingIndexUsingIsolatedBoardFiles() = runTest {
        val repo = BoardRepository(tempFolder.root)
        val created = repo.createBoard("Biology")

        val indexFile = File(tempFolder.root, "boards_index.json")
        assertTrue(indexFile.delete())

        val recovered = repo.listBoards()
        assertEquals(1, recovered.size)
        assertEquals(created.id, recovered.first().id)
        assertEquals("Biology", recovered.first().title)
    }

    @Test
    fun pdfAttachmentAndNormalizedAnnotationsPersistAcrossReload() = runTest {
        val repo = BoardRepository(tempFolder.root)
        val board = repo.createBoard("Maths Class 10")
        val pdf = PdfAttachment(
            sourceId = "ncert:jemh101",
            displayName = "Ch 1: Real Numbers",
            sourceUriOrPath = "/data/user/0/com.kazhdyy.whiteboard/files/ncert_cache/jemh101.pdf",
            currentPage = 3,
            windowXFraction = 0.48f,
            windowYFraction = 0.14f,
            windowWidthFraction = 0.46f,
            windowHeightFraction = 0.70f,
            isMinimized = false,
            annotationsByPdfPage = mapOf(
                3 to listOf(
                    StrokeData(
                        id = "pdf-s1",
                        colorArgb = 0xFF2563EBL,
                        strokeWidth = 5f,
                        toolKind = StrokeToolKind.HIGHLIGHTER,
                        points = listOf(StrokePoint(0.15f, 0.25f), StrokePoint(0.75f, 0.25f)),
                    )
                )
            ),
        )
        repo.saveBoard(board.copy(pdfAttachment = pdf))

        val reloaded = repo.loadBoard(board.id)
        assertNotNull(reloaded)
        assertNotNull(reloaded!!.pdfAttachment)
        val loadedPdf = reloaded.pdfAttachment!!
        assertEquals("ncert:jemh101", loadedPdf.sourceId)
        assertEquals(3, loadedPdf.currentPage)
        assertEquals(0.46f, loadedPdf.windowWidthFraction, 0.001f)
        val page3Strokes = loadedPdf.annotationsByPdfPage[3]
        assertNotNull(page3Strokes)
        assertEquals(1, page3Strokes!!.size)
        assertEquals(StrokeToolKind.HIGHLIGHTER, page3Strokes[0].toolKind)
        assertEquals(0.15f, page3Strokes[0].points[0].x, 0.001f)
    }
}
