package com.kazhdyy.whiteboard.ui.board

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kazhdyy.whiteboard.R
import com.kazhdyy.whiteboard.canvas.BoardPaneController
import com.kazhdyy.whiteboard.canvas.BoardShapePreset
import com.kazhdyy.whiteboard.canvas.BoardTool
import com.kazhdyy.whiteboard.canvas.DualBoardContainerView
import com.kazhdyy.whiteboard.canvas.EraserStyle
import com.kazhdyy.whiteboard.canvas.PalmEraseSensitivity
import com.kazhdyy.whiteboard.canvas.PaneToolState
import com.kazhdyy.whiteboard.canvas.PenStyle
import com.kazhdyy.whiteboard.canvas.SnapEdge
import com.kazhdyy.whiteboard.canvas.WhiteboardCanvasView
import com.kazhdyy.whiteboard.data.BoardRepository
import com.kazhdyy.whiteboard.data.UiSettingsStore
import com.kazhdyy.whiteboard.data.UiSizePreset
import com.kazhdyy.whiteboard.export.BoardExporter
import com.kazhdyy.whiteboard.model.BackgroundTemplate
import com.kazhdyy.whiteboard.ui.icons.DrawableIconMap
import com.kazhdyy.whiteboard.ui.icons.KazhdyyIcons
import com.kazhdyy.whiteboard.ui.icons.KazhdyyInkColors
import com.kazhdyy.whiteboard.ui.pdf.ContentLibrarySheet
import com.kazhdyy.whiteboard.ui.pdf.FloatingPdfWindow
import com.kazhdyy.whiteboard.ui.theme.KazhdyyTokens
import com.kazhdyy.whiteboard.ui.tools.ExtraToolsSheet
import com.kazhdyy.whiteboard.ui.tools.FloatingCountdownTimer
import com.kazhdyy.whiteboard.ui.tools.FloatingMiniCalculator
import com.kazhdyy.whiteboard.ui.tools.GeometryInstrumentsLayer
import com.kazhdyy.whiteboard.ui.tools.LassoSelectionActionPill
import com.kazhdyy.whiteboard.ui.tools.PageItemsOverlayLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// Dark Black Smartboard UI with Thin Crisp White Outline
private object DockPalette {
    val DockBrush = Brush.verticalGradient(
        listOf(Color(0xFF0E1015), Color(0xFF08090C)),
    )
    val HeaderBrush = Brush.horizontalGradient(
        listOf(Color(0xFF14171F), Color(0xFF0D0F14)),
    )
    val CardWhite = Color(0xFF171A22)
    val BorderLight = Color.White.copy(alpha = 0.20f)
    val SwatchTrayDark = Color(0xFF07080B)
    val IconInk = Color(0xFFF4F4F5)
    val IconMuted = Color(0xFF525866)
    val Divider = Color.White.copy(alpha = 0.14f)
    val AccentBlue = Color(0xFF3B82F6)
    val AccentTeal = Color(0xFF14B8A6)
    val AccentIndigo = Color(0xFF818CF8)
    val AccentSky = Color(0xFF38BDF8)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentDanger = Color(0xFFF87171)
}

private val SWATCH_GRID_COLORS = KazhdyyInkColors.ALL

private val PEN_THICKNESS_PRESETS = listOf(2.5f, 4.5f, 8f, 13f)
private val HIGHLIGHTER_THICKNESS_PRESETS = listOf(14f, 22f, 32f)
private val ERASER_THICKNESS_PRESETS = listOf(18f, 28f, 44f)

private enum class ActivePopover {
    NONE,
    SELECT,
    PEN,
    HIGHLIGHTER,
    ERASER,
    SHAPES,
}

@Composable
fun WhiteboardScreen(
    boardId: String,
    repository: BoardRepository,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val settingsStore = remember(context) { UiSettingsStore(context) }
    val vm: WhiteboardViewModel = viewModel(
        key = "board_$boardId",
        factory = WhiteboardViewModel.Factory(boardId, repository, settingsStore),
    )
    val uiState by vm.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                vm.saveNowAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var emptyPagesPromptCount by remember { mutableIntStateOf(0) }
    var twoFingerZoomEnabled by remember { mutableStateOf(!uiState.multiWriteEnabled) }

    LaunchedEffect(uiState.multiWriteEnabled) {
        if (uiState.multiWriteEnabled && twoFingerZoomEnabled) {
            twoFingerZoomEnabled = false
        }
    }

    val toggleTwoFingerZoom: (Boolean) -> Unit = { enabled ->
        twoFingerZoomEnabled = enabled
        if (enabled && uiState.multiWriteEnabled) {
            vm.setMultiWriteEnabled(false)
        }
    }
    val toggleMultiWrite: (Boolean) -> Unit = { enabled ->
        if (enabled) {
            twoFingerZoomEnabled = false
        }
        vm.setMultiWriteEnabled(enabled)
    }

    val saveAndExit: () -> Unit = {
        val emptyCount = vm.countEmptyPages()
        if (emptyCount > 0) {
            emptyPagesPromptCount = emptyCount
        } else {
            scope.launch {
                vm.saveBeforeExit()
                onNavigateBack()
            }
        }
    }

    BackHandler(onBack = saveAndExit)

    var leftGestureToast by remember { mutableStateOf<String?>(null) }
    var rightGestureToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(leftGestureToast) {
        if (leftGestureToast != null) {
            delay(800)
            leftGestureToast = null
        }
    }
    LaunchedEffect(rightGestureToast) {
        if (rightGestureToast != null) {
            delay(800)
            rightGestureToast = null
        }
    }

    var showExtraToolsSheet by remember { mutableStateOf(false) }
    var showContentSheet by remember { mutableStateOf(false) }
    var showMenuPopover by remember { mutableStateOf(false) }
    var showPageNavigator by remember { mutableStateOf(false) }
    var isDockSwapped by remember { mutableStateOf(false) }
    val flamePhase by rememberFireAnimationPhase()

    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearStatusBanner()
        }
    }

    var leftPopover by remember { mutableStateOf(ActivePopover.NONE) }
    var rightPopover by remember { mutableStateOf(ActivePopover.NONE) }
    var lastTouchedRightPane by remember { mutableStateOf(false) }

    var activeSnapEdges by remember { mutableStateOf<List<SnapEdge>>(emptyList()) }
    var canvasWidthPx by remember { mutableIntStateOf(1280) }
    var canvasHeightPx by remember { mutableIntStateOf(720) }

    val uiScale by animateFloatAsState(
        targetValue = uiState.uiSizePreset.scale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "uiScale",
    )

    val bgColor = Color(uiState.backgroundColorArgb)
    val closeAllPopovers: () -> Unit = {
        showMenuPopover = false
        showPageNavigator = false
        leftPopover = ActivePopover.NONE
        rightPopover = ActivePopover.NONE
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        canvasWidthPx = constraints.maxWidth.coerceAtLeast(1)
        canvasHeightPx = constraints.maxHeight.coerceAtLeast(1)

        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        } else {
            // 1. Drawing Canvas Layer (Single Mode OR True Simultaneous Dual Boards)
            if (!uiState.dualModeEnabled) {
                Box(modifier = Modifier.fillMaxSize()) {
                    WhiteboardCanvasSurface(
                        controller = vm.leftController,
                        pageKey = uiState.currentPageIndex,
                        backgroundColorArgb = uiState.backgroundColorArgb,
                        backgroundTemplate = uiState.backgroundTemplate,
                        backgroundImagePath = uiState.backgroundImagePath,
                        palmSensitivity = uiState.palmSensitivity,
                        gesturesEnabled = uiState.gesturesEnabled,
                        twoFingerZoomEnabled = twoFingerZoomEnabled,
                        multiWriteEnabled = uiState.multiWriteEnabled,
                        quickShapeEnabled = uiState.quickShapeEnabled,
                        scratchOutEnabled = uiState.scratchOutEnabled,
                        snapEdges = activeSnapEdges,
                        zoomScale = uiState.zoomScale,
                        panOffsetX = uiState.panOffsetX,
                        panOffsetY = uiState.panOffsetY,
                        showCenterWatermark = true,
                        onPaneInteracted = {
                            lastTouchedRightPane = false
                            closeAllPopovers()
                        },
                        onStrokeCommitted = { vm.markDirty() },
                        onInkStrokeAdded = { strokeId ->
                            vm.onInkStrokeAdded(strokeId, canvasWidthPx, canvasHeightPx, targetRightPane = false)
                        },
                        onViewportChanged = { z, px, py -> vm.updateViewport(z, px, py) },
                        onSelectionRect = { l, t, r, b -> vm.selectTextItemsInRect(l, t, r, b, canvasWidthPx, canvasHeightPx) },
                        onSelectionPolygon = { poly -> vm.selectTextItemsInPolygon(poly, canvasWidthPx, canvasHeightPx) },
                        onSelectionCleared = { vm.clearTextSelection() },
                        onGestureFeedback = { fb ->
                            leftGestureToast = when (fb) {
                                WhiteboardCanvasView.GestureFeedback.UNDO -> "Undo"
                                WhiteboardCanvasView.GestureFeedback.REDO -> "Redo"
                                WhiteboardCanvasView.GestureFeedback.UNDO_EMPTY -> "Nothing to undo"
                                WhiteboardCanvasView.GestureFeedback.REDO_EMPTY -> "Nothing to redo"
                                WhiteboardCanvasView.GestureFeedback.SHAPE_SNAPPED -> "Shape Snapped"
                                WhiteboardCanvasView.GestureFeedback.SCRATCH_ERASED -> "Scratched Out"
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    GestureFeedbackBadge(
                        label = leftGestureToast,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 56.dp),
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    DualBoardCanvasSurface(
                        leftController = vm.leftController,
                        rightController = vm.rightController,
                        pageKey = uiState.currentPageIndex,
                        backgroundColorArgb = uiState.backgroundColorArgb,
                        backgroundTemplate = uiState.backgroundTemplate,
                        backgroundImagePath = uiState.backgroundImagePath,
                        palmSensitivity = uiState.palmSensitivity,
                        gesturesEnabled = uiState.gesturesEnabled,
                        twoFingerZoomEnabled = twoFingerZoomEnabled,
                        multiWriteEnabled = uiState.multiWriteEnabled,
                        quickShapeEnabled = uiState.quickShapeEnabled,
                        scratchOutEnabled = uiState.scratchOutEnabled,
                        onLeftInteracted = {
                            lastTouchedRightPane = false
                            closeAllPopovers()
                        },
                        onRightInteracted = {
                            lastTouchedRightPane = true
                            closeAllPopovers()
                        },
                        onStrokeCommitted = { vm.markDirty() },
                        onLeftInkStrokeAdded = { strokeId ->
                            vm.onInkStrokeAdded(strokeId, canvasWidthPx, canvasHeightPx, targetRightPane = false)
                        },
                        onRightInkStrokeAdded = { strokeId ->
                            vm.onInkStrokeAdded(strokeId, canvasWidthPx, canvasHeightPx, targetRightPane = true)
                        },
                        onLeftGestureFeedback = { fb ->
                            leftGestureToast = when (fb) {
                                WhiteboardCanvasView.GestureFeedback.UNDO -> "Undo"
                                WhiteboardCanvasView.GestureFeedback.REDO -> "Redo"
                                WhiteboardCanvasView.GestureFeedback.UNDO_EMPTY -> "Nothing to undo"
                                WhiteboardCanvasView.GestureFeedback.REDO_EMPTY -> "Nothing to redo"
                                WhiteboardCanvasView.GestureFeedback.SHAPE_SNAPPED -> "Shape"
                                WhiteboardCanvasView.GestureFeedback.SCRATCH_ERASED -> "Erased"
                            }
                        },
                        onRightGestureFeedback = { fb ->
                            rightGestureToast = when (fb) {
                                WhiteboardCanvasView.GestureFeedback.UNDO -> "Undo"
                                WhiteboardCanvasView.GestureFeedback.REDO -> "Redo"
                                WhiteboardCanvasView.GestureFeedback.UNDO_EMPTY -> "Nothing to undo"
                                WhiteboardCanvasView.GestureFeedback.REDO_EMPTY -> "Nothing to redo"
                                WhiteboardCanvasView.GestureFeedback.SHAPE_SNAPPED -> "Shape"
                                WhiteboardCanvasView.GestureFeedback.SCRATCH_ERASED -> "Erased"
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            GestureFeedbackBadge(
                                label = leftGestureToast,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 60.dp),
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            GestureFeedbackBadge(
                                label = rightGestureToast,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 60.dp),
                            )
                        }
                    }

                    TopCenterDualWatermark(
                        backgroundColorArgb = uiState.backgroundColorArgb,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .safeDrawingPadding()
                            .padding(top = (54f * uiScale).dp),
                    )
                }
            }
        }

        // 1b. Pinned PDF Document Card Layer (shares exact (0,0) origin & world transform with WhiteboardCanvasView)
        if (!uiState.isLoading) {
            uiState.pdfAttachment?.let { attachment ->
                FloatingPdfWindow(
                    attachment = attachment,
                    pdfInkController = vm.pdfInkController,
                    activeToolbarState = uiState.leftToolState,
                    simpleViewEnabled = uiState.simpleViewEnabled,
                    palmSensitivity = uiState.palmSensitivity,
                    gesturesEnabled = uiState.gesturesEnabled,
                    scratchOutEnabled = uiState.scratchOutEnabled,
                    zoomScale = uiState.zoomScale,
                    panOffsetX = uiState.panOffsetX,
                    panOffsetY = uiState.panOffsetY,
                    onViewportChanged = { z, px, py -> vm.updateViewport(z, px, py) },
                    onGeometryChanged = { xf, yf, wf, hf ->
                        vm.updatePdfWindowGeometry(xf, yf, wf, hf)
                    },
                    onPageChanged = { targetPage, totalPdfPages ->
                        vm.setPdfPage(targetPage, totalPdfPages)
                    },
                    onToggleMinimized = { minimized ->
                        vm.setPdfMinimized(minimized)
                    },
                    onClose = { vm.closePdf() },
                    onSnipToBoard = { vm.snipCurrentPdfPageToBoard(context) },
                    onSnipRegionToBoard = { lf, tf, rf, bf ->
                        vm.snipCurrentPdfRegionToBoard(context, lf, tf, rf, bf)
                    },
                    onPdfStrokeCommitted = { vm.markDirty() },
                    onSelectDarkInkForPdf = { vm.leftController.selectColor(0xFF0F172AL) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // 2. UI & Classroom Overlays Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            val leftSelectActive = uiState.leftToolState.selectedTool == BoardTool.SELECT ||
                uiState.leftToolState.selectedTool == BoardTool.LASSO
            PageItemsOverlayLayer(
                textItems = uiState.currentTextItems,
                studyTapes = uiState.currentStudyTapes,
                imageSnips = uiState.currentImageSnips,
                simpleViewEnabled = uiState.simpleViewEnabled,
                selectModeActive = leftSelectActive,
                selectedTextIds = uiState.selectedTextIds,
                zoomScale = if (uiState.dualModeEnabled) 1f else uiState.zoomScale,
                panOffsetX = if (uiState.dualModeEnabled) 0f else uiState.panOffsetX,
                panOffsetY = if (uiState.dualModeEnabled) 0f else uiState.panOffsetY,
                onSelectText = { id -> vm.selectSingleTextItem(id) },
                onMoveText = { id, xf, yf -> vm.moveTextBox(id, xf, yf) },
                onEditText = { id, newText -> vm.updateTextBoxText(id, newText) },
                onDeleteText = { id -> vm.deleteTextBox(id) },
                onMoveTape = { id, xf, yf -> vm.moveStudyTape(id, xf, yf) },
                onToggleTapeReveal = { id -> vm.toggleStudyTapeReveal(id) },
                onDeleteTape = { id -> vm.deleteStudyTape(id) },
                onMoveSnip = { id, xf, yf, wf -> vm.moveImageSnip(id, xf, yf, wf) },
                onDeleteSnip = { id -> vm.deleteImageSnip(id) },
                modifier = Modifier.fillMaxSize(),
            )

            if (!uiState.simpleViewEnabled && uiState.activeGeometryTools.isNotEmpty()) {
                GeometryInstrumentsLayer(
                    activeTools = uiState.activeGeometryTools,
                    onSnapEdgesUpdated = { activeSnapEdges = it },
                    onDrawCompassCircle = { pts -> vm.stampCompassPoints(pts, lastTouchedRightPane) },
                    onSwitchSetSquare = { target -> vm.switchSetSquareType(target) },
                    onCloseTool = { tool -> vm.closeGeometryTool(tool) },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (!uiState.simpleViewEnabled) {
                FloatingMiniCalculator(
                    visible = uiState.showCalculator,
                    onClose = { vm.toggleCalculator() },
                )
                FloatingCountdownTimer(
                    visible = uiState.showTimer,
                    onClose = { vm.toggleTimer() },
                )
            }

            // Selection Action Bars (works on strokes AND frameless text/formula items!)
            if (!uiState.dualModeEnabled) {
                LassoSelectionActionPill(
                    visible = !uiState.simpleViewEnabled &&
                        (uiState.leftToolState.hasLassoSelection || uiState.selectedTextIds.isNotEmpty()),
                    isRecognizingText = uiState.isRecognizingText,
                    onRecolor = { color ->
                        var changed = vm.leftController.recolorSelectedStrokes(color)
                        if (uiState.selectedTextIds.isNotEmpty()) {
                            vm.recolorSelectedTextItems(color)
                            changed = true
                        }
                        if (changed) vm.markDirty()
                    },
                    onConvertToText = {
                        vm.convertSelectedStrokesToText(canvasWidthPx, canvasHeightPx, targetRightPane = false)
                    },
                    onDuplicate = {
                        var changed = vm.leftController.duplicateSelectedStrokes(28f)
                        if (uiState.selectedTextIds.isNotEmpty()) {
                            vm.duplicateSelectedTextItems()
                            changed = true
                        }
                        if (changed) vm.markDirty()
                    },
                    onDelete = {
                        var changed = vm.leftController.deleteSelectedStrokes()
                        if (uiState.selectedTextIds.isNotEmpty()) {
                            vm.deleteSelectedTextItems()
                            changed = true
                        }
                        if (changed) vm.markDirty()
                    },
                    onDone = {
                        vm.leftController.clearLassoSelection()
                        vm.clearTextSelection()
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp),
                )
            } else {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = (54f * uiScale).dp),
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        LassoSelectionActionPill(
                            visible = !uiState.simpleViewEnabled && uiState.leftToolState.hasLassoSelection,
                            isRecognizingText = uiState.isRecognizingText,
                            onRecolor = { color ->
                                if (vm.leftController.recolorSelectedStrokes(color)) vm.markDirty()
                            },
                            onConvertToText = {
                                vm.convertSelectedStrokesToText(canvasWidthPx, canvasHeightPx, targetRightPane = false)
                            },
                            onDuplicate = {
                                if (vm.leftController.duplicateSelectedStrokes(24f)) vm.markDirty()
                            },
                            onDelete = {
                                if (vm.leftController.deleteSelectedStrokes()) vm.markDirty()
                            },
                            onDone = { vm.leftController.clearLassoSelection() },
                        )
                    }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        LassoSelectionActionPill(
                            visible = !uiState.simpleViewEnabled && uiState.rightToolState.hasLassoSelection,
                            isRecognizingText = uiState.isRecognizingText,
                            onRecolor = { color ->
                                if (vm.rightController.recolorSelectedStrokes(color)) vm.markDirty()
                            },
                            onConvertToText = {
                                vm.convertSelectedStrokesToText(canvasWidthPx, canvasHeightPx, targetRightPane = true)
                            },
                            onDuplicate = {
                                if (vm.rightController.duplicateSelectedStrokes(24f)) vm.markDirty()
                            },
                            onDelete = {
                                if (vm.rightController.deleteSelectedStrokes()) vm.markDirty()
                            },
                            onDone = { vm.rightController.clearLassoSelection() },
                        )
                    }
                }
            }

            // Top-Left Back Button (←) + Board Name (single line with ellipsis)
            if (!uiState.dualModeEnabled && !uiState.simpleViewEnabled && !uiState.isLoading) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 10.dp)
                        .height((38f * uiScale.coerceIn(0.9f, 1.2f)).dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0C0E13).copy(alpha = 0.72f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                        .clickable(onClick = saveAndExit)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = FirePalette.WhiteInk,
                        modifier = Modifier.size((20f * uiScale.coerceIn(0.9f, 1.2f)).dp),
                    )
                    Text(
                        text = uiState.title,
                        fontSize = (14f * uiScale.coerceIn(0.9f, 1.15f)).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FirePalette.WhiteInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 260.dp),
                    )
                }
            }

            // Compact Inline Model Download Prompt for Offline ML Kit Handwriting Recognition
            AnimatedVisibility(
                visible = uiState.showTextModelPrompt,
                enter = fadeIn() + scaleIn(initialScale = 0.94f),
                exit = fadeOut() + scaleOut(targetScale = 0.94f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp),
            ) {
                PearlescentPillContainer(cornerRadius = 12.dp, shadowElevation = 16.dp) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_text_recognition),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Download offline English text pack (~20 MB)?",
                            fontSize = 12.sp,
                            color = Color.White,
                        )
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = DockPalette.AccentBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable { vm.downloadTextModel() },
                        ) {
                            Text(
                                text = "Download",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        IconButton(
                            onClick = { vm.dismissTextModelPrompt() },
                            modifier = Modifier.size(22.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = DockPalette.IconMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            // Minimal Clean Top-Right Clock
            MinimalClockCorner(
                backgroundColorArgb = uiState.backgroundColorArgb,
                simpleViewEnabled = uiState.simpleViewEnabled,
                isDirty = uiState.isDirty,
                uiScale = uiScale,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 16.dp),
            )

            // Simple View Restore Pill — crossed-out Eye with animated fire behind it
            AnimatedVisibility(
                visible = uiState.simpleViewEnabled && !uiState.isLoading,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(if (isDockSwapped) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                FireDockContainer(
                    cornerRadius = 12.dp,
                    flamePhase = flamePhase,
                ) {
                    Box(
                        modifier = Modifier
                            .size((40f * uiScale).dp)
                            .clickable { vm.toggleSimpleView() },
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedFireBehindEye(
                            flamePhase = flamePhase,
                            modifier = Modifier.size((32f * uiScale).dp),
                        )
                        Image(
                            painter = painterResource(id = R.drawable.ic_opt_unhide_eye),
                            contentDescription = "Show UI",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size((26f * uiScale).dp),
                        )
                    }
                }
            }

            // 3. Main Chrome (Single 3-Dock Layout OR Dual Symmetrical Docks)
            AnimatedVisibility(
                visible = !uiState.simpleViewEnabled && !uiState.isLoading,
                enter = fadeIn() + slideInVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    initialOffsetY = { it / 2 },
                ),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!uiState.dualModeEnabled) {
                        // A. Options Dock (Default Left, Swaps with 3rd UI via RHS/LHS) + Menu Popover
                        Column(
                            modifier = Modifier
                                .align(if (isDockSwapped) Alignment.BottomEnd else Alignment.BottomStart)
                                .padding(
                                    start = if (isDockSwapped) 0.dp else 12.dp,
                                    end = if (isDockSwapped) 12.dp else 0.dp,
                                    bottom = 10.dp,
                                ),
                            horizontalAlignment = if (isDockSwapped) Alignment.End else Alignment.Start,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AnimatedVisibility(
                                visible = showMenuPopover,
                                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                                exit = fadeOut() + scaleOut(targetScale = 0.92f),
                            ) {
                                CompactBoardMenuCard(
                                    dualModeEnabled = uiState.dualModeEnabled,
                                    uiSizePreset = uiState.uiSizePreset,
                                    uiScale = uiScale,
                                    onSelectUiSize = { vm.setUiSizePreset(it) },
                                    onHomeClick = {
                                        showMenuPopover = false
                                        saveAndExit()
                                    },
                                    onToggleDual = {
                                        showMenuPopover = false
                                        vm.toggleDualMode(canvasWidthPx)
                                    },
                                    onExportPng = {
                                        showMenuPopover = false
                                        scope.launch {
                                            val snapshot = vm.buildSnapshotForExport() ?: return@launch
                                            runCatching {
                                                BoardExporter.exportPageAsPng(
                                                    context,
                                                    snapshot,
                                                    uiState.currentPageIndex,
                                                    canvasWidthPx,
                                                    canvasHeightPx,
                                                )
                                            }.onSuccess { file ->
                                                BoardExporter.shareFile(context, file, "image/png")
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Export PNG failed")
                                            }
                                        }
                                    },
                                    onExportPdf = {
                                        showMenuPopover = false
                                        scope.launch {
                                            val snapshot = vm.buildSnapshotForExport() ?: return@launch
                                            runCatching {
                                                BoardExporter.exportAllPagesAsPdf(
                                                    context,
                                                    snapshot,
                                                    canvasWidthPx,
                                                    canvasHeightPx,
                                                )
                                            }.onSuccess { file ->
                                                BoardExporter.shareFile(context, file, "application/pdf")
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Export PDF failed")
                                            }
                                        }
                                    },
                                    onClearBoard = {
                                        showMenuPopover = false
                                        vm.clearLeftBoard()
                                    },
                                    onOpenSettings = {
                                        showMenuPopover = false
                                        showExtraToolsSheet = true
                                    },
                                )
                            }

                            UtilityCornerDock(
                                simpleViewEnabled = uiState.simpleViewEnabled,
                                menuOpen = showMenuPopover,
                                isDockSwapped = isDockSwapped,
                                flamePhase = flamePhase,
                                uiScale = uiScale,
                                onSwapSides = { isDockSwapped = !isDockSwapped },
                                onMenuClick = {
                                    leftPopover = ActivePopover.NONE
                                    showMenuPopover = !showMenuPopover
                                },
                                onSimpleViewClick = {
                                    closeAllPopovers()
                                    vm.toggleSimpleView()
                                },
                                onToolsClick = {
                                    closeAllPopovers()
                                    showExtraToolsSheet = true
                                },
                                onContentClick = {
                                    closeAllPopovers()
                                    showContentSheet = true
                                },
                                onWebSearchClick = {
                                    closeAllPopovers()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("KazhBrowser coming soon")
                                    }
                                },
                            )
                        }

                        // B. Bottom-Center Main Tools Dock + Popovers
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PanePopoversHost(
                                activePopover = leftPopover,
                                toolState = uiState.leftToolState,
                                quickShapeEnabled = uiState.quickShapeEnabled,
                                multiWriteEnabled = uiState.multiWriteEnabled,
                                gesturesEnabled = uiState.gesturesEnabled,
                                twoFingerZoomEnabled = twoFingerZoomEnabled,
                                onToggleTwoFingerZoom = toggleTwoFingerZoom,
                                zoomScale = uiState.zoomScale,
                                showZoomControls = true,
                                uiScale = uiScale,
                                onSelectToolMode = { tool ->
                                    vm.leftController.selectTool(tool)
                                    leftPopover = ActivePopover.NONE
                                },
                                onZoomOut = { vm.zoomOut() },
                                onZoomIn = { vm.zoomIn() },
                                onResetZoom = { vm.resetZoom() },
                                onToggleMultiWrite = toggleMultiWrite,
                                onToggleGestures = { vm.setGesturesEnabled(it) },
                                onSelectPenStyle = { vm.leftController.selectPenStyle(it) },
                                onSelectEraserStyle = { vm.leftController.selectEraserStyle(it) },
                                onSelectThickness = { vm.leftController.setThicknessDp(it) },
                                onSelectColor = { vm.leftController.selectColor(it) },
                                onToggleQuickShape = { vm.setQuickShapeEnabled(it) },
                                onSelectShapeTool = { preset ->
                                    vm.leftController.selectShapeTool(preset)
                                    leftPopover = ActivePopover.NONE
                                },
                                onClearBoard = {
                                    vm.clearLeftBoard()
                                    leftPopover = ActivePopover.NONE
                                },
                                onClose = { leftPopover = ActivePopover.NONE },
                            )

                            CenterToolDock(
                                toolState = uiState.leftToolState,
                                penOpen = leftPopover == ActivePopover.PEN,
                                eraserOpen = leftPopover == ActivePopover.ERASER,
                                selectOpen = leftPopover == ActivePopover.SELECT,
                                shapesOpen = leftPopover == ActivePopover.SHAPES,
                                flamePhase = flamePhase,
                                uiScale = uiScale,
                                compactDual = false,
                                onSelectPointerClick = {
                                    showMenuPopover = false
                                    val t = uiState.leftToolState.selectedTool
                                    val inSelectFamily = t == BoardTool.SELECT || t == BoardTool.LASSO
                                    if (inSelectFamily) {
                                        leftPopover = if (leftPopover == ActivePopover.SELECT) ActivePopover.NONE else ActivePopover.SELECT
                                    } else {
                                        vm.leftController.selectTool(BoardTool.SELECT)
                                        leftPopover = ActivePopover.NONE
                                    }
                                },
                                onPenClick = {
                                    showMenuPopover = false
                                    val inPenFamily = uiState.leftToolState.selectedTool == BoardTool.PEN ||
                                        uiState.leftToolState.selectedTool == BoardTool.HIGHLIGHTER
                                    if (inPenFamily) {
                                        leftPopover = if (leftPopover == ActivePopover.PEN) ActivePopover.NONE else ActivePopover.PEN
                                    } else {
                                        vm.leftController.selectTool(BoardTool.PEN)
                                        leftPopover = ActivePopover.NONE
                                    }
                                },
                                onEraserClick = {
                                    showMenuPopover = false
                                    if (uiState.leftToolState.selectedTool == BoardTool.ERASER) {
                                        leftPopover = if (leftPopover == ActivePopover.ERASER) ActivePopover.NONE else ActivePopover.ERASER
                                    } else {
                                        vm.leftController.selectTool(BoardTool.ERASER)
                                        leftPopover = ActivePopover.NONE
                                    }
                                },
                                onShapesClick = {
                                    showMenuPopover = false
                                    if (uiState.leftToolState.selectedTool != BoardTool.SHAPE) {
                                        vm.leftController.selectShapeTool(uiState.leftToolState.shapePreset)
                                        leftPopover = ActivePopover.SHAPES
                                    } else {
                                        leftPopover = if (leftPopover == ActivePopover.SHAPES) ActivePopover.NONE else ActivePopover.SHAPES
                                    }
                                },
                                onPanClick = {
                                    showMenuPopover = false
                                    vm.leftController.selectTool(BoardTool.PAN)
                                    leftPopover = ActivePopover.NONE
                                },
                                onUndo = {
                                    if (vm.leftController.undo()) {
                                        vm.markDirty()
                                        leftGestureToast = "Undo"
                                    }
                                },
                                onRedo = {
                                    if (vm.leftController.redo()) {
                                        vm.markDirty()
                                        leftGestureToast = "Redo"
                                    }
                                },
                            )
                        }

                        // C. Page Navigator Dock (Default Right, Swaps with 1st UI via LHS/RHS) + Floating Page Navigator Panel
                        Column(
                            modifier = Modifier
                                .align(if (isDockSwapped) Alignment.BottomStart else Alignment.BottomEnd)
                                .padding(
                                    start = if (isDockSwapped) 12.dp else 0.dp,
                                    end = if (isDockSwapped) 0.dp else 12.dp,
                                    bottom = 10.dp,
                                ),
                            horizontalAlignment = if (isDockSwapped) Alignment.Start else Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PageNavigatorPanel(
                                visible = showPageNavigator,
                                pages = uiState.pagePreviews,
                                currentPageIndex = uiState.currentPageIndex,
                                backgroundColorArgb = uiState.backgroundColorArgb,
                                onSelectPage = { idx ->
                                    vm.goToPage(idx)
                                    showPageNavigator = false
                                },
                                onAddPage = { vm.addAndSwitchToNewPage() },
                                onDuplicatePage = { idx -> vm.duplicatePage(idx) },
                                onDeletePage = { idx -> vm.deletePage(idx) },
                                onClose = { showPageNavigator = false },
                            )

                            PagesCornerDock(
                                currentPage = uiState.currentPageIndex + 1,
                                totalPages = uiState.pageCount,
                                isDockSwapped = isDockSwapped,
                                showSwapButton = true,
                                flamePhase = flamePhase,
                                uiScale = uiScale,
                                onSwapSides = { isDockSwapped = !isDockSwapped },
                                onAddPage = { vm.addAndSwitchToNewPage() },
                                onPrevious = { vm.previousPage() },
                                onNext = { vm.nextPage() },
                                onToggleNavigator = {
                                    val opening = !showPageNavigator
                                    closeAllPopovers()
                                    if (opening) {
                                        vm.refreshPagePreviews()
                                        showPageNavigator = true
                                    }
                                },
                            )
                        }
                    } else {
                        // DUAL BOARD LAYOUT: Top Utility + Top-Center Pages + Bottom-Left & Bottom-Right Full Pane Docks
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 12.dp, top = 10.dp),
                            horizontalAlignment = Alignment.Start,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PearlescentPillContainer(
                                    cornerRadius = (12f * uiScale.coerceIn(0.9f, 1.25f)).dp,
                                    shadowElevation = 10.dp,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size((38f * uiScale.coerceIn(0.9f, 1.2f)).dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(onClick = saveAndExit),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_back),
                                            contentDescription = "Back to Home",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size((22f * uiScale.coerceIn(0.9f, 1.2f)).dp),
                                        )
                                    }
                                }

                                UtilityCornerDock(
                                    simpleViewEnabled = uiState.simpleViewEnabled,
                                    menuOpen = showMenuPopover,
                                    isDockSwapped = false,
                                    showSwapButton = false,
                                    flamePhase = flamePhase,
                                    uiScale = uiScale,
                                    onSwapSides = {},
                                    onMenuClick = {
                                        leftPopover = ActivePopover.NONE
                                        rightPopover = ActivePopover.NONE
                                        showMenuPopover = !showMenuPopover
                                    },
                                    onSimpleViewClick = {
                                        closeAllPopovers()
                                        vm.toggleSimpleView()
                                    },
                                    onToolsClick = {
                                        closeAllPopovers()
                                        showExtraToolsSheet = true
                                    },
                                    onContentClick = {
                                        closeAllPopovers()
                                        showContentSheet = true
                                    },
                                    onWebSearchClick = {
                                        closeAllPopovers()
                                        scope.launch {
                                            snackbarHostState.showSnackbar("KazhBrowser coming soon")
                                        }
                                    },
                                )
                            }

                            AnimatedVisibility(
                                visible = showMenuPopover,
                                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                                exit = fadeOut() + scaleOut(targetScale = 0.92f),
                            ) {
                                CompactBoardMenuCard(
                                    dualModeEnabled = uiState.dualModeEnabled,
                                    uiSizePreset = uiState.uiSizePreset,
                                    uiScale = uiScale,
                                    onSelectUiSize = { vm.setUiSizePreset(it) },
                                    onHomeClick = {
                                        showMenuPopover = false
                                        saveAndExit()
                                    },
                                    onToggleDual = {
                                        showMenuPopover = false
                                        vm.toggleDualMode(canvasWidthPx)
                                    },
                                    onExportPng = {
                                        showMenuPopover = false
                                        scope.launch {
                                            val snapshot = vm.buildSnapshotForExport() ?: return@launch
                                            runCatching {
                                                BoardExporter.exportPageAsPng(
                                                    context,
                                                    snapshot,
                                                    uiState.currentPageIndex,
                                                    canvasWidthPx,
                                                    canvasHeightPx,
                                                )
                                            }.onSuccess { file ->
                                                BoardExporter.shareFile(context, file, "image/png")
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Export PNG failed")
                                            }
                                        }
                                    },
                                    onExportPdf = {
                                        showMenuPopover = false
                                        scope.launch {
                                            val snapshot = vm.buildSnapshotForExport() ?: return@launch
                                            runCatching {
                                                BoardExporter.exportAllPagesAsPdf(
                                                    context,
                                                    snapshot,
                                                    canvasWidthPx,
                                                    canvasHeightPx,
                                                )
                                            }.onSuccess { file ->
                                                BoardExporter.shareFile(context, file, "application/pdf")
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Export PDF failed")
                                            }
                                        }
                                    },
                                    onClearBoard = {
                                        showMenuPopover = false
                                        vm.clearLeftBoard()
                                        vm.clearRightBoard()
                                    },
                                    onOpenSettings = {
                                        showMenuPopover = false
                                        showExtraToolsSheet = true
                                    },
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PagesCornerDock(
                                currentPage = uiState.currentPageIndex + 1,
                                totalPages = uiState.pageCount,
                                isDockSwapped = false,
                                showSwapButton = false,
                                flamePhase = flamePhase,
                                uiScale = uiScale,
                                onSwapSides = {},
                                onAddPage = { vm.addAndSwitchToNewPage() },
                                onPrevious = { vm.previousPage() },
                                onNext = { vm.nextPage() },
                                onToggleNavigator = {
                                    val opening = !showPageNavigator
                                    closeAllPopovers()
                                    if (opening) {
                                        vm.refreshPagePreviews()
                                        showPageNavigator = true
                                    }
                                },
                            )

                            PageNavigatorPanel(
                                visible = showPageNavigator,
                                pages = uiState.pagePreviews,
                                currentPageIndex = uiState.currentPageIndex,
                                backgroundColorArgb = uiState.backgroundColorArgb,
                                onSelectPage = { idx ->
                                    vm.goToPage(idx)
                                    showPageNavigator = false
                                },
                                onAddPage = { vm.addAndSwitchToNewPage() },
                                onDuplicatePage = { idx -> vm.duplicatePage(idx) },
                                onDeletePage = { idx -> vm.deletePage(idx) },
                                onClose = { showPageNavigator = false },
                            )
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.Start,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PanePopoversHost(
                                    activePopover = leftPopover,
                                    toolState = uiState.leftToolState,
                                    quickShapeEnabled = uiState.quickShapeEnabled,
                                    multiWriteEnabled = uiState.multiWriteEnabled,
                                    gesturesEnabled = uiState.gesturesEnabled,
                                    twoFingerZoomEnabled = twoFingerZoomEnabled,
                                    onToggleTwoFingerZoom = toggleTwoFingerZoom,
                                    zoomScale = uiState.zoomScale,
                                    showZoomControls = false,
                                    uiScale = uiScale,
                                    onSelectToolMode = { tool ->
                                        vm.leftController.selectTool(tool)
                                        leftPopover = ActivePopover.NONE
                                    },
                                    onZoomOut = { vm.zoomOut() },
                                    onZoomIn = { vm.zoomIn() },
                                    onResetZoom = { vm.resetZoom() },
                                    onToggleMultiWrite = toggleMultiWrite,
                                    onToggleGestures = { vm.setGesturesEnabled(it) },
                                    onSelectPenStyle = { vm.leftController.selectPenStyle(it) },
                                    onSelectEraserStyle = { vm.leftController.selectEraserStyle(it) },
                                    onSelectThickness = { vm.leftController.setThicknessDp(it) },
                                    onSelectColor = { vm.leftController.selectColor(it) },
                                    onToggleQuickShape = { vm.setQuickShapeEnabled(it) },
                                    onSelectShapeTool = { preset ->
                                        vm.leftController.selectShapeTool(preset)
                                        leftPopover = ActivePopover.NONE
                                    },
                                    onClearBoard = {
                                        vm.clearLeftBoard()
                                        leftPopover = ActivePopover.NONE
                                    },
                                    onClose = { leftPopover = ActivePopover.NONE },
                                )

                                CenterToolDock(
                                    toolState = uiState.leftToolState,
                                    penOpen = leftPopover == ActivePopover.PEN,
                                    eraserOpen = leftPopover == ActivePopover.ERASER,
                                    selectOpen = leftPopover == ActivePopover.SELECT,
                                    shapesOpen = leftPopover == ActivePopover.SHAPES,
                                    flamePhase = flamePhase,
                                    uiScale = uiScale,
                                    compactDual = true,
                                    onSelectPointerClick = {
                                        lastTouchedRightPane = false
                                        showMenuPopover = false
                                        val t = uiState.leftToolState.selectedTool
                                        val inSelectFamily = t == BoardTool.SELECT || t == BoardTool.LASSO
                                        if (inSelectFamily) {
                                            leftPopover = if (leftPopover == ActivePopover.SELECT) ActivePopover.NONE else ActivePopover.SELECT
                                        } else {
                                            vm.leftController.selectTool(BoardTool.SELECT)
                                            leftPopover = ActivePopover.NONE
                                        }
                                    },
                                    onPenClick = {
                                        lastTouchedRightPane = false
                                        showMenuPopover = false
                                        val inPenFamily = uiState.leftToolState.selectedTool == BoardTool.PEN ||
                                            uiState.leftToolState.selectedTool == BoardTool.HIGHLIGHTER
                                        if (inPenFamily) {
                                            leftPopover = if (leftPopover == ActivePopover.PEN) ActivePopover.NONE else ActivePopover.PEN
                                        } else {
                                            vm.leftController.selectTool(BoardTool.PEN)
                                            leftPopover = ActivePopover.NONE
                                        }
                                    },
                                    onEraserClick = {
                                        lastTouchedRightPane = false
                                        showMenuPopover = false
                                        if (uiState.leftToolState.selectedTool == BoardTool.ERASER) {
                                            leftPopover = if (leftPopover == ActivePopover.ERASER) ActivePopover.NONE else ActivePopover.ERASER
                                        } else {
                                            vm.leftController.selectTool(BoardTool.ERASER)
                                            leftPopover = ActivePopover.NONE
                                        }
                                    },
                                    onShapesClick = {
                                        lastTouchedRightPane = false
                                        showMenuPopover = false
                                        if (uiState.leftToolState.selectedTool != BoardTool.SHAPE) {
                                            vm.leftController.selectShapeTool(uiState.leftToolState.shapePreset)
                                            leftPopover = ActivePopover.SHAPES
                                        } else {
                                            leftPopover = if (leftPopover == ActivePopover.SHAPES) ActivePopover.NONE else ActivePopover.SHAPES
                                        }
                                    },
                                    onPanClick = {
                                        lastTouchedRightPane = false
                                        showMenuPopover = false
                                        vm.leftController.selectTool(BoardTool.PAN)
                                        leftPopover = ActivePopover.NONE
                                    },
                                    onUndo = {
                                        if (vm.leftController.undo()) {
                                            vm.markDirty()
                                            leftGestureToast = "Undo"
                                        }
                                    },
                                    onRedo = {
                                        if (vm.leftController.redo()) {
                                            vm.markDirty()
                                            leftGestureToast = "Redo"
                                        }
                                    },
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PanePopoversHost(
                                    activePopover = rightPopover,
                                    toolState = uiState.rightToolState,
                                    quickShapeEnabled = uiState.quickShapeEnabled,
                                    multiWriteEnabled = uiState.multiWriteEnabled,
                                    gesturesEnabled = uiState.gesturesEnabled,
                                    twoFingerZoomEnabled = twoFingerZoomEnabled,
                                    onToggleTwoFingerZoom = toggleTwoFingerZoom,
                                    zoomScale = uiState.zoomScale,
                                    showZoomControls = false,
                                    uiScale = uiScale,
                                    onSelectToolMode = { tool ->
                                        vm.rightController.selectTool(tool)
                                        rightPopover = ActivePopover.NONE
                                    },
                                    onZoomOut = { vm.zoomOut() },
                                    onZoomIn = { vm.zoomIn() },
                                    onResetZoom = { vm.resetZoom() },
                                    onToggleMultiWrite = toggleMultiWrite,
                                    onToggleGestures = { vm.setGesturesEnabled(it) },
                                    onSelectPenStyle = { vm.rightController.selectPenStyle(it) },
                                    onSelectEraserStyle = { vm.rightController.selectEraserStyle(it) },
                                    onSelectThickness = { vm.rightController.setThicknessDp(it) },
                                    onSelectColor = { vm.rightController.selectColor(it) },
                                    onToggleQuickShape = { vm.setQuickShapeEnabled(it) },
                                    onSelectShapeTool = { preset ->
                                        vm.rightController.selectShapeTool(preset)
                                        rightPopover = ActivePopover.NONE
                                    },
                                    onClearBoard = {
                                        vm.clearRightBoard()
                                        rightPopover = ActivePopover.NONE
                                    },
                                    onClose = { rightPopover = ActivePopover.NONE },
                                )

                                CenterToolDock(
                                    toolState = uiState.rightToolState,
                                    penOpen = rightPopover == ActivePopover.PEN,
                                    eraserOpen = rightPopover == ActivePopover.ERASER,
                                    selectOpen = rightPopover == ActivePopover.SELECT,
                                    shapesOpen = rightPopover == ActivePopover.SHAPES,
                                    flamePhase = flamePhase,
                                    uiScale = uiScale,
                                    compactDual = true,
                                    onSelectPointerClick = {
                                        lastTouchedRightPane = true
                                        showMenuPopover = false
                                        val t = uiState.rightToolState.selectedTool
                                        val inSelectFamily = t == BoardTool.SELECT || t == BoardTool.LASSO
                                        if (inSelectFamily) {
                                            rightPopover = if (rightPopover == ActivePopover.SELECT) ActivePopover.NONE else ActivePopover.SELECT
                                        } else {
                                            vm.rightController.selectTool(BoardTool.SELECT)
                                            rightPopover = ActivePopover.NONE
                                        }
                                    },
                                    onPenClick = {
                                        lastTouchedRightPane = true
                                        showMenuPopover = false
                                        val inPenFamily = uiState.rightToolState.selectedTool == BoardTool.PEN ||
                                            uiState.rightToolState.selectedTool == BoardTool.HIGHLIGHTER
                                        if (inPenFamily) {
                                            rightPopover = if (rightPopover == ActivePopover.PEN) ActivePopover.NONE else ActivePopover.PEN
                                        } else {
                                            vm.rightController.selectTool(BoardTool.PEN)
                                            rightPopover = ActivePopover.NONE
                                        }
                                    },
                                    onEraserClick = {
                                        lastTouchedRightPane = true
                                        showMenuPopover = false
                                        if (uiState.rightToolState.selectedTool == BoardTool.ERASER) {
                                            rightPopover = if (rightPopover == ActivePopover.ERASER) ActivePopover.NONE else ActivePopover.ERASER
                                        } else {
                                            vm.rightController.selectTool(BoardTool.ERASER)
                                            rightPopover = ActivePopover.NONE
                                        }
                                    },
                                    onShapesClick = {
                                        lastTouchedRightPane = true
                                        showMenuPopover = false
                                        if (uiState.rightToolState.selectedTool != BoardTool.SHAPE) {
                                            vm.rightController.selectShapeTool(uiState.rightToolState.shapePreset)
                                            rightPopover = ActivePopover.SHAPES
                                        } else {
                                            rightPopover = if (rightPopover == ActivePopover.SHAPES) ActivePopover.NONE else ActivePopover.SHAPES
                                        }
                                    },
                                    onPanClick = {
                                        lastTouchedRightPane = true
                                        showMenuPopover = false
                                        vm.rightController.selectTool(BoardTool.PAN)
                                        rightPopover = ActivePopover.NONE
                                    },
                                    onUndo = {
                                        if (vm.rightController.undo()) {
                                            vm.markDirty()
                                            rightGestureToast = "Undo"
                                        }
                                    },
                                    onRedo = {
                                        if (vm.rightController.redo()) {
                                            vm.markDirty()
                                            rightGestureToast = "Redo"
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 78.dp),
            ) { data ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF0E1015).copy(alpha = 0.96f),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
                    shadowElevation = 10.dp,
                ) {
                    Text(
                        text = data.visuals.message,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            ContentLibrarySheet(
                visible = showContentSheet,
                onDismiss = { showContentSheet = false },
                onOpenPdf = { sourceId, displayName, sourceUriOrPath ->
                    vm.attachPdf(sourceId, displayName, sourceUriOrPath)
                },
            )

            ExtraToolsSheet(
                visible = showExtraToolsSheet,
                dualModeEnabled = uiState.dualModeEnabled,
                lassoActive = uiState.leftToolState.selectedTool == BoardTool.LASSO,
                quickShapeEnabled = uiState.quickShapeEnabled,
                scratchOutEnabled = uiState.scratchOutEnabled,
                autoTextEnabled = uiState.autoTextEnabled,
                gesturesEnabled = uiState.gesturesEnabled,
                palmSensitivity = uiState.palmSensitivity,
                uiSizePreset = uiState.uiSizePreset,
                activeGeometryTools = uiState.activeGeometryTools,
                showCalculator = uiState.showCalculator,
                showTimer = uiState.showTimer,
                hasActivePdf = uiState.pdfAttachment != null,
                currentBgArgb = uiState.backgroundColorArgb,
                currentTemplate = uiState.backgroundTemplate,
                hasCustomBgImage = uiState.backgroundImagePath != null,
                onDismiss = { showExtraToolsSheet = false },
                onToggleGeometryTool = { vm.toggleGeometryTool(it) },
                onOpenGraphPlotter = { eq ->
                    vm.insertCoordinateGraph(eq, canvasWidthPx.toFloat(), canvasHeightPx.toFloat(), lastTouchedRightPane)
                },
                onToggleDualMode = { vm.toggleDualMode(canvasWidthPx) },
                onActivateLasso = {
                    val targetCtrl = if (lastTouchedRightPane && uiState.dualModeEnabled) vm.rightController else vm.leftController
                    targetCtrl.selectTool(BoardTool.LASSO)
                },
                onToggleQuickShape = { vm.setQuickShapeEnabled(it) },
                onToggleScratchOut = { vm.setScratchOutEnabled(it) },
                onToggleAutoText = { vm.setAutoTextEnabled(it) },
                onToggleGestures = { vm.setGesturesEnabled(it) },
                onChangePalmSensitivity = { vm.setPalmSensitivity(it) },
                onChangeUiSize = { vm.setUiSizePreset(it) },
                onAddStudyTape = { vm.addStudyTape() },
                onAddTextBox = { text -> vm.addTextBox(text) },
                onInsertTable = { r, c ->
                    vm.insertTable(r, c, canvasWidthPx.toFloat(), canvasHeightPx.toFloat(), lastTouchedRightPane)
                },
                onInsertSymbol = { sym -> vm.addTextBox(sym, fontSizeSp = 28f) },
                onInsertShape = { shape ->
                    val targetCtrl = if (lastTouchedRightPane && uiState.dualModeEnabled) vm.rightController else vm.leftController
                    targetCtrl.selectShapeTool(shape)
                },
                onSnipPdfToBoard = { vm.snipCurrentPdfPageToBoard(context) },
                onSelectBgColor = { vm.setBoardBackgroundColor(it) },
                onSelectTemplate = { vm.setBackgroundTemplate(it) },
                onPickCustomBgImage = { uri -> vm.importCustomBackgroundImage(context, uri) },
                onClearCustomBgImage = { vm.clearCustomBackgroundImage() },
                onToggleCalculator = { vm.toggleCalculator() },
                onToggleTimer = { vm.toggleTimer() },
                onExportPng = {
                    scope.launch {
                        val snapshot = vm.buildSnapshotForExport() ?: return@launch
                        runCatching {
                            BoardExporter.exportPageAsPng(
                                context,
                                snapshot,
                                uiState.currentPageIndex,
                                canvasWidthPx,
                                canvasHeightPx,
                            )
                        }.onSuccess { file ->
                            BoardExporter.shareFile(context, file, "image/png")
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Export PNG failed")
                        }
                    }
                },
                onExportPdf = {
                    scope.launch {
                        val snapshot = vm.buildSnapshotForExport() ?: return@launch
                        runCatching {
                            BoardExporter.exportAllPagesAsPdf(
                                context,
                                snapshot,
                                canvasWidthPx,
                                canvasHeightPx,
                            )
                        }.onSuccess { file ->
                            BoardExporter.shareFile(context, file, "application/pdf")
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Export PDF failed")
                        }
                    }
                },
                onClearBoard = {
                    vm.clearLeftBoard()
                    if (uiState.dualModeEnabled) vm.clearRightBoard()
                },
            )
        }
        if (emptyPagesPromptCount > 0) {
            val count = emptyPagesPromptCount
            AlertDialog(
                onDismissRequest = { emptyPagesPromptCount = 0 },
                containerColor = Color(0xFF13161D),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                ),
                title = {
                    Text(
                        text = "Empty Pages Found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                },
                text = {
                    Text(
                        text = "Found $count empty page(s). Delete them to save storage?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE5E7EB),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            emptyPagesPromptCount = 0
                            scope.launch {
                                vm.deleteEmptyPagesAndSave()
                                onNavigateBack()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF3B82F6),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Delete Empty Pages", fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            emptyPagesPromptCount = 0
                            scope.launch {
                                vm.saveBeforeExit()
                                onNavigateBack()
                            }
                        },
                    ) {
                        Text("Keep", color = KazhdyyTokens.TextSecondary)
                    }
                },
            )
        }
    }
}

@Composable
private fun PearlescentPillContainer(
    cornerRadius: Dp = 14.dp,
    shadowElevation: Dp = 14.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = Color.Transparent,
        border = BorderStroke(0.5.dp, DockPalette.BorderLight),
        shadowElevation = shadowElevation,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(DockPalette.DockBrush),
        ) {
            content()
        }
    }
}

@Composable
private fun DualBoardDividerLine(
    backgroundColorArgb: Long,
    uiScale: Float,
) {
    val bgColor = Color(backgroundColorArgb)
    val isDarkBg = (bgColor.red * 0.299f + bgColor.green * 0.587f + bgColor.blue * 0.114f) < 0.5f
    val lineColor = if (isDarkBg) Color(0xFF475569) else Color(0xFF94A3B8)
    val glowColor = if (isDarkBg) Color(0xFF3B82F6).copy(alpha = 0.26f) else Color(0xFF3B82F6).copy(alpha = 0.16f)

    Box(
        modifier = Modifier
            .width(26.dp)
            .fillMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(7.dp)
                .fillMaxHeight()
                .background(glowColor),
        )
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight()
                .background(lineColor),
        )
        PearlescentPillContainer(
            cornerRadius = 11.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.size(width = 24.dp, height = (40f * uiScale).coerceIn(34f, 52f).dp),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = KazhdyyIcons.SplitDual,
                    contentDescription = "Dual Board Split",
                    tint = DockPalette.AccentBlue,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun WhiteboardCanvasSurface(
    controller: BoardPaneController,
    pageKey: Int,
    backgroundColorArgb: Long,
    backgroundTemplate: BackgroundTemplate,
    backgroundImagePath: String?,
    palmSensitivity: PalmEraseSensitivity,
    gesturesEnabled: Boolean,
    twoFingerZoomEnabled: Boolean = true,
    multiWriteEnabled: Boolean = true,
    quickShapeEnabled: Boolean,
    scratchOutEnabled: Boolean,
    snapEdges: List<SnapEdge>,
    zoomScale: Float = 1f,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    showCenterWatermark: Boolean,
    onPaneInteracted: () -> Unit,
    onStrokeCommitted: () -> Unit,
    onInkStrokeAdded: (String) -> Unit = {},
    onViewportChanged: (Float, Float, Float) -> Unit = { _, _, _ -> },
    onSelectionRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onSelectionPolygon: (List<com.kazhdyy.whiteboard.model.StrokePoint>) -> Unit = {},
    onSelectionCleared: () -> Unit = {},
    onGestureFeedback: (WhiteboardCanvasView.GestureFeedback) -> Unit,
    modifier: Modifier = Modifier,
) {
    val topPaddingPx = LocalDensity.current.run { 16.dp.toPx() }
    val watermarkDp = LocalDensity.current.run { (topPaddingPx / density) }
    var lastSyncedPage by remember { mutableIntStateOf(-1) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WhiteboardCanvasView(context).apply {
                bindController(controller)
                setBoardBackgroundColor(backgroundColorArgb)
                setBackgroundTemplate(backgroundTemplate)
                setBackgroundImagePath(backgroundImagePath)
                setPalmSensitivity(palmSensitivity)
                setGesturesEnabled(gesturesEnabled)
                setTwoFingerZoomEnabled(twoFingerZoomEnabled)
                setMultiWriteEnabled(multiWriteEnabled)
                setQuickShapeEnabled(quickShapeEnabled)
                setScratchOutEnabled(scratchOutEnabled)
                setSnapEdges(snapEdges)
                setViewportTransform(zoomScale, panOffsetX, panOffsetY)
                setWatermarkTopOffsetDp(if (showCenterWatermark) watermarkDp else -200f)
                this.onPaneInteracted = onPaneInteracted
                this.onStrokeCommitted = onStrokeCommitted
                this.onInkStrokeAdded = onInkStrokeAdded
                this.onViewportChanged = onViewportChanged
                this.onSelectionRect = onSelectionRect
                this.onSelectionPolygon = onSelectionPolygon
                this.onSelectionCleared = onSelectionCleared
                this.onGestureFeedback = onGestureFeedback
            }
        },
        update = { view ->
            view.bindController(controller)
            view.setBoardBackgroundColor(backgroundColorArgb)
            view.setBackgroundTemplate(backgroundTemplate)
            view.setBackgroundImagePath(backgroundImagePath)
            view.setPalmSensitivity(palmSensitivity)
            view.setGesturesEnabled(gesturesEnabled)
            view.setTwoFingerZoomEnabled(twoFingerZoomEnabled)
            view.setMultiWriteEnabled(multiWriteEnabled)
            view.setQuickShapeEnabled(quickShapeEnabled)
            view.setScratchOutEnabled(scratchOutEnabled)
            view.setSnapEdges(snapEdges)
            view.setViewportTransform(zoomScale, panOffsetX, panOffsetY)
            view.setWatermarkTopOffsetDp(if (showCenterWatermark) watermarkDp else -200f)
            view.onPaneInteracted = onPaneInteracted
            view.onStrokeCommitted = onStrokeCommitted
            view.onInkStrokeAdded = onInkStrokeAdded
            view.onViewportChanged = onViewportChanged
            view.onSelectionRect = onSelectionRect
            view.onSelectionPolygon = onSelectionPolygon
            view.onSelectionCleared = onSelectionCleared
            view.onGestureFeedback = onGestureFeedback
            if (lastSyncedPage != pageKey) {
                lastSyncedPage = pageKey
                view.refreshFromController()
            }
        },
    )
}

@Composable
private fun DualBoardCanvasSurface(
    leftController: BoardPaneController,
    rightController: BoardPaneController,
    pageKey: Int,
    backgroundColorArgb: Long,
    backgroundTemplate: BackgroundTemplate,
    backgroundImagePath: String?,
    palmSensitivity: PalmEraseSensitivity,
    gesturesEnabled: Boolean,
    twoFingerZoomEnabled: Boolean = true,
    multiWriteEnabled: Boolean = true,
    quickShapeEnabled: Boolean,
    scratchOutEnabled: Boolean,
    onLeftInteracted: () -> Unit,
    onRightInteracted: () -> Unit,
    onStrokeCommitted: () -> Unit,
    onLeftInkStrokeAdded: (String) -> Unit,
    onRightInkStrokeAdded: (String) -> Unit,
    onLeftGestureFeedback: (WhiteboardCanvasView.GestureFeedback) -> Unit,
    onRightGestureFeedback: (WhiteboardCanvasView.GestureFeedback) -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastSyncedPage by remember { mutableIntStateOf(-1) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            DualBoardContainerView(context).apply {
                leftView.bindController(leftController)
                rightView.bindController(rightController)
                listOf(leftView, rightView).forEach { v ->
                    v.setBoardBackgroundColor(backgroundColorArgb)
                    v.setBackgroundTemplate(backgroundTemplate)
                    v.setBackgroundImagePath(backgroundImagePath)
                    v.setPalmSensitivity(palmSensitivity)
                    v.setGesturesEnabled(gesturesEnabled)
                    v.setTwoFingerZoomEnabled(twoFingerZoomEnabled)
                    v.setMultiWriteEnabled(multiWriteEnabled)
                    v.setQuickShapeEnabled(quickShapeEnabled)
                    v.setScratchOutEnabled(scratchOutEnabled)
                    v.setWatermarkTopOffsetDp(-200f)
                    v.onStrokeCommitted = onStrokeCommitted
                }
                leftView.onPaneInteracted = onLeftInteracted
                rightView.onPaneInteracted = onRightInteracted
                leftView.onInkStrokeAdded = onLeftInkStrokeAdded
                rightView.onInkStrokeAdded = onRightInkStrokeAdded
                leftView.onGestureFeedback = onLeftGestureFeedback
                rightView.onGestureFeedback = onRightGestureFeedback
            }
        },
        update = { container ->
            container.leftView.bindController(leftController)
            container.rightView.bindController(rightController)
            listOf(container.leftView, container.rightView).forEach { v ->
                v.setBoardBackgroundColor(backgroundColorArgb)
                v.setBackgroundTemplate(backgroundTemplate)
                v.setBackgroundImagePath(backgroundImagePath)
                v.setPalmSensitivity(palmSensitivity)
                v.setGesturesEnabled(gesturesEnabled)
                v.setTwoFingerZoomEnabled(twoFingerZoomEnabled)
                v.setMultiWriteEnabled(multiWriteEnabled)
                v.setQuickShapeEnabled(quickShapeEnabled)
                v.setScratchOutEnabled(scratchOutEnabled)
                v.setWatermarkTopOffsetDp(-200f)
                v.onStrokeCommitted = onStrokeCommitted
            }
            container.leftView.onPaneInteracted = onLeftInteracted
            container.rightView.onPaneInteracted = onRightInteracted
            container.leftView.onInkStrokeAdded = onLeftInkStrokeAdded
            container.rightView.onInkStrokeAdded = onRightInkStrokeAdded
            container.leftView.onGestureFeedback = onLeftGestureFeedback
            container.rightView.onGestureFeedback = onRightGestureFeedback
            if (lastSyncedPage != pageKey) {
                lastSyncedPage = pageKey
                container.leftView.refreshFromController()
                container.rightView.refreshFromController()
            }
        },
    )
}

@Composable
private fun TopCenterDualWatermark(
    backgroundColorArgb: Long,
    modifier: Modifier = Modifier,
) {
    val logo = ImageBitmap.imageResource(id = R.drawable.ic_watermark)
    val bgColor = Color(backgroundColorArgb)
    val lum = bgColor.red * 0.299f + bgColor.green * 0.587f + bgColor.blue * 0.114f
    val tintColor = if (lum < 0.5f) Color(0xFFB9C0CC) else Color(0xFF5A606C)

    Canvas(modifier = modifier.size(40.dp)) {
        drawImage(
            image = logo,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            alpha = 0.125f,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tintColor),
        )
    }
}

@Composable
private fun MinimalClockCorner(
    backgroundColorArgb: Long,
    simpleViewEnabled: Boolean,
    isDirty: Boolean,
    uiScale: Float,
    modifier: Modifier = Modifier,
) {
    val clockText by rememberMinuteAlignedClockText()
    val bgColor = Color(backgroundColorArgb)
    val isDark = (bgColor.red * 0.299f + bgColor.green * 0.587f + bgColor.blue * 0.114f) < 0.5f
    val textColor = if (isDark) Color.White.copy(alpha = 0.9f) else Color(0xFF0F172A).copy(alpha = 0.9f)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(
            text = clockText,
            fontSize = (15f * uiScale.coerceIn(0.9f, 1.25f)).sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
        )
        if (!simpleViewEnabled) {
            Box(
                modifier = Modifier
                    .size((7f * uiScale.coerceIn(0.9f, 1.25f)).dp)
                    .clip(CircleShape)
                    .background(if (isDirty) Color(0xFFFBBF24) else Color(0xFF34D399)),
            )
        }
    }
}

@Composable
private fun UtilityCornerDock(
    simpleViewEnabled: Boolean,
    menuOpen: Boolean,
    isDockSwapped: Boolean,
    showSwapButton: Boolean = true,
    flamePhase: Float,
    uiScale: Float,
    onSwapSides: () -> Unit,
    onMenuClick: () -> Unit,
    onSimpleViewClick: () -> Unit,
    onToolsClick: () -> Unit,
    onContentClick: () -> Unit,
    onWebSearchClick: () -> Unit,
) {
    val btnDp = (38f * uiScale).dp

    FireDockContainer(
        cornerRadius = (13f * uiScale.coerceIn(0.9f, 1.25f)).dp,
        flamePhase = flamePhase,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = (6f * uiScale).dp, vertical = (5f * uiScale).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((4f * uiScale).dp),
        ) {
            if (showSwapButton && !isDockSwapped) {
                SideSwapHandleButton(
                    sendRight = true,
                    heightDp = btnDp * 0.88f,
                    onClick = onSwapSides,
                )
            }

            FireDockIconButton(
                contentDescription = "Menu",
                selected = menuOpen,
                accentColor = FirePalette.Ember,
                sizeDp = btnDp,
                onClick = onMenuClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(id = R.drawable.ic_opt_menu),
                    contentDescription = "Menu",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.70f),
                )
            }

            FireDockIconButton(
                contentDescription = "Hide/Unhide UI",
                selected = simpleViewEnabled,
                accentColor = FirePalette.Amber,
                sizeDp = btnDp,
                onClick = onSimpleViewClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(
                        id = if (simpleViewEnabled) R.drawable.ic_opt_unhide_eye else R.drawable.ic_opt_hide_eye,
                    ),
                    contentDescription = if (simpleViewEnabled) "Show UI" else "Hide UI",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.72f),
                )
            }

            FireDockIconButton(
                contentDescription = "Extra Tools",
                selected = false,
                accentColor = FirePalette.Ember,
                sizeDp = btnDp,
                onClick = onToolsClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(id = R.drawable.ic_opt_tools),
                    contentDescription = "Extra Tools",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.72f),
                )
            }

            FireDockIconButton(
                contentDescription = "Content & PDFs",
                selected = false,
                accentColor = FirePalette.Amber,
                sizeDp = btnDp,
                onClick = onContentClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(id = R.drawable.ic_opt_content),
                    contentDescription = "Content & PDFs",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.72f),
                )
            }

            FireDockIconButton(
                contentDescription = "Web Search",
                selected = false,
                accentColor = FirePalette.Ember,
                sizeDp = btnDp,
                onClick = onWebSearchClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(id = R.drawable.ic_opt_web_search),
                    contentDescription = "Web Search",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.72f),
                )
            }

            if (showSwapButton && isDockSwapped) {
                SideSwapHandleButton(
                    sendRight = false,
                    heightDp = btnDp * 0.88f,
                    onClick = onSwapSides,
                )
            }
        }
    }
}

@Composable
private fun CompactBoardMenuCard(
    dualModeEnabled: Boolean,
    uiSizePreset: UiSizePreset,
    uiScale: Float,
    onSelectUiSize: (UiSizePreset) -> Unit,
    onHomeClick: () -> Unit,
    onToggleDual: () -> Unit,
    onExportPng: () -> Unit,
    onExportPdf: () -> Unit,
    onClearBoard: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    PearlescentPillContainer(
        cornerRadius = 14.dp,
        shadowElevation = 16.dp,
        modifier = Modifier.width((206f * uiScale.coerceIn(0.95f, 1.2f)).dp),
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            // Instant UI Size Selector inside Menu
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = Color(0xFF12151C),
                border = BorderStroke(0.5.dp, DockPalette.Divider),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "UI Size",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF94A3B8),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (preset in UiSizePreset.entries) {
                            val active = uiSizePreset == preset
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (active) DockPalette.AccentBlue else Color(0xFF1A1E28),
                                border = BorderStroke(
                                    0.5.dp,
                                    if (active) DockPalette.AccentBlue else Color.White.copy(alpha = 0.14f),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { onSelectUiSize(preset) },
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 5.dp),
                                ) {
                                    Text(
                                        text = preset.shortLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else DockPalette.IconInk,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            MenuRowItem(
                icon = KazhdyyIcons.HomeBoard,
                label = "Subjects Hub",
                accentTint = DockPalette.IconInk,
                onClick = onHomeClick,
            )
            MenuRowItem(
                icon = KazhdyyIcons.SplitDual,
                label = if (dualModeEnabled) "Single Board" else "Dual Board",
                highlighted = dualModeEnabled,
                accentTint = DockPalette.AccentBlue,
                onClick = onToggleDual,
            )
            MenuRowItem(
                icon = KazhdyyIcons.PaletteBg,
                label = "All Tools & Board",
                accentTint = DockPalette.AccentIndigo,
                onClick = onOpenSettings,
            )
            HorizontalDivider(color = DockPalette.Divider, modifier = Modifier.padding(vertical = 1.dp))
            MenuRowItem(
                icon = KazhdyyIcons.ExportShare,
                label = "Export PNG",
                accentTint = DockPalette.AccentTeal,
                onClick = onExportPng,
            )
            MenuRowItem(
                icon = KazhdyyIcons.BookPdf,
                label = "Export PDF",
                accentTint = DockPalette.AccentSky,
                onClick = onExportPdf,
            )
            HorizontalDivider(color = DockPalette.Divider, modifier = Modifier.padding(vertical = 1.dp))
            MenuRowItem(
                icon = Icons.Rounded.Delete,
                label = "Clear Page",
                accentTint = DockPalette.AccentDanger,
                onClick = onClearBoard,
            )
        }
    }
}

@Composable
private fun MenuRowItem(
    icon: ImageVector,
    label: String,
    accentTint: Color,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (highlighted) DockPalette.AccentBlue.copy(alpha = 0.18f) else Color(0xFF12151C),
        border = BorderStroke(
            0.5.dp,
            if (highlighted) DockPalette.AccentBlue.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentTint,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (highlighted) DockPalette.AccentBlue else if (accentTint == DockPalette.AccentDanger) DockPalette.AccentDanger else DockPalette.IconInk,
            )
        }
    }
}

@Composable
private fun PagesCornerDock(
    currentPage: Int,
    totalPages: Int,
    isDockSwapped: Boolean,
    showSwapButton: Boolean = true,
    flamePhase: Float,
    uiScale: Float,
    onSwapSides: () -> Unit,
    onAddPage: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleNavigator: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val btnSize = (36f * uiScale).dp
    val iconSize = (19f * uiScale).dp

    FireDockContainer(
        cornerRadius = (13f * uiScale.coerceIn(0.9f, 1.25f)).dp,
        flamePhase = flamePhase,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = (6f * uiScale).dp, vertical = (5f * uiScale).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((3f * uiScale).dp),
        ) {
            if (showSwapButton && isDockSwapped) {
                SideSwapHandleButton(
                    sendRight = true,
                    heightDp = btnSize * 0.90f,
                    onClick = onSwapSides,
                )
            }

            IconButton(
                onClick = onAddPage,
                modifier = Modifier.size(btnSize),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_page_add),
                    contentDescription = "Add Page",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(iconSize * 1.05f),
                )
            }

            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .height((18f * uiScale).dp)
                    .background(DockPalette.Divider),
            )

            IconButton(
                onClick = onPrevious,
                enabled = currentPage > 1,
                modifier = Modifier.size(btnSize),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_page_prev),
                    contentDescription = "Previous Page",
                    contentScale = ContentScale.Fit,
                    alpha = if (currentPage > 1) 1f else 0.35f,
                    modifier = Modifier.size(iconSize * 1.05f),
                )
            }

            AnimatedContent(
                targetState = "$currentPage/$totalPages",
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.88f)) togetherWith fadeOut()
                },
                label = "pageCounter",
            ) { label ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF151820),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.20f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleNavigator),
                ) {
                    Text(
                        text = label,
                        fontSize = (12f * uiScale.coerceIn(0.95f, 1.25f)).sp,
                        fontWeight = FontWeight.Bold,
                        color = FirePalette.WhiteInk,
                        modifier = Modifier.padding(
                            horizontal = (9f * uiScale).dp,
                            vertical = (4f * uiScale).dp,
                        ),
                    )
                }
            }

            IconButton(
                onClick = onNext,
                enabled = currentPage < totalPages,
                modifier = Modifier.size(btnSize),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_page_next),
                    contentDescription = "Next Page",
                    contentScale = ContentScale.Fit,
                    alpha = if (currentPage < totalPages) 1f else 0.35f,
                    modifier = Modifier.size(iconSize * 1.05f),
                )
            }

            if (showSwapButton && !isDockSwapped) {
                SideSwapHandleButton(
                    sendRight = false,
                    heightDp = btnSize * 0.90f,
                    onClick = onSwapSides,
                )
            }
        }
    }
}

@Composable
private fun CenterToolDock(
    toolState: PaneToolState,
    penOpen: Boolean,
    eraserOpen: Boolean,
    selectOpen: Boolean,
    shapesOpen: Boolean,
    flamePhase: Float,
    uiScale: Float,
    compactDual: Boolean,
    onSelectPointerClick: () -> Unit,
    onPenClick: () -> Unit,
    onEraserClick: () -> Unit,
    onShapesClick: () -> Unit,
    onPanClick: () -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    val rawBtn = if (compactDual) (34f * uiScale).coerceAtMost(46f) else (38f * uiScale)
    val btnDp = rawBtn.dp
    val undoDp = (rawBtn * 0.92f).dp
    val iconUndoDp = (rawBtn * 0.56f).dp

    val activeInkColor = Color(toolState.selectedColorArgb)
    val effectiveInkAccent = if (activeInkColor == Color(0xFFF8FAFC)) FirePalette.Ember else activeInkColor

    FireDockContainer(
        cornerRadius = (14f * uiScale.coerceIn(0.9f, 1.25f)).dp,
        flamePhase = flamePhase,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = (if (compactDual) 6f else 8f * uiScale).dp,
                vertical = (5f * uiScale).dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((if (compactDual) 3f else 4f * uiScale).dp),
        ) {
            // 1. Pen Option (dynamically swaps icon for active pen type + color)
            val inPenFamily = toolState.selectedTool == BoardTool.PEN ||
                toolState.selectedTool == BoardTool.HIGHLIGHTER
            val penDrawableRes = if (toolState.selectedTool == BoardTool.HIGHLIGHTER) {
                DrawableIconMap.highlighter(toolState.selectedColorArgb)
            } else {
                DrawableIconMap.penIconFor(toolState.penStyle, toolState.selectedColorArgb)
            }
            FireDockIconButton(
                contentDescription = "Pen",
                selected = (inPenFamily || penOpen) && !shapesOpen && !eraserOpen && !selectOpen,
                accentColor = if (toolState.penStyle == PenStyle.LASER_POINTER) Color(0xFFEF4444) else effectiveInkAccent,
                sizeDp = btnDp,
                onClick = onPenClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(id = penDrawableRes),
                    contentDescription = "Pen",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.74f),
                )
            }

            // 2. Eraser Option (houses Stroke / Pixel / Clear Page)
            FireDockIconButton(
                contentDescription = "Eraser",
                selected = (toolState.selectedTool == BoardTool.ERASER || eraserOpen) && !shapesOpen,
                accentColor = FirePalette.Amber,
                sizeDp = btnDp,
                onClick = onEraserClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(
                        id = if (toolState.eraserStyle == EraserStyle.STROKE) {
                            R.drawable.ic_eraser_stroke
                        } else {
                            R.drawable.ic_eraser_pixel
                        },
                    ),
                    contentDescription = "Eraser",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.72f),
                )
            }

            // 3. Shapes Tool
            FireDockIconButton(
                contentDescription = "Shapes",
                selected = toolState.selectedTool == BoardTool.SHAPE || shapesOpen,
                accentColor = if (toolState.selectedTool == BoardTool.SHAPE) effectiveInkAccent else FirePalette.Amber,
                sizeDp = btnDp,
                onClick = onShapesClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(id = R.drawable.ic_tool_shapes),
                    contentDescription = "Shapes",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.72f),
                )
            }

            // 4. Select / Lasso Tool (dynamically matches active mode)
            val selectOnlyFamily = toolState.selectedTool == BoardTool.SELECT ||
                toolState.selectedTool == BoardTool.LASSO
            FireDockIconButton(
                contentDescription = "Select / Lasso",
                selected = (selectOnlyFamily || selectOpen) && !shapesOpen,
                accentColor = FirePalette.Ember,
                sizeDp = btnDp,
                onClick = onSelectPointerClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(
                        id = if (toolState.selectedTool == BoardTool.LASSO) {
                            R.drawable.ic_tool_lasso
                        } else {
                            R.drawable.ic_tool_select
                        },
                    ),
                    contentDescription = "Select / Lasso",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.72f),
                )
            }

            // 5. Pan Tool
            FireDockIconButton(
                contentDescription = "Zoom / Pan",
                selected = toolState.selectedTool == BoardTool.PAN && !shapesOpen,
                accentColor = FirePalette.Amber,
                sizeDp = btnDp,
                onClick = onPanClick,
            ) { _, _, _ ->
                Image(
                    painter = painterResource(id = R.drawable.ic_tool_pan),
                    contentDescription = "Zoom / Pan",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(btnDp * 0.72f),
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(0.5.dp)
                    .height(btnDp * 0.52f)
                    .background(DockPalette.Divider),
            )

            // 6. Undo / Redo
            IconButton(
                onClick = onUndo,
                enabled = toolState.canUndo,
                modifier = Modifier.size(undoDp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_action_undo),
                    contentDescription = "Undo",
                    contentScale = ContentScale.Fit,
                    alpha = if (toolState.canUndo) 1f else 0.35f,
                    modifier = Modifier.size(iconUndoDp * 1.1f),
                )
            }

            IconButton(
                onClick = onRedo,
                enabled = toolState.canRedo,
                modifier = Modifier.size(undoDp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_action_redo),
                    contentDescription = "Redo",
                    contentScale = ContentScale.Fit,
                    alpha = if (toolState.canRedo) 1f else 0.35f,
                    modifier = Modifier.size(iconUndoDp * 1.1f),
                )
            }
        }
    }
}

@Composable
private fun TactileDockIconButton(
    contentDescription: String,
    selected: Boolean,
    accentColor: Color,
    sizeDp: Dp,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    @DrawableRes drawableRes: Int? = null,
    iconTint: Color = DockPalette.IconInk,
    badgeDotColor: Color? = null,
) {
    val animatedSize by animateDpAsState(targetValue = sizeDp, label = "btnSize")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            selected -> 1.04f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tactileScale",
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFF1A1E28) else Color.Transparent,
        border = if (selected) BorderStroke(0.75.dp, accentColor.copy(alpha = 0.72f)) else null,
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = Modifier
            .size(animatedSize)
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (selected) accentColor.copy(alpha = 0.14f) else Color.Transparent,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (drawableRes != null) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(animatedSize * 0.76f),
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(animatedSize * 0.54f),
                )
            }
            if (badgeDotColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.5.dp)
                        .size((animatedSize * 0.20f).coerceAtLeast(7.dp))
                        .clip(CircleShape)
                        .background(badgeDotColor)
                        .border(0.75.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .width(animatedSize * 0.42f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor),
                )
            }
        }
    }
}

@Composable
private fun PanePopoversHost(
    activePopover: ActivePopover,
    toolState: PaneToolState,
    quickShapeEnabled: Boolean,
    multiWriteEnabled: Boolean,
    gesturesEnabled: Boolean,
    twoFingerZoomEnabled: Boolean = true,
    onToggleTwoFingerZoom: (Boolean) -> Unit = {},
    zoomScale: Float,
    showZoomControls: Boolean,
    uiScale: Float,
    onSelectToolMode: (BoardTool) -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onResetZoom: () -> Unit,
    onToggleMultiWrite: (Boolean) -> Unit,
    onToggleGestures: (Boolean) -> Unit,
    onSelectPenStyle: (PenStyle) -> Unit,
    onSelectEraserStyle: (EraserStyle) -> Unit,
    onSelectThickness: (Float) -> Unit,
    onSelectColor: (Long) -> Unit,
    onToggleQuickShape: (Boolean) -> Unit,
    onSelectShapeTool: (BoardShapePreset) -> Unit,
    onClearBoard: () -> Unit,
    onClose: () -> Unit,
) {
    AnimatedVisibility(
        visible = activePopover != ActivePopover.NONE,
        enter = fadeIn() + scaleIn(initialScale = 0.92f) + slideInVertically { it / 4 },
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
    ) {
        when (activePopover) {
            ActivePopover.SELECT -> RefSelectPopover(
                toolState = toolState,
                zoomScale = zoomScale,
                showZoomControls = showZoomControls,
                uiScale = uiScale,
                onSelectToolMode = onSelectToolMode,
                onZoomOut = onZoomOut,
                onZoomIn = onZoomIn,
                onResetZoom = onResetZoom,
                onClose = onClose,
            )
            ActivePopover.PEN -> RefPenPopover(
                toolState = toolState,
                multiWriteEnabled = multiWriteEnabled,
                gesturesEnabled = gesturesEnabled,
                twoFingerZoomEnabled = twoFingerZoomEnabled,
                uiScale = uiScale,
                onSelectToolMode = onSelectToolMode,
                onToggleMultiWrite = onToggleMultiWrite,
                onToggleGestures = onToggleGestures,
                onToggleTwoFingerZoom = onToggleTwoFingerZoom,
                onSelectStyle = onSelectPenStyle,
                onSelectThickness = onSelectThickness,
                onSelectColor = onSelectColor,
                onClose = onClose,
            )
            ActivePopover.HIGHLIGHTER -> RefHighlighterPopover(
                toolState = toolState,
                uiScale = uiScale,
                onSelectThickness = onSelectThickness,
                onSelectColor = onSelectColor,
                onClose = onClose,
            )
            ActivePopover.ERASER -> RefEraserPopover(
                toolState = toolState,
                uiScale = uiScale,
                onSelectStyle = onSelectEraserStyle,
                onSelectThickness = onSelectThickness,
                onClearBoard = onClearBoard,
                onClose = onClose,
            )
            ActivePopover.SHAPES -> RefShapesPopover(
                toolState = toolState,
                quickShapeEnabled = quickShapeEnabled,
                uiScale = uiScale,
                onToggleQuickShape = onToggleQuickShape,
                onSelectThickness = onSelectThickness,
                onSelectShapeTool = onSelectShapeTool,
                onSelectColor = onSelectColor,
                onClose = onClose,
            )
            ActivePopover.NONE -> Unit
        }
    }
}

@Composable
private fun RefSelectPopover(
    toolState: PaneToolState,
    zoomScale: Float,
    showZoomControls: Boolean,
    uiScale: Float,
    onSelectToolMode: (BoardTool) -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onResetZoom: () -> Unit,
    onClose: () -> Unit,
) {
    val tileDp = (40f * uiScale.coerceIn(0.9f, 1.25f)).dp

    PopoverCardShell(
        headerDrawableRes = when (toolState.selectedTool) {
            BoardTool.LASSO -> R.drawable.ic_tool_lasso
            else -> R.drawable.ic_tool_select
        },
        onClose = onClose,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModeChoiceTile(
                    drawableRes = R.drawable.ic_tool_select,
                    label = "Select",
                    selected = toolState.selectedTool == BoardTool.SELECT,
                    accent = DockPalette.AccentBlue,
                    sizeDp = tileDp,
                    onClick = { onSelectToolMode(BoardTool.SELECT) },
                )
                ModeChoiceTile(
                    drawableRes = R.drawable.ic_tool_lasso,
                    label = "Lasso",
                    selected = toolState.selectedTool == BoardTool.LASSO,
                    accent = DockPalette.AccentBlue,
                    sizeDp = tileDp,
                    onClick = { onSelectToolMode(BoardTool.LASSO) },
                )
            }

            if (showZoomControls) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF14171F),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .size(width = 34.dp, height = 28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onZoomOut),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("−", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF14171F),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onResetZoom),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Text(
                                text = "${(zoomScale * 100).toInt()}%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF14171F),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .size(width = 34.dp, height = 28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onZoomIn),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChoiceTile(
    @DrawableRes drawableRes: Int,
    label: String,
    selected: Boolean,
    accent: Color,
    sizeDp: Dp,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.18f) else Color(0xFF13161E),
        border = BorderStroke(
            if (selected) 1.dp else 0.5.dp,
            if (selected) accent else Color.White.copy(alpha = 0.14f),
        ),
        modifier = Modifier
            .width(sizeDp + 16.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(sizeDp * 0.65f),
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color.White else KazhdyyTokens.TextSecondary,
            )
        }
    }
}

@Composable
private fun PopoverCardShell(
    headerIcon: ImageVector? = null,
    @DrawableRes headerDrawableRes: Int? = null,
    previewColor: Color? = null,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(0.5.dp, DockPalette.BorderLight),
        shadowElevation = 18.dp,
    ) {
        Column(modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(DockPalette.DockBrush)) {
            Row(
                modifier = Modifier
                    .background(DockPalette.HeaderBrush)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (headerDrawableRes != null) {
                        Image(
                            painter = painterResource(id = headerDrawableRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(18.dp),
                        )
                    } else if (headerIcon != null) {
                        Icon(
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (previewColor != null) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(previewColor)
                                .border(0.75.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(20.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Box(modifier = Modifier.padding(10.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ColorSwatchTray(
    selectedColorArgb: Long,
    uiScale: Float,
    onSelectColor: (Long) -> Unit,
) {
    val swatchDp = (22f * uiScale.coerceIn(0.9f, 1.3f)).dp

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = DockPalette.SwatchTrayDark,
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        // Exact 2x5 grid matching sprite sheets:
        // Row 1: White, Black, Red, Orange, Yellow
        // Row 2: Green, Cyan, Blue, Purple, Pink
        Column(
            modifier = Modifier.padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (col in 0 until 5) {
                        val colorArgb = SWATCH_GRID_COLORS[row * 5 + col]
                        val isSelected = selectedColorArgb == colorArgb
                        Box(
                            modifier = Modifier
                                .size(swatchDp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(colorArgb))
                                .border(
                                    width = if (isSelected) 2.dp else 0.5.dp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .clickable { onSelectColor(colorArgb) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefPenPopover(
    toolState: PaneToolState,
    multiWriteEnabled: Boolean,
    gesturesEnabled: Boolean,
    twoFingerZoomEnabled: Boolean,
    uiScale: Float,
    onSelectToolMode: (BoardTool) -> Unit,
    onToggleMultiWrite: (Boolean) -> Unit,
    onToggleGestures: (Boolean) -> Unit,
    onToggleTwoFingerZoom: (Boolean) -> Unit,
    onSelectStyle: (PenStyle) -> Unit,
    onSelectThickness: (Float) -> Unit,
    onSelectColor: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val tileDp = (38f * uiScale.coerceIn(0.9f, 1.3f)).dp
    val dotCellDp = (30f * uiScale.coerceIn(0.9f, 1.3f)).dp

    PopoverCardShell(
        headerDrawableRes = DrawableIconMap.penIconFor(toolState.penStyle, toolState.selectedColorArgb),
        previewColor = Color(toolState.selectedColorArgb),
        onClose = onClose,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (toolState.penStyle != PenStyle.LASER_POINTER) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (preset in PEN_THICKNESS_PRESETS) {
                                val active = abs(toolState.penThicknessDp - preset) < 0.8f
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(dotCellDp)
                                        .clip(CircleShape)
                                        .background(if (active) DockPalette.CardWhite else Color.Transparent)
                                        .border(
                                            0.75.dp,
                                            if (active) DockPalette.AccentBlue else DockPalette.Divider,
                                            CircleShape,
                                        )
                                        .clickable { onSelectThickness(preset) },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size((preset * 0.95f * uiScale.coerceIn(0.9f, 1.2f)).coerceIn(3f, 15f).dp)
                                            .clip(CircleShape)
                                            .background(Color(toolState.selectedColorArgb))
                                            .border(0.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                    )
                                }
                            }
                        }
                    }

                    // Pen styles row: Standard, Marker, Fountain, Highlighter, Magic Pen
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        TactileDockIconButton(
                            drawableRes = DrawableIconMap.standardPen(toolState.selectedColorArgb),
                            contentDescription = "Standard Pen",
                            selected = toolState.selectedTool == BoardTool.PEN && toolState.penStyle == PenStyle.STANDARD,
                            accentColor = DockPalette.AccentBlue,
                            sizeDp = tileDp,
                            onClick = {
                                onSelectToolMode(BoardTool.PEN)
                                onSelectStyle(PenStyle.STANDARD)
                            },
                        )
                        TactileDockIconButton(
                            drawableRes = DrawableIconMap.bulletMarker(toolState.selectedColorArgb),
                            contentDescription = "Marker",
                            selected = toolState.selectedTool == BoardTool.PEN && toolState.penStyle == PenStyle.MARKER,
                            accentColor = DockPalette.AccentBlue,
                            sizeDp = tileDp,
                            onClick = {
                                onSelectToolMode(BoardTool.PEN)
                                onSelectStyle(PenStyle.MARKER)
                            },
                        )
                        TactileDockIconButton(
                            drawableRes = DrawableIconMap.fountainPen(toolState.selectedColorArgb),
                            contentDescription = "Fountain Pen",
                            selected = toolState.selectedTool == BoardTool.PEN && toolState.penStyle == PenStyle.FOUNTAIN,
                            accentColor = DockPalette.AccentBlue,
                            sizeDp = tileDp,
                            onClick = {
                                onSelectToolMode(BoardTool.PEN)
                                onSelectStyle(PenStyle.FOUNTAIN)
                            },
                        )
                        TactileDockIconButton(
                            drawableRes = DrawableIconMap.highlighter(toolState.selectedColorArgb),
                            contentDescription = "Highlighter",
                            selected = toolState.selectedTool == BoardTool.HIGHLIGHTER,
                            accentColor = DockPalette.AccentAmber,
                            sizeDp = tileDp,
                            onClick = { onSelectToolMode(BoardTool.HIGHLIGHTER) },
                        )
                        TactileDockIconButton(
                            drawableRes = DrawableIconMap.magicPen(toolState.selectedColorArgb),
                            contentDescription = "Magic Pen / Laser",
                            selected = toolState.selectedTool == BoardTool.PEN && toolState.penStyle == PenStyle.LASER_POINTER,
                            accentColor = Color(0xFFEF4444),
                            sizeDp = tileDp,
                            onClick = {
                                onSelectToolMode(BoardTool.PEN)
                                onSelectStyle(PenStyle.LASER_POINTER)
                            },
                        )
                    }
                }

                ColorSwatchTray(
                    selectedColorArgb = toolState.selectedColorArgb,
                    uiScale = uiScale,
                    onSelectColor = onSelectColor,
                )
            }

            // Mutually exclusive mode switch: Multi-Write vs 2/3-Finger Gestures
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (multiWriteEnabled) DockPalette.AccentBlue.copy(alpha = 0.22f) else Color(0xFF13161E),
                    border = BorderStroke(
                        if (multiWriteEnabled) 1.dp else 0.5.dp,
                        if (multiWriteEnabled) DockPalette.AccentBlue else Color.White.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleMultiWrite(!multiWriteEnabled) },
                ) {
                    Text(
                        text = "Multi-Write",
                        fontSize = 11.sp,
                        fontWeight = if (multiWriteEnabled) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (multiWriteEnabled) Color.White else KazhdyyTokens.TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (gesturesEnabled) DockPalette.AccentTeal.copy(alpha = 0.22f) else Color(0xFF13161E),
                    border = BorderStroke(
                        if (gesturesEnabled) 1.dp else 0.5.dp,
                        if (gesturesEnabled) DockPalette.AccentTeal else Color.White.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleGestures(!gesturesEnabled) },
                ) {
                    Text(
                        text = "2/3 Gestures",
                        fontSize = 11.sp,
                        fontWeight = if (gesturesEnabled) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (gesturesEnabled) Color.White else KazhdyyTokens.TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (twoFingerZoomEnabled) DockPalette.AccentSky.copy(alpha = 0.28f) else Color(0xFF13161E),
                    border = BorderStroke(
                        if (twoFingerZoomEnabled) 1.dp else 0.5.dp,
                        if (twoFingerZoomEnabled) DockPalette.AccentSky else Color.White.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleTwoFingerZoom(!twoFingerZoomEnabled) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_tool_pan),
                            contentDescription = "2-Finger Zoom",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "2-Finger Zoom",
                            fontSize = 11.sp,
                            fontWeight = if (twoFingerZoomEnabled) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (twoFingerZoomEnabled) Color.White else KazhdyyTokens.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefHighlighterPopover(
    toolState: PaneToolState,
    uiScale: Float,
    onSelectThickness: (Float) -> Unit,
    onSelectColor: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val dotCellDp = (34f * uiScale.coerceIn(0.9f, 1.3f)).dp

    PopoverCardShell(
        headerDrawableRes = DrawableIconMap.highlighter(toolState.selectedColorArgb),
        previewColor = Color(toolState.selectedColorArgb),
        onClose = onClose,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (preset in HIGHLIGHTER_THICKNESS_PRESETS) {
                    val active = abs(toolState.highlighterThicknessDp - preset) < 2f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(dotCellDp)
                            .clip(CircleShape)
                            .background(if (active) DockPalette.CardWhite else Color.Transparent)
                            .border(
                                0.75.dp,
                                if (active) DockPalette.AccentBlue else DockPalette.Divider,
                                CircleShape,
                            )
                            .clickable { onSelectThickness(preset) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size((preset * 0.48f).coerceIn(6f, 18f).dp)
                                .clip(CircleShape)
                                .background(Color(toolState.selectedColorArgb).copy(alpha = 0.72f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                        )
                    }
                }
            }

            ColorSwatchTray(
                selectedColorArgb = toolState.selectedColorArgb,
                uiScale = uiScale,
                onSelectColor = onSelectColor,
            )
        }
    }
}

@Composable
private fun RefEraserPopover(
    toolState: PaneToolState,
    uiScale: Float,
    onSelectStyle: (EraserStyle) -> Unit,
    onSelectThickness: (Float) -> Unit,
    onClearBoard: () -> Unit,
    onClose: () -> Unit,
) {
    val tileDp = (38f * uiScale.coerceIn(0.9f, 1.3f)).dp
    val dotCellDp = (30f * uiScale.coerceIn(0.9f, 1.3f)).dp

    PopoverCardShell(
        headerDrawableRes = if (toolState.eraserStyle == EraserStyle.STROKE) {
            R.drawable.ic_eraser_stroke
        } else {
            R.drawable.ic_eraser_pixel
        },
        onClose = onClose,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TactileDockIconButton(
                    drawableRes = R.drawable.ic_eraser_stroke,
                    contentDescription = "Stroke Eraser",
                    selected = toolState.eraserStyle == EraserStyle.STROKE,
                    accentColor = DockPalette.AccentSky,
                    sizeDp = tileDp,
                    onClick = { onSelectStyle(EraserStyle.STROKE) },
                )
                TactileDockIconButton(
                    drawableRes = R.drawable.ic_eraser_pixel,
                    contentDescription = "Pixel Eraser",
                    selected = toolState.eraserStyle == EraserStyle.PIXEL,
                    accentColor = DockPalette.AccentSky,
                    sizeDp = tileDp,
                    onClick = { onSelectStyle(EraserStyle.PIXEL) },
                )

                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(20.dp)
                        .background(DockPalette.Divider),
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF281214),
                    border = BorderStroke(0.5.dp, DockPalette.AccentDanger.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .size(tileDp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onClearBoard),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_eraser_clear_all),
                            contentDescription = "Clear Page",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(tileDp * 0.72f),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                for (preset in ERASER_THICKNESS_PRESETS) {
                    val active = abs(toolState.eraserThicknessDp - preset) < 2f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(dotCellDp)
                            .clip(CircleShape)
                            .background(if (active) DockPalette.CardWhite else Color.Transparent)
                            .border(
                                0.75.dp,
                                if (active) DockPalette.AccentSky else DockPalette.Divider,
                                CircleShape,
                            )
                            .clickable { onSelectThickness(preset) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size((preset * 0.36f).coerceIn(6f, 16f).dp)
                                .clip(CircleShape)
                                .border(1.4.dp, DockPalette.IconInk, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

private fun iconForShapePreset(preset: BoardShapePreset): ImageVector = when (preset) {
    BoardShapePreset.LINE -> KazhdyyIcons.ShapeLine
    BoardShapePreset.ARROW -> KazhdyyIcons.ShapeArrow
    BoardShapePreset.CIRCLE, BoardShapePreset.SPHERE, BoardShapePreset.VENN -> KazhdyyIcons.ShapeCircle
    BoardShapePreset.OVAL -> KazhdyyIcons.ShapeOval
    BoardShapePreset.SQUARE -> KazhdyyIcons.ShapeSquare
    BoardShapePreset.RECTANGLE -> KazhdyyIcons.ShapeRectangle
    BoardShapePreset.TRIANGLE -> KazhdyyIcons.ShapeTriangle
    BoardShapePreset.RIGHT_TRIANGLE -> KazhdyyIcons.SetSquare
    BoardShapePreset.PENTAGON -> KazhdyyIcons.ShapePentagon
    BoardShapePreset.CUBOID, BoardShapePreset.PRISM -> KazhdyyIcons.Shapes3D
    BoardShapePreset.CYLINDER -> KazhdyyIcons.ShapeCylinder
    BoardShapePreset.CONE -> KazhdyyIcons.ShapeCone
}

@Composable
private fun RefShapesPopover(
    toolState: PaneToolState,
    quickShapeEnabled: Boolean,
    uiScale: Float,
    onToggleQuickShape: (Boolean) -> Unit,
    onSelectThickness: (Float) -> Unit,
    onSelectShapeTool: (BoardShapePreset) -> Unit,
    onSelectColor: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val tileDp = (34f * uiScale.coerceIn(0.9f, 1.3f)).dp
    val dotCellDp = (28f * uiScale.coerceIn(0.9f, 1.25f)).dp

    PopoverCardShell(
        headerDrawableRes = DrawableIconMap.shapeDrawableFor(toolState.shapePreset),
        previewColor = Color(toolState.selectedColorArgb),
        onClose = onClose,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Top row: stroke width dots + Auto QuickShape toggle
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (preset in PEN_THICKNESS_PRESETS) {
                        val active = abs(toolState.penThicknessDp - preset) < 0.8f
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(dotCellDp)
                                .clip(CircleShape)
                                .background(if (active) DockPalette.CardWhite else Color.Transparent)
                                .border(
                                    0.75.dp,
                                    if (active) DockPalette.AccentBlue else DockPalette.Divider,
                                    CircleShape,
                                )
                                .clickable { onSelectThickness(preset) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((preset * 0.9f * uiScale.coerceIn(0.9f, 1.2f)).coerceIn(3f, 14f).dp)
                                    .clip(CircleShape)
                                    .background(Color(toolState.selectedColorArgb))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(18.dp)
                            .background(DockPalette.Divider),
                    )

                    TactileDockIconButton(
                        drawableRes = R.drawable.ic_quickshape,
                        contentDescription = "Auto QuickShape",
                        selected = quickShapeEnabled,
                        accentColor = DockPalette.AccentAmber,
                        sizeDp = dotCellDp,
                        onClick = { onToggleQuickShape(!quickShapeEnabled) },
                    )
                }

                // Shape Grid Row 1 (2D core)
                val row1 = listOf(
                    BoardShapePreset.LINE,
                    BoardShapePreset.ARROW,
                    BoardShapePreset.CIRCLE,
                    BoardShapePreset.OVAL,
                    BoardShapePreset.SQUARE,
                    BoardShapePreset.RECTANGLE,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (shape in row1) {
                        val selected = toolState.selectedTool == BoardTool.SHAPE && toolState.shapePreset == shape
                        TactileDockIconButton(
                            drawableRes = DrawableIconMap.shapeDrawableFor(shape),
                            contentDescription = shape.label,
                            selected = selected,
                            accentColor = DockPalette.AccentBlue,
                            sizeDp = tileDp,
                            onClick = { onSelectShapeTool(shape) },
                        )
                    }
                }

                // Shape Grid Row 2 (Triangles, Polygon & 3D)
                val row2 = listOf(
                    BoardShapePreset.TRIANGLE,
                    BoardShapePreset.RIGHT_TRIANGLE,
                    BoardShapePreset.PENTAGON,
                    BoardShapePreset.CUBOID,
                    BoardShapePreset.CYLINDER,
                    BoardShapePreset.CONE,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (shape in row2) {
                        val selected = toolState.selectedTool == BoardTool.SHAPE && toolState.shapePreset == shape
                        TactileDockIconButton(
                            drawableRes = DrawableIconMap.shapeDrawableFor(shape),
                            contentDescription = shape.label,
                            selected = selected,
                            accentColor = if (shape == BoardShapePreset.CUBOID || shape == BoardShapePreset.CYLINDER || shape == BoardShapePreset.CONE) {
                                DockPalette.AccentIndigo
                            } else {
                                DockPalette.AccentBlue
                            },
                            sizeDp = tileDp,
                            onClick = { onSelectShapeTool(shape) },
                        )
                    }
                }
            }

            ColorSwatchTray(
                selectedColorArgb = toolState.selectedColorArgb,
                uiScale = uiScale,
                onSelectColor = onSelectColor,
            )
        }
    }
}

@Composable
private fun GestureFeedbackBadge(
    label: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = label != null,
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
            shadowElevation = 8.dp,
        ) {
            Box(modifier = Modifier.background(DockPalette.HeaderBrush)) {
                Text(
                    text = label.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun rememberMinuteAlignedClockText(): androidx.compose.runtime.State<String> {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val millisIntoMinute = nowMillis % 60_000L
            delay((60_000L - millisIntoMinute).coerceAtLeast(1_000L))
        }
    }
    return remember(nowMillis) {
        mutableStateOf(
            SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(Date(nowMillis))
        )
    }
}
