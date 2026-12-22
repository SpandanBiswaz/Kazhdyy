package com.kazhdyy.whiteboard.model

const val DEFAULT_BOARD_TITLE = "Untitled"
const val DEFAULT_BOARD_BACKGROUND_ARGB = 0xFF282B30L
const val DEFAULT_BOARD_DOT_COLOR_HEX = "#94A3B8"

enum class StrokeToolKind {
    PEN_STANDARD,
    PEN_MARKER,
    PEN_FOUNTAIN,
    PEN_GEOMETRIC,
    HIGHLIGHTER,
    ERASER_PIXEL,
}

enum class BackgroundTemplate(val label: String) {
    NONE("Blank"),
    RULED("Ruled"),
    GRAPH("Grid"),
    DOTS("Dots"),
}

data class BoardSummary(
    val id: String,
    val title: String,
    val backgroundColorArgb: Long,
    val pageCount: Int,
    val totalStrokeCount: Int = 0,
    val isStarred: Boolean = false,
    val dotColorHex: String = DEFAULT_BOARD_DOT_COLOR_HEX,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class StrokePoint(
    val x: Float,
    val y: Float,
    val widthScale: Float = 1f,
    val t: Long = 0L,
)

data class StrokeData(
    val id: String,
    val colorArgb: Long,
    val strokeWidth: Float,
    val toolKind: StrokeToolKind = StrokeToolKind.PEN_STANDARD,
    val points: List<StrokePoint> = emptyList(),
) {
    val isHighlighter: Boolean
        get() = toolKind == StrokeToolKind.HIGHLIGHTER

    val isEraser: Boolean
        get() = toolKind == StrokeToolKind.ERASER_PIXEL
}

data class BoardTextItem(
    val id: String,
    val text: String,
    val xFraction: Float = 0.25f,
    val yFraction: Float = 0.30f,
    val colorArgb: Long = 0xFFF8FAFC,
    val fontSizeSp: Float = 18f,
)

data class StudyTapeItem(
    val id: String,
    val xFraction: Float = 0.28f,
    val yFraction: Float = 0.38f,
    val widthFraction: Float = 0.28f,
    val heightFraction: Float = 0.08f,
    val isRevealed: Boolean = false,
)

data class BoardImageSnip(
    val id: String,
    val imagePath: String,
    val xFraction: Float = 0.10f,
    val yFraction: Float = 0.16f,
    val widthFraction: Float = 0.34f,
    val aspectRatio: Float = 0f,
)

data class BoardPage(
    val id: String,
    val strokes: List<StrokeData> = emptyList(),
    val secondaryStrokes: List<StrokeData> = emptyList(),
    val textItems: List<BoardTextItem> = emptyList(),
    val studyTapes: List<StudyTapeItem> = emptyList(),
    val imageSnips: List<BoardImageSnip> = emptyList(),
)

/**
 * Floating PDF attachment anchored inside a subject whiteboard.
 * Annotations per PDF page are stored in normalized [0f..1f] PDF coordinates
 * so moving or resizing the PDF window keeps all ink aligned cleanly.
 */
data class PdfAttachment(
    val sourceId: String,
    val displayName: String,
    val sourceUriOrPath: String,
    val currentPage: Int = 0,
    val windowXFraction: Float = 0.50f,
    val windowYFraction: Float = 0.12f,
    val windowWidthFraction: Float = 0.44f,
    val windowHeightFraction: Float = 0.72f,
    val isMinimized: Boolean = false,
    val annotationsByPdfPage: Map<Int, List<StrokeData>> = emptyMap(),
)

data class BoardDocument(
    val id: String,
    val title: String,
    val backgroundColorArgb: Long = DEFAULT_BOARD_BACKGROUND_ARGB,
    val backgroundTemplate: BackgroundTemplate = BackgroundTemplate.NONE,
    val backgroundImagePath: String? = null,
    val isStarred: Boolean = false,
    val dotColorHex: String = DEFAULT_BOARD_DOT_COLOR_HEX,
    val pages: List<BoardPage>,
    val pdfAttachment: PdfAttachment? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    fun toSummary(): BoardSummary = BoardSummary(
        id = id,
        title = title,
        backgroundColorArgb = backgroundColorArgb,
        pageCount = pages.size.coerceAtLeast(1),
        totalStrokeCount = pages.sumOf { page ->
            page.strokes.count { !it.isEraser } + page.secondaryStrokes.count { !it.isEraser }
        },
        isStarred = isStarred,
        dotColorHex = dotColorHex.ifBlank { DEFAULT_BOARD_DOT_COLOR_HEX },
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
    )
}
