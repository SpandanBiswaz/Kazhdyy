package com.kazhdyy.whiteboard.data

import com.kazhdyy.whiteboard.model.BackgroundTemplate
import com.kazhdyy.whiteboard.model.BoardDocument
import com.kazhdyy.whiteboard.model.BoardImageSnip
import com.kazhdyy.whiteboard.model.BoardPage
import com.kazhdyy.whiteboard.model.BoardSummary
import com.kazhdyy.whiteboard.model.BoardTextItem
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_BACKGROUND_ARGB
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_DOT_COLOR_HEX
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_TITLE
import com.kazhdyy.whiteboard.model.PdfAttachment
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import com.kazhdyy.whiteboard.model.StudyTapeItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal object BoardJsonCodec {

    private const val SCHEMA_VERSION = 4

    fun encodeIndex(summaries: List<BoardSummary>): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        val array = JSONArray()
        for (summary in summaries) {
            array.put(
                JSONObject().apply {
                    put("id", summary.id)
                    put("title", summary.title)
                    put("backgroundColorArgb", summary.backgroundColorArgb)
                    put("pageCount", summary.pageCount)
                    put("totalStrokeCount", summary.totalStrokeCount)
                    if (summary.isStarred) put("isStarred", true)
                    put("dotColorHex", summary.dotColorHex.ifBlank { DEFAULT_BOARD_DOT_COLOR_HEX })
                    put("createdAtMillis", summary.createdAtMillis)
                    put("updatedAtMillis", summary.updatedAtMillis)
                }
            )
        }
        root.put("boards", array)
        return root.toString()
    }

    fun decodeIndex(json: String): List<BoardSummary> {
        val root = JSONObject(json)
        val array = root.optJSONArray("boards") ?: return emptyList()
        val result = ArrayList<BoardSummary>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id").trim()
            if (id.isEmpty()) continue
            result.add(
                BoardSummary(
                    id = id,
                    title = item.optString("title", DEFAULT_BOARD_TITLE)
                        .ifBlank { DEFAULT_BOARD_TITLE },
                    backgroundColorArgb = item.optLong(
                        "backgroundColorArgb",
                        DEFAULT_BOARD_BACKGROUND_ARGB,
                    ),
                    pageCount = item.optInt("pageCount", 1).coerceAtLeast(1),
                    totalStrokeCount = item.optInt("totalStrokeCount", 0).coerceAtLeast(0),
                    isStarred = item.optBoolean("isStarred", false),
                    dotColorHex = item.optString("dotColorHex", "").trim()
                        .ifBlank { DEFAULT_BOARD_DOT_COLOR_HEX },
                    createdAtMillis = item.optLong("createdAtMillis", 0L),
                    updatedAtMillis = item.optLong("updatedAtMillis", 0L),
                )
            )
        }
        return result
    }

    fun encodeBoard(document: BoardDocument): String {
        val root = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("id", document.id)
            put("title", document.title)
            put("backgroundColorArgb", document.backgroundColorArgb)
            put("backgroundTemplate", document.backgroundTemplate.name)
            document.backgroundImagePath?.let { put("backgroundImagePath", it) }
            if (document.isStarred) put("isStarred", true)
            put("dotColorHex", document.dotColorHex.ifBlank { DEFAULT_BOARD_DOT_COLOR_HEX })
            put("createdAtMillis", document.createdAtMillis)
            put("updatedAtMillis", document.updatedAtMillis)
        }

        val pagesArray = JSONArray()
        for (page in document.pages) {
            pagesArray.put(
                JSONObject().apply {
                    put("id", page.id)
                    put("strokes", encodeStrokes(page.strokes))
                    if (page.secondaryStrokes.isNotEmpty()) {
                        put("secondaryStrokes", encodeStrokes(page.secondaryStrokes))
                    }
                    if (page.textItems.isNotEmpty()) {
                        put("textItems", encodeTextItems(page.textItems))
                    }
                    if (page.studyTapes.isNotEmpty()) {
                        put("studyTapes", encodeStudyTapes(page.studyTapes))
                    }
                    if (page.imageSnips.isNotEmpty()) {
                        put("imageSnips", encodeImageSnips(page.imageSnips))
                    }
                }
            )
        }
        root.put("pages", pagesArray)

        document.pdfAttachment?.let { pdf ->
            root.put("pdfAttachment", encodePdfAttachment(pdf))
        }
        return root.toString()
    }

    fun decodeBoard(json: String): BoardDocument {
        val root = JSONObject(json)
        val id = root.getString("id")
        val title = root.optString("title", DEFAULT_BOARD_TITLE).ifBlank { DEFAULT_BOARD_TITLE }
        val backgroundColorArgb = root.optLong(
            "backgroundColorArgb",
            DEFAULT_BOARD_BACKGROUND_ARGB,
        )
        val rawTemplate = root.optString("backgroundTemplate", BackgroundTemplate.NONE.name)
        val backgroundTemplate = runCatching { BackgroundTemplate.valueOf(rawTemplate) }
            .getOrDefault(BackgroundTemplate.NONE)
        val backgroundImagePath = root.optString("backgroundImagePath", "").ifBlank { null }
        val isStarred = root.optBoolean("isStarred", false)
        val dotColorHex = root.optString("dotColorHex", "").trim()
            .ifBlank { DEFAULT_BOARD_DOT_COLOR_HEX }
        val createdAtMillis = root.optLong("createdAtMillis", 0L)
        val updatedAtMillis = root.optLong("updatedAtMillis", createdAtMillis)

        val pagesArray = root.optJSONArray("pages")
        val pages = ArrayList<BoardPage>()
        if (pagesArray != null) {
            for (i in 0 until pagesArray.length()) {
                val pageObj = pagesArray.optJSONObject(i) ?: continue
                val pageId = pageObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                pages.add(
                    BoardPage(
                        id = pageId,
                        strokes = decodeStrokes(pageObj.optJSONArray("strokes")),
                        secondaryStrokes = decodeStrokes(pageObj.optJSONArray("secondaryStrokes")),
                        textItems = decodeTextItems(pageObj.optJSONArray("textItems")),
                        studyTapes = decodeStudyTapes(pageObj.optJSONArray("studyTapes")),
                        imageSnips = decodeImageSnips(pageObj.optJSONArray("imageSnips")),
                    )
                )
            }
        }

        if (pages.isEmpty()) {
            pages.add(BoardPage(id = UUID.randomUUID().toString()))
        }

        val pdfAttachment = root.optJSONObject("pdfAttachment")?.let(::decodePdfAttachment)

        return BoardDocument(
            id = id,
            title = title,
            backgroundColorArgb = backgroundColorArgb,
            backgroundTemplate = backgroundTemplate,
            backgroundImagePath = backgroundImagePath,
            isStarred = isStarred,
            dotColorHex = dotColorHex,
            pages = pages,
            pdfAttachment = pdfAttachment,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
        )
    }

    private fun encodeTextItems(items: List<BoardTextItem>): JSONArray {
        val arr = JSONArray()
        for (t in items) {
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("text", t.text)
                    put("x", t.xFraction.toDouble())
                    put("y", t.yFraction.toDouble())
                    put("color", t.colorArgb)
                    put("size", t.fontSizeSp.toDouble())
                }
            )
        }
        return arr
    }

    private fun decodeTextItems(arr: JSONArray?): List<BoardTextItem> {
        if (arr == null) return emptyList()
        val list = ArrayList<BoardTextItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                BoardTextItem(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    text = obj.optString("text", ""),
                    xFraction = obj.optDouble("x", 0.25).toFloat().coerceIn(0.02f, 0.9f),
                    yFraction = obj.optDouble("y", 0.3).toFloat().coerceIn(0.05f, 0.9f),
                    colorArgb = obj.optLong("color", 0xFFF8FAFC),
                    fontSizeSp = obj.optDouble("size", 18.0).toFloat().coerceIn(12f, 44f),
                )
            )
        }
        return list
    }

    private fun encodeStudyTapes(items: List<StudyTapeItem>): JSONArray {
        val arr = JSONArray()
        for (t in items) {
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("x", t.xFraction.toDouble())
                    put("y", t.yFraction.toDouble())
                    put("w", t.widthFraction.toDouble())
                    put("h", t.heightFraction.toDouble())
                    put("rev", t.isRevealed)
                }
            )
        }
        return arr
    }

    private fun decodeStudyTapes(arr: JSONArray?): List<StudyTapeItem> {
        if (arr == null) return emptyList()
        val list = ArrayList<StudyTapeItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                StudyTapeItem(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    xFraction = obj.optDouble("x", 0.28).toFloat().coerceIn(0f, 0.9f),
                    yFraction = obj.optDouble("y", 0.38).toFloat().coerceIn(0f, 0.9f),
                    widthFraction = obj.optDouble("w", 0.28).toFloat().coerceIn(0.10f, 0.8f),
                    heightFraction = obj.optDouble("h", 0.08).toFloat().coerceIn(0.04f, 0.4f),
                    isRevealed = obj.optBoolean("rev", false),
                )
            )
        }
        return list
    }

    private fun encodeImageSnips(items: List<BoardImageSnip>): JSONArray {
        val arr = JSONArray()
        for (s in items) {
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("path", s.imagePath)
                    put("x", s.xFraction.toDouble())
                    put("y", s.yFraction.toDouble())
                    put("w", s.widthFraction.toDouble())
                    if (s.aspectRatio > 0f) {
                        put("ar", s.aspectRatio.toDouble())
                    }
                }
            )
        }
        return arr
    }

    private fun decodeImageSnips(arr: JSONArray?): List<BoardImageSnip> {
        if (arr == null) return emptyList()
        val list = ArrayList<BoardImageSnip>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val path = obj.optString("path")
            if (path.isBlank()) continue
            val rawAr = obj.optDouble("ar", 0.0).toFloat()
            list.add(
                BoardImageSnip(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    imagePath = path,
                    xFraction = obj.optDouble("x", 0.14).toFloat().coerceIn(0f, 0.9f),
                    yFraction = obj.optDouble("y", 0.20).toFloat().coerceIn(0f, 0.9f),
                    widthFraction = obj.optDouble("w", 0.32).toFloat().coerceIn(0.10f, 0.85f),
                    aspectRatio = if (rawAr > 0.05f && rawAr < 20f) rawAr else 0f,
                )
            )
        }
        return list
    }

    private fun encodePdfAttachment(pdf: PdfAttachment): JSONObject {
        val annotationsObj = JSONObject()
        for ((pageIdx, strokes) in pdf.annotationsByPdfPage) {
            if (strokes.isNotEmpty()) {
                annotationsObj.put(pageIdx.toString(), encodeStrokes(strokes))
            }
        }
        return JSONObject().apply {
            put("sourceId", pdf.sourceId)
            put("displayName", pdf.displayName)
            put("sourceUriOrPath", pdf.sourceUriOrPath)
            put("currentPage", pdf.currentPage)
            put("windowXFraction", pdf.windowXFraction.toDouble())
            put("windowYFraction", pdf.windowYFraction.toDouble())
            put("windowWidthFraction", pdf.windowWidthFraction.toDouble())
            put("windowHeightFraction", pdf.windowHeightFraction.toDouble())
            put("isMinimized", pdf.isMinimized)
            put("annotationsByPdfPage", annotationsObj)
        }
    }

    private fun decodePdfAttachment(obj: JSONObject): PdfAttachment? {
        val sourceUriOrPath = obj.optString("sourceUriOrPath").trim()
        if (sourceUriOrPath.isEmpty()) return null

        val annotationsMap = LinkedHashMap<Int, List<StrokeData>>()
        val annObj = obj.optJSONObject("annotationsByPdfPage")
        if (annObj != null) {
            val keys = annObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val pageIdx = key.toIntOrNull() ?: continue
                val strokes = decodeStrokes(annObj.optJSONArray(key))
                if (strokes.isNotEmpty()) {
                    annotationsMap[pageIdx] = strokes
                }
            }
        }

        return PdfAttachment(
            sourceId = obj.optString("sourceId").ifBlank { sourceUriOrPath },
            displayName = obj.optString("displayName", "Document.pdf").ifBlank { "Document.pdf" },
            sourceUriOrPath = sourceUriOrPath,
            currentPage = obj.optInt("currentPage", 0).coerceAtLeast(0),
            windowXFraction = obj.optDouble("windowXFraction", 0.50).toFloat().coerceIn(0f, 0.9f),
            windowYFraction = obj.optDouble("windowYFraction", 0.12).toFloat().coerceIn(0f, 0.9f),
            windowWidthFraction = obj.optDouble("windowWidthFraction", 0.44).toFloat().coerceIn(0.24f, 0.96f),
            windowHeightFraction = obj.optDouble("windowHeightFraction", 0.72).toFloat().coerceIn(0.28f, 0.92f),
            isMinimized = obj.optBoolean("isMinimized", false),
            annotationsByPdfPage = annotationsMap,
        )
    }

    private fun encodeStrokes(strokes: List<StrokeData>): JSONArray {
        val strokesArray = JSONArray()
        for (stroke in strokes) {
            val pointsArray = JSONArray()
            for (pt in stroke.points) {
                pointsArray.put(
                    JSONObject().apply {
                        put("x", pt.x.toDouble())
                        put("y", pt.y.toDouble())
                        if (pt.widthScale != 1f) {
                            put("ws", pt.widthScale.toDouble())
                        }
                        if (pt.t != 0L) {
                            put("t", pt.t)
                        }
                    }
                )
            }
            strokesArray.put(
                JSONObject().apply {
                    put("id", stroke.id)
                    put("colorArgb", stroke.colorArgb)
                    put("strokeWidth", stroke.strokeWidth.toDouble())
                    put("toolKind", stroke.toolKind.name)
                    put("isHighlighter", stroke.isHighlighter)
                    put("points", pointsArray)
                }
            )
        }
        return strokesArray
    }

    private fun decodeStrokes(strokesArray: JSONArray?): List<StrokeData> {
        if (strokesArray == null) return emptyList()
        val strokes = ArrayList<StrokeData>(strokesArray.length())
        for (j in 0 until strokesArray.length()) {
            val strokeObj = strokesArray.optJSONObject(j) ?: continue
            val pointsArray = strokeObj.optJSONArray("points")
            val points = ArrayList<StrokePoint>(pointsArray?.length() ?: 0)
            if (pointsArray != null) {
                for (k in 0 until pointsArray.length()) {
                    val ptObj = pointsArray.optJSONObject(k) ?: continue
                    points.add(
                        StrokePoint(
                            x = ptObj.optDouble("x", 0.0).toFloat(),
                            y = ptObj.optDouble("y", 0.0).toFloat(),
                            widthScale = ptObj.optDouble("ws", 1.0).toFloat(),
                            t = ptObj.optLong("t", 0L),
                        )
                    )
                }
            }
            val rawKind = strokeObj.optString("toolKind", "")
            val toolKind = runCatching {
                if (rawKind.isNotEmpty()) StrokeToolKind.valueOf(rawKind) else null
            }.getOrNull() ?: if (strokeObj.optBoolean("isHighlighter", false)) {
                StrokeToolKind.HIGHLIGHTER
            } else {
                StrokeToolKind.PEN_STANDARD
            }

            strokes.add(
                StrokeData(
                    id = strokeObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    colorArgb = strokeObj.optLong("colorArgb", 0xFFFFFFFFL),
                    strokeWidth = strokeObj.optDouble("strokeWidth", 4.0).toFloat(),
                    toolKind = toolKind,
                    points = points,
                )
            )
        }
        return strokes
    }
}
