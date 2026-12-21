package com.kazhdyy.whiteboard.ui.board

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kazhdyy.whiteboard.canvas.BoardPaneController
import com.kazhdyy.whiteboard.canvas.BoardShapePreset
import com.kazhdyy.whiteboard.canvas.BoardTool
import com.kazhdyy.whiteboard.canvas.HandwritingRecognizerManager
import com.kazhdyy.whiteboard.canvas.HandwritingResult
import com.kazhdyy.whiteboard.canvas.PalmEraseSensitivity
import com.kazhdyy.whiteboard.canvas.PaneToolState
import com.kazhdyy.whiteboard.canvas.ShapeRecognizer
import com.kazhdyy.whiteboard.canvas.VectorStampLibrary
import com.kazhdyy.whiteboard.data.BoardRepository
import com.kazhdyy.whiteboard.data.UiSettingsStore
import com.kazhdyy.whiteboard.data.UiSizePreset
import com.kazhdyy.whiteboard.model.BackgroundTemplate
import com.kazhdyy.whiteboard.model.BoardDocument
import com.kazhdyy.whiteboard.model.BoardImageSnip
import com.kazhdyy.whiteboard.model.BoardPage
import com.kazhdyy.whiteboard.model.BoardTextItem
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_BACKGROUND_ARGB
import com.kazhdyy.whiteboard.model.PdfAttachment
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.model.StrokeToolKind
import com.kazhdyy.whiteboard.model.StudyTapeItem
import com.kazhdyy.whiteboard.pdf.LazyPdfPageRenderer
import com.kazhdyy.whiteboard.ui.tools.ActiveGeometryTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

enum class TextModelStatus {
    UNKNOWN,
    MISSING,
    DOWNLOADING,
    READY,
}

data class PageNavPreview(
    val index: Int,
    val strokes: List<StrokeData>,
    val strokeCount: Int,
)

data class WhiteboardUiState(
    val isLoading: Boolean = true,
    val title: String = "Untitled",
    val backgroundColorArgb: Long = DEFAULT_BOARD_BACKGROUND_ARGB,
    val backgroundTemplate: BackgroundTemplate = BackgroundTemplate.NONE,
    val backgroundImagePath: String? = null,
    val currentPageIndex: Int = 0,
    val pageCount: Int = 1,
    val pagePreviews: List<PageNavPreview> = emptyList(),
    val simpleViewEnabled: Boolean = false,
    val dualModeEnabled: Boolean = false,
    val uiSizePreset: UiSizePreset = UiSizePreset.MEDIUM,
    val palmSensitivity: PalmEraseSensitivity = PalmEraseSensitivity.MEDIUM,
    val gesturesEnabled: Boolean = false,
    val multiWriteEnabled: Boolean = true,
    val zoomScale: Float = 1f,
    val panOffsetX: Float = 0f,
    val panOffsetY: Float = 0f,
    val selectedTextIds: Set<String> = emptySet(),
    val quickShapeEnabled: Boolean = true,
    val scratchOutEnabled: Boolean = true,
    val autoTextEnabled: Boolean = false,
    val textModelStatus: TextModelStatus = TextModelStatus.UNKNOWN,
    val showTextModelPrompt: Boolean = false,
    val isRecognizingText: Boolean = false,
    val statusBannerMessage: String? = null,
    val activeGeometryTools: Set<ActiveGeometryTool> = emptySet(),
    val showCalculator: Boolean = false,
    val showTimer: Boolean = false,
    val leftToolState: PaneToolState = PaneToolState(),
    val rightToolState: PaneToolState = PaneToolState(selectedColorArgb = 0xFF38BDF8),
    val currentTextItems: List<BoardTextItem> = emptyList(),
    val currentStudyTapes: List<StudyTapeItem> = emptyList(),
    val currentImageSnips: List<BoardImageSnip> = emptyList(),
    val pdfAttachment: PdfAttachment? = null,
    val lastSavedAtMillis: Long? = null,
    val isDirty: Boolean = false,
)

class WhiteboardViewModel(
    private val boardId: String,
    private val repository: BoardRepository,
    private val uiSettingsStore: UiSettingsStore? = null,
) : ViewModel() {

    val leftController = BoardPaneController(initialColorArgb = 0xFFF8FAFC)
    val rightController = BoardPaneController(initialColorArgb = 0xFF38BDF8)
    val pdfInkController = BoardPaneController(initialColorArgb = 0xFF2563EB)

    private val handwritingRecognizer = HandwritingRecognizerManager(languageTag = "en")
    private val pendingAutoTextStrokeIds = LinkedHashSet<String>()
    private var autoTextJob: Job? = null
    private var autoTextTargetRightPane: Boolean = false
    private val removedTextItemsForRedo = mutableMapOf<String, BoardTextItem>()

    private var document: BoardDocument? = null
    private val pages = mutableListOf<BoardPage>()
    private var pdfAnnotations = mutableMapOf<Int, List<StrokeData>>()

    private val _uiState = MutableStateFlow(
        WhiteboardUiState(
            uiSizePreset = uiSettingsStore?.loadUiSize() ?: UiSizePreset.MEDIUM,
        )
    )
    val uiState: StateFlow<WhiteboardUiState> = _uiState.asStateFlow()

    init {
        leftController.onChanged = {
            syncToolSelectionToPdfOverlay(leftController.toolState)
            syncToolStates()
        }
        leftController.onUndoConvertedText = { textId ->
            removeTextBoxForUndo(textId)
        }
        leftController.onRedoConvertedText = { textId ->
            restoreTextBoxForRedo(textId)
        }
        rightController.onChanged = {
            syncToolStates()
        }
        rightController.onUndoConvertedText = { textId ->
            removeTextBoxForUndo(textId)
        }
        rightController.onRedoConvertedText = { textId ->
            restoreTextBoxForRedo(textId)
        }
        pdfInkController.onChanged = {
            syncToolStates()
        }
        loadBoard()
        startAutoSaveLoop()
    }

    private fun loadBoard() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val loaded = repository.loadBoard(boardId)
            if (loaded != null) {
                document = loaded
                pages.clear()
                pages.addAll(loaded.pages.ifEmpty { listOf(BoardPage(id = UUID.randomUUID().toString())) })
                val lastIdx = pages.lastIndex
                bindActivePageToControllers(lastIdx)

                val pdf = loaded.pdfAttachment
                pdfAnnotations.clear()
                if (pdf != null) {
                    pdfAnnotations.putAll(pdf.annotationsByPdfPage)
                    pdfInkController.loadStrokes(
                        pdfAnnotations[pdf.currentPage].orEmpty(),
                        resetHistory = true,
                    )
                }
                syncToolSelectionToPdfOverlay(leftController.toolState)

                val startPage = pages[lastIdx]
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        title = loaded.title,
                        backgroundColorArgb = loaded.backgroundColorArgb,
                        backgroundTemplate = loaded.backgroundTemplate,
                        backgroundImagePath = loaded.backgroundImagePath,
                        currentPageIndex = lastIdx,
                        pageCount = pages.size,
                        pagePreviews = buildPagePreviews(),
                        leftToolState = leftController.toolState,
                        rightToolState = rightController.toolState,
                        currentTextItems = startPage.textItems,
                        currentStudyTapes = startPage.studyTapes,
                        currentImageSnips = startPage.imageSnips,
                        pdfAttachment = pdf,
                        lastSavedAtMillis = loaded.updatedAtMillis,
                        isDirty = false,
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun startAutoSaveLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(AUTO_SAVE_INTERVAL_MS)
                if (_uiState.value.isDirty) {
                    saveNowSuspend()
                }
            }
        }
    }

    fun markDirty() {
        snapshotCurrentPageFromControllers()
        snapshotCurrentPdfPageAnnotations()
        _uiState.update { it.copy(isDirty = true) }
        syncToolStates()
    }

    fun toggleSimpleView() {
        _uiState.update { it.copy(simpleViewEnabled = !it.simpleViewEnabled) }
    }

    fun toggleDualMode(boardWidthPx: Int = 0) {
        if (_uiState.value.dualModeEnabled) {
            // Exiting: snapshot & merge right-pane strokes into left, offset into the right half
            val rightStrokes = rightController.strokes.toList()
            if (rightStrokes.isNotEmpty()) {
                val rightOffsetX = if (boardWidthPx > 0) boardWidthPx * 0.5f else 0f
                leftController.mergeStrokesFromSecondary(rightStrokes, offsetX = rightOffsetX)
                rightController.loadStrokes(emptyList(), resetHistory = true)
                snapshotCurrentPageFromControllers()
                markDirty()
                _uiState.update { it.copy(statusBannerMessage = "Dual Board exit: ${rightStrokes.size} strokes merged.") }
            }
        } else {
            // Entering: Reset viewport so user isn't lost
            updateViewport(1f, 0f, 0f)
        }

        snapshotCurrentPageFromControllers()
        _uiState.update { it.copy(dualModeEnabled = !it.dualModeEnabled) }
        leftController.onNeedsFullBitmapRebuild?.invoke()
    }

    fun setUiSizePreset(preset: UiSizePreset) {
        uiSettingsStore?.saveUiSize(preset)
        _uiState.update { it.copy(uiSizePreset = preset) }
    }

    fun setPalmSensitivity(sensitivity: PalmEraseSensitivity) {
        _uiState.update { it.copy(palmSensitivity = sensitivity) }
    }

    fun setGesturesEnabled(enabled: Boolean) {
        // Mutually exclusive with Multi-Write so 2/3-finger gestures never hijack dual/multi writing
        _uiState.update {
            it.copy(
                gesturesEnabled = enabled,
                multiWriteEnabled = if (enabled) false else it.multiWriteEnabled,
            )
        }
    }

    fun setMultiWriteEnabled(enabled: Boolean) {
        // Mutually exclusive with 2/3-finger gestures
        _uiState.update {
            it.copy(
                multiWriteEnabled = enabled,
                gesturesEnabled = if (enabled) false else it.gesturesEnabled,
            )
        }
    }

    fun updateViewport(zoom: Float, panX: Float, panY: Float) {
        _uiState.update {
            it.copy(
                zoomScale = zoom.coerceIn(0.25f, 5.0f),
                panOffsetX = panX,
                panOffsetY = panY,
            )
        }
    }

    fun zoomIn() {
        _uiState.update { state ->
            val next = (state.zoomScale * 1.25f).coerceIn(0.25f, 5.0f)
            state.copy(zoomScale = next)
        }
    }

    fun zoomOut() {
        _uiState.update { state ->
            val next = (state.zoomScale / 1.25f).coerceIn(0.25f, 5.0f)
            state.copy(zoomScale = next)
        }
    }

    fun resetZoom() {
        _uiState.update { it.copy(zoomScale = 1f, panOffsetX = 0f, panOffsetY = 0f) }
    }

    fun selectTextItemsInRect(left: Float, top: Float, right: Float, bottom: Float, canvasW: Int, canvasH: Int) {
        val w = canvasW.coerceAtLeast(1).toFloat()
        val h = canvasH.coerceAtLeast(1).toFloat()
        val l = minOf(left, right)
        val r = maxOf(left, right)
        val t = minOf(top, bottom)
        val b = maxOf(top, bottom)
        val matches = _uiState.value.currentTextItems.filter { item ->
            val ix = item.xFraction * w
            val iy = item.yFraction * h
            ix + 80f >= l && ix <= r && iy + 40f >= t && iy <= b
        }.mapTo(LinkedHashSet()) { it.id }
        _uiState.update { it.copy(selectedTextIds = matches) }
    }

    fun selectTextItemsInPolygon(polygon: List<StrokePoint>, canvasW: Int, canvasH: Int) {
        val w = canvasW.coerceAtLeast(1).toFloat()
        val h = canvasH.coerceAtLeast(1).toFloat()
        val matches = _uiState.value.currentTextItems.filter { item ->
            val ix = item.xFraction * w + 24f
            val iy = item.yFraction * h + 16f
            ShapeRecognizer.pointInPolygon(ix, iy, polygon)
        }.mapTo(LinkedHashSet()) { it.id }
        _uiState.update { it.copy(selectedTextIds = matches) }
    }

    fun selectSingleTextItem(id: String) {
        _uiState.update { it.copy(selectedTextIds = setOf(id)) }
    }

    fun clearTextSelection() {
        if (_uiState.value.selectedTextIds.isEmpty()) return
        _uiState.update { it.copy(selectedTextIds = emptySet()) }
    }

    fun recolorSelectedTextItems(newColorArgb: Long) {
        val ids = _uiState.value.selectedTextIds
        if (ids.isEmpty()) return
        updateActivePage { page ->
            page.copy(
                textItems = page.textItems.map {
                    if (it.id in ids) it.copy(colorArgb = newColorArgb) else it
                }
            )
        }
    }

    fun duplicateSelectedTextItems() {
        val ids = _uiState.value.selectedTextIds
        if (ids.isEmpty()) return
        val newIds = LinkedHashSet<String>()
        updateActivePage { page ->
            val copies = page.textItems.filter { it.id in ids }.map { item ->
                val nid = UUID.randomUUID().toString()
                newIds.add(nid)
                item.copy(
                    id = nid,
                    xFraction = (item.xFraction + 0.03f).coerceAtMost(0.92f),
                    yFraction = (item.yFraction + 0.04f).coerceAtMost(0.92f),
                )
            }
            page.copy(textItems = page.textItems + copies)
        }
        _uiState.update { it.copy(selectedTextIds = newIds) }
    }

    fun deleteSelectedTextItems() {
        val ids = _uiState.value.selectedTextIds
        if (ids.isEmpty()) return
        updateActivePage { page ->
            page.copy(textItems = page.textItems.filterNot { it.id in ids })
        }
        _uiState.update { it.copy(selectedTextIds = emptySet()) }
    }

    fun setQuickShapeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(quickShapeEnabled = enabled) }
    }

    fun setScratchOutEnabled(enabled: Boolean) {
        _uiState.update { it.copy(scratchOutEnabled = enabled) }
    }

    fun setAutoTextEnabled(enabled: Boolean) {
        if (!enabled) {
            autoTextJob?.cancel()
            pendingAutoTextStrokeIds.clear()
            _uiState.update { it.copy(autoTextEnabled = false) }
            return
        }
        _uiState.update { it.copy(autoTextEnabled = true) }
        checkTextModelAsync(promptIfMissing = true)
    }

    fun dismissTextModelPrompt() {
        _uiState.update { it.copy(showTextModelPrompt = false) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    private fun checkTextModelAsync(promptIfMissing: Boolean) {
        viewModelScope.launch {
            val ready = handwritingRecognizer.isModelDownloaded()
            _uiState.update {
                it.copy(
                    textModelStatus = if (ready) TextModelStatus.READY else TextModelStatus.MISSING,
                    showTextModelPrompt = if (!ready && promptIfMissing) true else it.showTextModelPrompt,
                )
            }
        }
    }

    fun downloadTextModel() {
        if (_uiState.value.textModelStatus == TextModelStatus.DOWNLOADING) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    textModelStatus = TextModelStatus.DOWNLOADING,
                    showTextModelPrompt = false,
                    statusBannerMessage = "Downloading offline English handwriting pack (~20 MB)...",
                )
            }
            val result = handwritingRecognizer.downloadModel()
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        textModelStatus = TextModelStatus.READY,
                        statusBannerMessage = "Offline handwriting recognition ready",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        textModelStatus = TextModelStatus.MISSING,
                        autoTextEnabled = false,
                        statusBannerMessage = err.message ?: "Model download failed (check internet)",
                    )
                }
            }
        }
    }

    fun onInkStrokeAdded(
        strokeId: String,
        canvasW: Int,
        canvasH: Int,
        targetRightPane: Boolean,
    ) {
        if (!_uiState.value.autoTextEnabled) return
        if (autoTextTargetRightPane != targetRightPane) {
            pendingAutoTextStrokeIds.clear()
            autoTextTargetRightPane = targetRightPane
        }
        pendingAutoTextStrokeIds.add(strokeId)
        autoTextJob?.cancel()
        autoTextJob = viewModelScope.launch {
            delay(AUTO_TEXT_IDLE_MS)
            while (_uiState.value.isRecognizingText) {
                delay(150L)
            }
            val ids = pendingAutoTextStrokeIds.toSet()
            pendingAutoTextStrokeIds.clear()
            if (ids.isEmpty() || !_uiState.value.autoTextEnabled) return@launch
            val ctrl = paneController(targetRightPane)
            val strokes = ctrl.strokes.filter { it.id in ids }
            if (strokes.isEmpty()) return@launch
            runTextRecognitionOnStrokes(
                ctrl = ctrl,
                targetStrokes = strokes,
                canvasW = canvasW,
                canvasH = canvasH,
                isRightPane = targetRightPane,
                silentNoMatch = true,
            )
        }
    }

    fun convertSelectedStrokesToText(
        canvasW: Int,
        canvasH: Int,
        targetRightPane: Boolean,
    ) {
        val ctrl = paneController(targetRightPane)
        val selected = ctrl.selectedStrokes()
        if (selected.isEmpty()) {
            _uiState.update { it.copy(statusBannerMessage = "Circle words with Lasso first") }
            return
        }
        viewModelScope.launch {
            runTextRecognitionOnStrokes(
                ctrl = ctrl,
                targetStrokes = selected,
                canvasW = canvasW,
                canvasH = canvasH,
                isRightPane = targetRightPane,
                silentNoMatch = false,
            )
        }
    }

    private suspend fun runTextRecognitionOnStrokes(
        ctrl: BoardPaneController,
        targetStrokes: List<StrokeData>,
        canvasW: Int,
        canvasH: Int,
        isRightPane: Boolean,
        silentNoMatch: Boolean,
    ) {
        if (_uiState.value.isRecognizingText) return
        _uiState.update { it.copy(isRecognizingText = true) }
        val paneWidthPx = if (_uiState.value.dualModeEnabled) canvasW * 0.5f else canvasW.toFloat()
        val result = handwritingRecognizer.recognizeStrokes(
            strokes = targetStrokes,
            writingWidthPx = paneWidthPx,
            writingHeightPx = canvasH.toFloat(),
        )
        _uiState.update { it.copy(isRecognizingText = false) }
        when (result) {
            is HandwritingResult.Success -> {
                var minX = Float.MAX_VALUE
                var minY = Float.MAX_VALUE
                var maxX = -Float.MAX_VALUE
                var maxY = -Float.MAX_VALUE
                for (s in targetStrokes) {
                    for (p in s.points) {
                        if (p.x < minX) minX = p.x
                        if (p.y < minY) minY = p.y
                        if (p.x > maxX) maxX = p.x
                        if (p.y > maxY) maxY = p.y
                    }
                }
                val safeW = canvasW.coerceAtLeast(1).toFloat()
                val safeH = canvasH.coerceAtLeast(1).toFloat()
                val paneOffsetX = if (_uiState.value.dualModeEnabled && isRightPane) safeW * 0.5f else 0f
                val xf = ((paneOffsetX + minX) / safeW).coerceIn(-4f, 5f)
                val yf = (minY / safeH).coerceIn(-4f, 5f)
                val boxHeightPx = (maxY - minY).coerceAtLeast(28f)
                val approxSp = (boxHeightPx * 0.42f).coerceIn(16f, 40f)
                val inkColor = targetStrokes.firstOrNull()?.colorArgb ?: ctrl.toolState.selectedColorArgb

                val textItem = BoardTextItem(
                    id = UUID.randomUUID().toString(),
                    text = result.text,
                    xFraction = xf,
                    yFraction = yf,
                    colorArgb = inkColor,
                    fontSizeSp = approxSp,
                )
                val ids = targetStrokes.mapTo(HashSet()) { it.id }
                if (ctrl.replaceStrokesWithTextConversion(ids, textItem.id)) {
                    updateActivePage { page -> page.copy(textItems = page.textItems + textItem) }
                    _uiState.update { it.copy(statusBannerMessage = "Converted to text") }
                }
            }
            HandwritingResult.ModelNotDownloaded -> {
                _uiState.update {
                    it.copy(
                        textModelStatus = TextModelStatus.MISSING,
                        showTextModelPrompt = true,
                    )
                }
            }
            HandwritingResult.NoMatch -> {
                if (!silentNoMatch) {
                    _uiState.update { it.copy(statusBannerMessage = "No readable handwriting found") }
                }
            }
            is HandwritingResult.Error -> {
                _uiState.update { it.copy(statusBannerMessage = result.message) }
            }
        }
    }

    private fun removeTextBoxForUndo(textId: String) {
        val idx = _uiState.value.currentPageIndex
        if (idx !in pages.indices) return
        val existing = pages[idx].textItems.firstOrNull { it.id == textId } ?: return
        removedTextItemsForRedo[textId] = existing
        updateActivePage { page -> page.copy(textItems = page.textItems.filterNot { it.id == textId }) }
    }

    private fun restoreTextBoxForRedo(textId: String) {
        val item = removedTextItemsForRedo.remove(textId) ?: return
        updateActivePage { page ->
            if (page.textItems.any { it.id == textId }) page else page.copy(textItems = page.textItems + item)
        }
    }

    fun toggleGeometryTool(tool: ActiveGeometryTool) {
        _uiState.update { state ->
            val next = state.activeGeometryTools.toMutableSet()
            if (tool == ActiveGeometryTool.SET_SQUARE_45 || tool == ActiveGeometryTool.SET_SQUARE_30_60) {
                val alreadyActive = ActiveGeometryTool.SET_SQUARE_45 in next || ActiveGeometryTool.SET_SQUARE_30_60 in next
                next.remove(ActiveGeometryTool.SET_SQUARE_45)
                next.remove(ActiveGeometryTool.SET_SQUARE_30_60)
                if (!alreadyActive) next.add(tool)
            } else {
                if (tool in next) next.remove(tool) else next.add(tool)
            }
            state.copy(activeGeometryTools = next)
        }
    }

    fun switchSetSquareType(target: ActiveGeometryTool) {
        _uiState.update { state ->
            val next = state.activeGeometryTools.toMutableSet()
            next.remove(ActiveGeometryTool.SET_SQUARE_45)
            next.remove(ActiveGeometryTool.SET_SQUARE_30_60)
            next.add(target)
            state.copy(activeGeometryTools = next)
        }
    }

    fun closeGeometryTool(tool: ActiveGeometryTool) {
        _uiState.update { it.copy(activeGeometryTools = it.activeGeometryTools - tool) }
    }

    fun toggleCalculator() {
        _uiState.update { it.copy(showCalculator = !it.showCalculator) }
    }

    fun toggleTimer() {
        _uiState.update { it.copy(showTimer = !it.showTimer) }
    }

    fun setBoardBackgroundColor(colorArgb: Long) {
        _uiState.update { it.copy(backgroundColorArgb = colorArgb, isDirty = true) }
    }

    fun setBackgroundTemplate(template: BackgroundTemplate) {
        _uiState.update { it.copy(backgroundTemplate = template, isDirty = true) }
    }

    fun importCustomBackgroundImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                val dir = File(context.filesDir, "bg_images").apply { mkdirs() }
                val dest = File(dir, "bg_${boardId}_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { fos ->
                        input.copyTo(fos)
                        fos.flush()
                    }
                }
                if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
            }
            if (savedPath != null) {
                _uiState.update { it.copy(backgroundImagePath = savedPath, isDirty = true) }
            }
        }
    }

    fun clearCustomBackgroundImage() {
        _uiState.update { it.copy(backgroundImagePath = null, isDirty = true) }
    }

    private fun paneController(targetRightPane: Boolean): BoardPaneController =
        if (targetRightPane && _uiState.value.dualModeEnabled) rightController else leftController

    private fun determineContrastColor(selectedColor: Long, isDarkBackground: Boolean): Long {
        if (isDarkBackground) {
            // On dark board, if selected is very dark, force it to white
            if ((selectedColor and 0xFFFFFF) < 0x222222) return 0xFFF8FAFC
            return selectedColor
        } else {
            // On light board, if selected is very light (e.g. white), force it to a distinct blue
            if ((selectedColor and 0xFFFFFF) > 0xDDDDDD) return 0xFF2563EB
            return selectedColor
        }
    }

    fun stampCompassPoints(points: List<StrokePoint>, targetRightPane: Boolean = false) {
        if (points.size < 2) return
        val ctrl = paneController(targetRightPane)
        val stroke = StrokeData(
            id = UUID.randomUUID().toString(),
            colorArgb = ctrl.toolState.selectedColorArgb,
            strokeWidth = (ctrl.toolState.penThicknessDp * 3f).coerceAtLeast(4f),
            toolKind = StrokeToolKind.PEN_GEOMETRIC,
            points = points,
        )
        ctrl.commitStroke(stroke)
        markDirty()
    }

    fun insertShape(
        preset: BoardShapePreset,
        canvasW: Float,
        canvasH: Float,
        targetRightPane: Boolean = false,
    ) {
        val ctrl = paneController(targetRightPane)
        val paneW = if (_uiState.value.dualModeEnabled) canvasW * 0.5f else canvasW
        val strokes = VectorStampLibrary.buildShapeStrokes(
            preset = preset,
            cx = paneW * 0.5f,
            cy = canvasH * 0.48f,
            sizePx = minOf(paneW, canvasH) * 0.28f,
            colorArgb = ctrl.toolState.selectedColorArgb,
            strokeWidthPx = (ctrl.toolState.penThicknessDp * 2.5f).coerceAtLeast(4f),
        )
        ctrl.commitStrokeBatch(strokes)
        markDirty()
    }

    fun insertTable(
        rows: Int,
        cols: Int,
        canvasW: Float,
        canvasH: Float,
        targetRightPane: Boolean = false,
    ) {
        val ctrl = paneController(targetRightPane)
        val paneW = if (_uiState.value.dualModeEnabled) canvasW * 0.5f else canvasW
        val strokes = VectorStampLibrary.buildTableStrokes(
            rows = rows,
            cols = cols,
            cx = paneW * 0.5f,
            cy = canvasH * 0.48f,
            totalW = paneW * 0.46f,
            totalH = canvasH * 0.42f,
            colorArgb = ctrl.toolState.selectedColorArgb,
            strokeWidthPx = 4f,
        )
        ctrl.commitStrokeBatch(strokes)
        markDirty()
    }

    fun insertCoordinateGraph(
        equation: String?,
        canvasW: Float,
        canvasH: Float,
        targetRightPane: Boolean = false,
    ) {
        val ctrl = paneController(targetRightPane)
        val paneW = if (_uiState.value.dualModeEnabled) canvasW * 0.5f else canvasW
        val strokes = VectorStampLibrary.buildCoordinateAxesAndGraphStrokes(
            equation = equation,
            cx = paneW * 0.5f,
            cy = canvasH * 0.48f,
            axisHalfSpanPx = minOf(paneW, canvasH) * 0.34f,
            axisColorArgb = if (_uiState.value.backgroundColorArgb == 0xFF0F172A.toLong()) 0xFFF8FAFC else 0xFF1E293B,
            curveColorArgb = determineContrastColor(ctrl.toolState.selectedColorArgb, _uiState.value.backgroundColorArgb == 0xFF0F172A.toLong()),
            strokeWidthPx = 3.5f,
        )
        ctrl.commitStrokeBatch(strokes)
        markDirty()
    }

    fun addTextBox(text: String, fontSizeSp: Float = 20f) {
        val item = BoardTextItem(
            id = UUID.randomUUID().toString(),
            text = text,
            xFraction = 0.22f,
            yFraction = 0.28f,
            colorArgb = leftController.toolState.selectedColorArgb,
            fontSizeSp = fontSizeSp,
        )
        updateActivePage { page ->
            page.copy(textItems = page.textItems + item)
        }
    }

    fun moveTextBox(id: String, xf: Float, yf: Float) {
        updateActivePage { page ->
            page.copy(
                textItems = page.textItems.map {
                    if (it.id == id) it.copy(xFraction = xf, yFraction = yf) else it
                }
            )
        }
    }

    fun updateTextBoxText(id: String, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) {
            deleteTextBox(id)
            return
        }
        updateActivePage { page ->
            page.copy(
                textItems = page.textItems.map {
                    if (it.id == id) it.copy(text = trimmed) else it
                }
            )
        }
    }

    fun deleteTextBox(id: String) {
        updateActivePage { page ->
            page.copy(textItems = page.textItems.filterNot { it.id == id })
        }
    }

    fun addStudyTape() {
        val tape = StudyTapeItem(id = UUID.randomUUID().toString())
        updateActivePage { page ->
            page.copy(studyTapes = page.studyTapes + tape)
        }
    }

    fun moveStudyTape(id: String, xf: Float, yf: Float) {
        updateActivePage { page ->
            page.copy(
                studyTapes = page.studyTapes.map {
                    if (it.id == id) it.copy(xFraction = xf, yFraction = yf) else it
                }
            )
        }
    }

    fun toggleStudyTapeReveal(id: String) {
        updateActivePage { page ->
            page.copy(
                studyTapes = page.studyTapes.map {
                    if (it.id == id) it.copy(isRevealed = !it.isRevealed) else it
                }
            )
        }
    }

    fun deleteStudyTape(id: String) {
        updateActivePage { page ->
            page.copy(studyTapes = page.studyTapes.filterNot { it.id == id })
        }
    }

    fun snipCurrentPdfPageToBoard(context: Context) {
        snipCurrentPdfRegionToBoard(context, 0f, 0f, 1f, 1f)
    }

    fun snipCurrentPdfRegionToBoard(
        context: Context,
        leftFrac: Float,
        topFrac: Float,
        rightFrac: Float,
        bottomFrac: Float,
    ) {
        val pdf = _uiState.value.pdfAttachment ?: return
        val safeLeft = minOf(leftFrac, rightFrac).coerceIn(0f, 1f)
        val safeTop = minOf(topFrac, bottomFrac).coerceIn(0f, 1f)
        val safeRight = maxOf(leftFrac, rightFrac).coerceIn(0f, 1f)
        val safeBottom = maxOf(topFrac, bottomFrac).coerceIn(0f, 1f)

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val renderer = LazyPdfPageRenderer(context.applicationContext)
                try {
                    renderer.open(pdf.sourceUriOrPath)
                    val src = renderer.renderPage(pdf.currentPage, 1080) ?: return@withContext null
                    val cropX = (safeLeft * src.width).roundToInt().coerceIn(0, (src.width - 1).coerceAtLeast(0))
                    val cropY = (safeTop * src.height).roundToInt().coerceIn(0, (src.height - 1).coerceAtLeast(0))
                    val cropRight = (safeRight * src.width).roundToInt().coerceIn(cropX + 1, src.width)
                    val cropBottom = (safeBottom * src.height).roundToInt().coerceIn(cropY + 1, src.height)
                    val cropW = (cropRight - cropX).coerceAtLeast(1)
                    val cropH = (cropBottom - cropY).coerceAtLeast(1)
                    val isFullPage = cropX == 0 && cropY == 0 && cropW == src.width && cropH == src.height
                    val cropped = if (isFullPage) {
                        src
                    } else {
                        Bitmap.createBitmap(src, cropX, cropY, cropW, cropH)
                    }
                    try {
                        val dir = File(context.filesDir, "snips").apply { mkdirs() }
                        val out = File(dir, "snip_${UUID.randomUUID().toString().take(8)}.png")
                        FileOutputStream(out).use { fos ->
                            cropped.compress(Bitmap.CompressFormat.PNG, 95, fos)
                            fos.flush()
                        }
                        val aspect = cropW.toFloat() / cropH.toFloat().coerceAtLeast(1f)
                        out.absolutePath to aspect
                    } finally {
                        if (!isFullPage && !cropped.isRecycled) {
                            cropped.recycle()
                        }
                    }
                } catch (_: Exception) {
                    // Corrupted/invalid PDF or render failure — fail silently,
                    // never crash the board.
                    null
                } finally {
                    runCatching { renderer.close() }
                }
            }
            if (result != null) {
                val (snipPath, aspectRatio) = result
                val defaultWidthFraction = when {
                    aspectRatio < 0.85f -> 0.24f
                    aspectRatio > 2.0f -> 0.40f
                    else -> 0.32f
                }
                val snip = BoardImageSnip(
                    id = UUID.randomUUID().toString(),
                    imagePath = snipPath,
                    xFraction = 0.08f,
                    yFraction = 0.16f,
                    widthFraction = defaultWidthFraction,
                    aspectRatio = aspectRatio,
                )
                updateActivePage { page ->
                    page.copy(imageSnips = page.imageSnips + snip)
                }
            }
        }
    }

    fun moveImageSnip(id: String, xf: Float, yf: Float, wf: Float) {
        updateActivePage { page ->
            page.copy(
                imageSnips = page.imageSnips.map {
                    if (it.id == id) it.copy(xFraction = xf, yFraction = yf, widthFraction = wf) else it
                }
            )
        }
    }

    fun deleteImageSnip(id: String) {
        updateActivePage { page ->
            page.copy(imageSnips = page.imageSnips.filterNot { it.id == id })
        }
    }

    private fun updateActivePage(transform: (BoardPage) -> BoardPage) {
        snapshotCurrentPageFromControllers()
        val idx = _uiState.value.currentPageIndex
        if (idx !in pages.indices) return
        val updated = transform(pages[idx])
        pages[idx] = updated
        _uiState.update {
            it.copy(
                currentTextItems = updated.textItems,
                currentStudyTapes = updated.studyTapes,
                currentImageSnips = updated.imageSnips,
                isDirty = true,
            )
        }
    }

    fun previousPage() {
        val current = _uiState.value.currentPageIndex
        if (current <= 0) return
        switchToPage(current - 1)
    }

    fun nextPage() {
        val current = _uiState.value.currentPageIndex
        if (current >= pages.lastIndex) return
        switchToPage(current + 1)
    }

    fun addAndSwitchToNewPage() {
        snapshotCurrentPageFromControllers()
        val newPage = BoardPage(id = UUID.randomUUID().toString())
        pages.add(newPage)
        val newIndex = pages.lastIndex
        bindActivePageToControllers(newIndex)
        _uiState.update {
            it.copy(
                currentPageIndex = newIndex,
                pageCount = pages.size,
                pagePreviews = buildPagePreviews(),
                isDirty = true,
                leftToolState = leftController.toolState,
                rightToolState = rightController.toolState,
                currentTextItems = newPage.textItems,
                currentStudyTapes = newPage.studyTapes,
                currentImageSnips = newPage.imageSnips,
            )
        }
        saveNowAsync()
    }

    fun goToPage(index: Int) {
        if (index == _uiState.value.currentPageIndex) return
        switchToPage(index)
    }

    fun duplicatePage(index: Int) {
        snapshotCurrentPageFromControllers()
        if (index !in pages.indices) return
        val source = pages[index]
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            strokes = source.strokes.map { it.copy(id = UUID.randomUUID().toString()) },
            secondaryStrokes = source.secondaryStrokes.map { it.copy(id = UUID.randomUUID().toString()) },
            textItems = source.textItems.map { it.copy(id = UUID.randomUUID().toString()) },
            studyTapes = source.studyTapes.map { it.copy(id = UUID.randomUUID().toString()) },
            imageSnips = source.imageSnips.map { it.copy(id = UUID.randomUUID().toString()) },
        )
        val insertIndex = index + 1
        pages.add(insertIndex, copy)
        bindActivePageToControllers(insertIndex)
        _uiState.update {
            it.copy(
                currentPageIndex = insertIndex,
                pageCount = pages.size,
                pagePreviews = buildPagePreviews(),
                isDirty = true,
                leftToolState = leftController.toolState,
                rightToolState = rightController.toolState,
                currentTextItems = copy.textItems,
                currentStudyTapes = copy.studyTapes,
                currentImageSnips = copy.imageSnips,
            )
        }
        saveNowAsync()
    }

    fun deletePage(index: Int) {
        if (pages.size <= 1 || index !in pages.indices) return
        snapshotCurrentPageFromControllers()
        pages.removeAt(index)
        val nextIndex = _uiState.value.currentPageIndex.coerceIn(0, pages.lastIndex)
        bindActivePageToControllers(nextIndex)
        val page = pages[nextIndex]
        _uiState.update {
            it.copy(
                currentPageIndex = nextIndex,
                pageCount = pages.size,
                pagePreviews = buildPagePreviews(),
                isDirty = true,
                leftToolState = leftController.toolState,
                rightToolState = rightController.toolState,
                currentTextItems = page.textItems,
                currentStudyTapes = page.studyTapes,
                currentImageSnips = page.imageSnips,
            )
        }
        saveNowAsync()
    }

    fun refreshPagePreviews() {
        snapshotCurrentPageFromControllers()
        _uiState.update { it.copy(pagePreviews = buildPagePreviews()) }
    }

    private fun buildPagePreviews(): List<PageNavPreview> =
        pages.mapIndexed { idx, p ->
            PageNavPreview(
                index = idx,
                strokes = p.strokes.filter { !it.isEraser }.takeLast(120),
                strokeCount = p.strokes.count { !it.isEraser } + p.secondaryStrokes.count { !it.isEraser },
            )
        }

    private fun switchToPage(targetIndex: Int) {
        if (targetIndex !in pages.indices) return
        val wasDirty = _uiState.value.isDirty
        snapshotCurrentPageFromControllers()
        bindActivePageToControllers(targetIndex)
        val page = pages[targetIndex]
        _uiState.update {
            it.copy(
                currentPageIndex = targetIndex,
                pageCount = pages.size,
                pagePreviews = buildPagePreviews(),
                leftToolState = leftController.toolState,
                rightToolState = rightController.toolState,
                currentTextItems = page.textItems,
                currentStudyTapes = page.studyTapes,
                currentImageSnips = page.imageSnips,
            )
        }
        if (wasDirty) {
            saveNowAsync()
        }
    }

    fun attachPdf(sourceId: String, displayName: String, sourceUriOrPath: String) {
        val existing = _uiState.value.pdfAttachment
        if (existing != null && existing.sourceId == sourceId) {
            _uiState.update {
                it.copy(
                    pdfAttachment = existing.copy(
                        sourceUriOrPath = sourceUriOrPath,
                        isMinimized = false,
                    ),
                    isDirty = true,
                )
            }
            saveNowAsync()
            return
        }

        pdfAnnotations.clear()
        pdfInkController.loadStrokes(emptyList(), resetHistory = true)
        syncToolSelectionToPdfOverlay(leftController.toolState)

        val attachment = PdfAttachment(
            sourceId = sourceId,
            displayName = displayName,
            sourceUriOrPath = sourceUriOrPath,
            currentPage = 0,
            windowXFraction = 0.50f,
            windowYFraction = 0.12f,
            windowWidthFraction = 0.44f,
            windowHeightFraction = 0.72f,
            isMinimized = false,
            annotationsByPdfPage = emptyMap(),
        )
        _uiState.update {
            it.copy(
                pdfAttachment = attachment,
                isDirty = true,
            )
        }
        saveNowAsync()
    }

    fun setPdfPage(targetPage: Int, totalPdfPages: Int) {
        val currentPdf = _uiState.value.pdfAttachment ?: return
        val clamped = targetPage.coerceIn(0, (totalPdfPages - 1).coerceAtLeast(0))
        if (clamped == currentPdf.currentPage) return

        snapshotCurrentPdfPageAnnotations()
        pdfInkController.loadStrokes(pdfAnnotations[clamped].orEmpty(), resetHistory = true)
        syncToolSelectionToPdfOverlay(leftController.toolState)

        _uiState.update {
            it.copy(
                pdfAttachment = currentPdf.copy(
                    currentPage = clamped,
                    annotationsByPdfPage = pdfAnnotations.toMap(),
                ),
                isDirty = true,
            )
        }
    }

    fun updatePdfWindowGeometry(
        xFraction: Float,
        yFraction: Float,
        widthFraction: Float,
        heightFraction: Float,
    ) {
        val currentPdf = _uiState.value.pdfAttachment ?: return
        _uiState.update {
            it.copy(
                pdfAttachment = currentPdf.copy(
                    windowXFraction = xFraction.coerceIn(0f, 0.92f),
                    windowYFraction = yFraction.coerceIn(0f, 0.92f),
                    windowWidthFraction = widthFraction.coerceIn(0.24f, 0.96f),
                    windowHeightFraction = heightFraction.coerceIn(0.26f, 0.92f),
                ),
                isDirty = true,
            )
        }
    }

    fun setPdfMinimized(minimized: Boolean) {
        val currentPdf = _uiState.value.pdfAttachment ?: return
        _uiState.update {
            it.copy(
                pdfAttachment = currentPdf.copy(isMinimized = minimized),
                isDirty = true,
            )
        }
    }

    fun closePdf() {
        pdfAnnotations.clear()
        pdfInkController.loadStrokes(emptyList(), resetHistory = true)
        _uiState.update {
            it.copy(
                pdfAttachment = null,
                isDirty = true,
            )
        }
        saveNowAsync()
    }

    fun clearLeftBoard() {
        if (leftController.clearBoard()) {
            markDirty()
        }
    }

    fun clearRightBoard() {
        if (rightController.clearBoard()) {
            markDirty()
        }
    }

    fun buildSnapshotForExport(): BoardDocument? {
        val doc = document ?: return null
        snapshotCurrentPageFromControllers()
        val state = _uiState.value
        return doc.copy(
            backgroundColorArgb = state.backgroundColorArgb,
            backgroundTemplate = state.backgroundTemplate,
            backgroundImagePath = state.backgroundImagePath,
            pages = pages.toList(),
        )
    }

    fun saveNowAsync() {
        viewModelScope.launch {
            saveNowSuspend()
        }
    }

    /**
     * Returns the number of truly empty extra pages that can be safely deleted on exit.
     * Always preserves at least 1 page.
     */
    fun countEmptyPages(): Int {
        snapshotCurrentPageFromControllers()
        if (pages.size <= 1) return 0
        val emptyCount = pages.count(::isPageTrulyEmpty)
        return emptyCount.coerceAtMost(pages.size - 1)
    }

    /**
     * Deletes truly empty extra pages (preserving at least 1 page), updates state, and atomic-saves.
     */
    suspend fun deleteEmptyPagesAndSave() {
        snapshotCurrentPageFromControllers()
        if (pages.size > 1) {
            val nonEmpty = pages.filterNot(::isPageTrulyEmpty)
            val kept = if (nonEmpty.isNotEmpty()) nonEmpty else listOf(pages.first())
            if (kept.size < pages.size) {
                pages.clear()
                pages.addAll(kept)
                val nextIndex = _uiState.value.currentPageIndex.coerceIn(0, pages.lastIndex)
                bindActivePageToControllers(nextIndex)
                _uiState.update { state ->
                    state.copy(
                        currentPageIndex = nextIndex,
                        pageCount = pages.size,
                        isDirty = true,
                    )
                }
            }
        }
        saveNowSuspend(forceIfDirty = true)
    }

    private fun isPageTrulyEmpty(page: BoardPage): Boolean {
        return page.strokes.isEmpty() &&
            page.secondaryStrokes.isEmpty() &&
            page.textItems.isEmpty() &&
            page.studyTapes.isEmpty() &&
            page.imageSnips.isEmpty()
    }

    suspend fun saveBeforeExit() {
        saveNowSuspend(forceIfDirty = true)
    }

    private suspend fun saveNowSuspend(forceIfDirty: Boolean = false) {
        val doc = document ?: return
        snapshotCurrentPageFromControllers()
        snapshotCurrentPdfPageAnnotations()
        val state = _uiState.value
        if (!state.isDirty && !forceIfDirty) return

        val latestPdf = state.pdfAttachment?.copy(
            annotationsByPdfPage = pdfAnnotations.toMap(),
        )
        val updatedDoc = doc.copy(
            title = state.title,
            backgroundColorArgb = state.backgroundColorArgb,
            backgroundTemplate = state.backgroundTemplate,
            backgroundImagePath = state.backgroundImagePath,
            pages = pages.toList(),
            pdfAttachment = latestPdf,
        )
        val saved = repository.saveBoard(updatedDoc)
        document = saved
        _uiState.update {
            it.copy(
                isDirty = false,
                pdfAttachment = latestPdf,
                lastSavedAtMillis = saved.updatedAtMillis,
            )
        }
    }

    private fun snapshotCurrentPageFromControllers() {
        val idx = _uiState.value.currentPageIndex
        if (idx !in pages.indices) return
        val currentPage = pages[idx]
        pages[idx] = currentPage.copy(
            strokes = leftController.strokes.toList(),
            secondaryStrokes = rightController.strokes.toList(),
        )
    }

    private fun snapshotCurrentPdfPageAnnotations() {
        val currentPdf = _uiState.value.pdfAttachment ?: return
        val strokes = pdfInkController.strokes.toList()
        if (strokes.isEmpty()) {
            pdfAnnotations.remove(currentPdf.currentPage)
        } else {
            pdfAnnotations[currentPdf.currentPage] = strokes
        }
    }

    private fun bindActivePageToControllers(pageIndex: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        leftController.loadStrokes(page.strokes, resetHistory = true)
        rightController.loadStrokes(page.secondaryStrokes, resetHistory = true)
    }

    private fun syncToolSelectionToPdfOverlay(source: PaneToolState) {
        pdfInkController.syncToolFrom(source)
    }

    private fun syncToolStates() {
        _uiState.update {
            it.copy(
                leftToolState = leftController.toolState,
                rightToolState = rightController.toolState,
            )
        }
    }

    class Factory(
        private val boardId: String,
        private val repository: BoardRepository,
        private val uiSettingsStore: UiSettingsStore? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(WhiteboardViewModel::class.java)) {
                return WhiteboardViewModel(boardId, repository, uiSettingsStore) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    override fun onCleared() {
        autoTextJob?.cancel()
        handwritingRecognizer.release()
        super.onCleared()
    }

    companion object {
        private const val AUTO_SAVE_INTERVAL_MS = 10_000L
        private const val AUTO_TEXT_IDLE_MS = 1400L
    }
}
