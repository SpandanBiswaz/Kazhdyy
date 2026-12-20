package com.kazhdyy.whiteboard.ui.pdf

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kazhdyy.whiteboard.canvas.BoardPaneController
import com.kazhdyy.whiteboard.canvas.BoardTool
import com.kazhdyy.whiteboard.canvas.PalmEraseSensitivity
import com.kazhdyy.whiteboard.canvas.PaneToolState
import com.kazhdyy.whiteboard.model.PdfAttachment
import com.kazhdyy.whiteboard.pdf.LazyPdfPageRenderer
import com.kazhdyy.whiteboard.pdf.PdfInkOverlayView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class PdfInteractionMode {
    ANNOTATE,
    PAN_ZOOM,
}

/**
 * Renders the active PDF as a pinned document card ON the whiteboard sharing the exact same
 * world-space transform (`zoomScale`, `panOffsetX`, `panOffsetY`) with `TransformOrigin(0f, 0f)`.
 *
 * There is NO full-screen dimmed overlay and NO full-screen touch blocker: any touch outside
 * the PDF card passes straight through to [WhiteboardCanvasView].
 */
@Composable
fun FloatingPdfWindow(
    attachment: PdfAttachment,
    pdfInkController: BoardPaneController,
    activeToolbarState: PaneToolState,
    simpleViewEnabled: Boolean,
    palmSensitivity: PalmEraseSensitivity,
    gesturesEnabled: Boolean,
    scratchOutEnabled: Boolean = true,
    zoomScale: Float = 1f,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    onViewportChanged: (zoom: Float, panX: Float, panY: Float) -> Unit = { _, _, _ -> },
    onGeometryChanged: (xFraction: Float, yFraction: Float, wFraction: Float, hFraction: Float) -> Unit,
    onPageChanged: (targetPage: Int, totalPages: Int) -> Unit,
    onToggleMinimized: (Boolean) -> Unit,
    onClose: () -> Unit,
    onSnipToBoard: () -> Unit,
    onSnipRegionToBoard: (leftFrac: Float, topFrac: Float, rightFrac: Float, bottomFrac: Float) -> Unit = { _, _, _, _ -> },
    onPdfStrokeCommitted: () -> Unit,
    onSelectDarkInkForPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val renderer = remember(context) { LazyPdfPageRenderer(context.applicationContext) }
    val cleanupScope = rememberCoroutineScope()

    var totalPages by remember(attachment.sourceUriOrPath) { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var interactionMode by remember { mutableStateOf(PdfInteractionMode.ANNOTATE) }
    var stripSize by remember { mutableStateOf(IntSize.Zero) }
    var lastSyncedPage by remember(attachment.sourceUriOrPath) { mutableIntStateOf(-1) }
    var isSnipping by remember(attachment.sourceUriOrPath) { mutableStateOf(false) }
    var snipStart by remember(attachment.sourceUriOrPath, attachment.currentPage) { mutableStateOf<Offset?>(null) }
    var snipEnd by remember(attachment.sourceUriOrPath, attachment.currentPage) { mutableStateOf<Offset?>(null) }
    var isPdfSelected by remember(attachment.sourceUriOrPath) { mutableStateOf(false) }

    val toolbarWantsPan = activeToolbarState.selectedTool == BoardTool.PAN
    val toolbarWantsSelect = activeToolbarState.selectedTool == BoardTool.SELECT ||
        activeToolbarState.selectedTool == BoardTool.LASSO
    val effectivePanZoom = interactionMode == PdfInteractionMode.PAN_ZOOM || toolbarWantsPan
    LaunchedEffect(toolbarWantsSelect) {
        if (!toolbarWantsSelect) isPdfSelected = false
    }

    // Keep latest values readable from long-lived pointerInput coroutines without restarting them mid-gesture.
    val latestZoom by rememberUpdatedState(zoomScale)
    val latestPanX by rememberUpdatedState(panOffsetX)
    val latestPanY by rememberUpdatedState(panOffsetY)
    val latestEffectivePanZoom by rememberUpdatedState(effectivePanZoom)
    val latestToolbarWantsSelect by rememberUpdatedState(toolbarWantsSelect)
    val latestIsSnipping by rememberUpdatedState(isSnipping)
    val latestOnViewportChanged by rememberUpdatedState(onViewportChanged)
    val latestOnGeometryChanged by rememberUpdatedState(onGeometryChanged)
    val latestAttachment by rememberUpdatedState(attachment)

    DisposableEffect(renderer) {
        onDispose {
            pageBitmap = null
            cleanupScope.launch(Dispatchers.IO) {
                renderer.close()
            }
        }
    }

    LaunchedEffect(attachment.sourceUriOrPath) {
        loadError = null
        totalPages = 0
        pageBitmap = null
        lastSyncedPage = -1
        runCatching { renderer.open(attachment.sourceUriOrPath) }
            .onSuccess { count -> totalPages = count }
            .onFailure { err -> loadError = err.message ?: "Unable to open PDF" }
    }

    // Transparent pass-through container: NO background, NO full-screen pointerInput.
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopStart,
    ) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val safeBmp = pageBitmap?.takeUnless { it.isRecycled }
        if (pageBitmap != null && safeBmp == null) {
            LaunchedEffect(pageBitmap) { pageBitmap = null }
        }

        val pageAspect = if (safeBmp != null && safeBmp.height > 0) {
            safeBmp.width.toFloat() / safeBmp.height.toFloat()
        } else {
            DEFAULT_PDF_ASPECT
        }

        // Size card to actual PDF page aspect ratio, leaving plenty of visible whiteboard around it.
        val desiredWpx = containerW * attachment.windowWidthFraction.coerceIn(0.28f, 0.72f)
        val maxCardHpx = containerH * 0.76f
        val cardWpx: Float
        val cardHpx: Float
        if (desiredWpx / pageAspect > maxCardHpx) {
            cardHpx = maxCardHpx
            cardWpx = cardHpx * pageAspect
        } else {
            cardWpx = desiredWpx
            cardHpx = cardWpx / pageAspect
        }

        // World-space top-left of the pinned PDF card (shared single source of truth with WhiteboardCanvasView).
        val worldLeftPx = (containerW * attachment.windowXFraction)
            .coerceIn(0f, (containerW - cardWpx).coerceAtLeast(0f))
        val worldTopPx = (containerH * attachment.windowYFraction)
            .coerceIn(0f, (containerH - cardHpx).coerceAtLeast(0f))

        // Screen-space bounds after unified board zoom & pan.
        // We lay out the PDF card directly at its exact zoomed pixel size & offset (NO graphicsLayer scale)
        // so Android delivers 1:1 view-local MotionEvent coordinates straight to PdfInkOverlayView.
        // Strictly lock scaledHpx = scaledWpx / pageAspect so the PDF never stretches at any zoom level.
        val safeZoom = zoomScale.coerceIn(0.25f, 5.0f)
        val cardScreenX = worldLeftPx * safeZoom + panOffsetX
        val cardScreenY = worldTopPx * safeZoom + panOffsetY
        val latestCardScreenX by rememberUpdatedState(cardScreenX)
        val latestCardScreenY by rememberUpdatedState(cardScreenY)
        val scaledWpx = (cardWpx * safeZoom).coerceAtLeast(16f)
        val scaledHpx = scaledWpx / pageAspect
        val scaledWDp = with(density) { scaledWpx.toDp() }
        val scaledHDp = with(density) { scaledHpx.toDp() }

        val renderWidthPx = scaledWpx
            .roundToInt()
            .coerceIn(540, MAX_PDF_RENDER_WIDTH_PX)

        LaunchedEffect(attachment.sourceUriOrPath, attachment.currentPage, totalPages, renderWidthPx) {
            if (totalPages > 0) {
                pageBitmap = runCatching {
                    renderer.renderPage(attachment.currentPage, renderWidthPx)
                }.getOrNull()
            }
        }

        // Minimized Compact Pill (hidden in Simple View)
        AnimatedVisibility(
            visible = attachment.isMinimized && !simpleViewEnabled,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 62.dp, end = 14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF14171D).copy(alpha = 0.95f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier
                        .clickable { onToggleMinimized(false) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF3B82F6)),
                    )
                    Text(
                        text = "${attachment.displayName} • ${attachment.currentPage + 1}/${totalPages.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFF3F4F6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(160.dp),
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(22.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Detach PDF",
                            tint = Color(0xFF9CA3AF),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        // Pinned PDF Document Card (touches outside this card pass straight through to WhiteboardCanvasView)
        if (!attachment.isMinimized) {
            val touchSlopPx = with(density) { 12.dp.toPx() }
            Box(
                modifier = Modifier
                    .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                    .offset { IntOffset(cardScreenX.roundToInt(), cardScreenY.roundToInt()) }
                    .requiredSize(width = scaledWDp, height = scaledHDp)
                    .shadow(elevation = 10.dp, shape = RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp))
                    .border(
                        width = if (isPdfSelected && !simpleViewEnabled) 2.dp else 1.dp,
                        color = when {
                            isPdfSelected && !simpleViewEnabled -> Color(0xFF3B82F6)
                            toolbarWantsSelect && !simpleViewEnabled -> Color(0xFF3B82F6).copy(alpha = 0.45f)
                            else -> Color.White.copy(alpha = 0.22f)
                        },
                        shape = RoundedCornerShape(6.dp),
                    )
                    .background(Color.White)
                    .pointerInput(attachment.sourceUriOrPath) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var pinchMoved = false
                            var accumulatedMove = 0f
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (latestIsSnipping || latestToolbarWantsSelect) continue
                                val wantsPan = latestEffectivePanZoom
                                if (wantsPan) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f || panChange.x != 0f || panChange.y != 0f) {
                                        val nextZoom = (latestZoom * zoomChange).coerceIn(0.25f, 5.0f)
                                        val scaleRatio = nextZoom / latestZoom.coerceAtLeast(0.25f)
                                        val centroid = event.calculateCentroid(useCurrent = true)
                                        val screenCentroidX = latestCardScreenX + centroid.x
                                        val screenCentroidY = latestCardScreenY + centroid.y
                                        val nextPanX = if (pressedCount >= 2 && zoomChange != 1f) {
                                            screenCentroidX - (screenCentroidX - latestPanX) * scaleRatio + panChange.x
                                        } else {
                                            latestPanX + panChange.x
                                        }
                                        val nextPanY = if (pressedCount >= 2 && zoomChange != 1f) {
                                            screenCentroidY - (screenCentroidY - latestPanY) * scaleRatio + panChange.y
                                        } else {
                                            latestPanY + panChange.y
                                        }
                                        latestOnViewportChanged(nextZoom, nextPanX, nextPanY)
                                        event.changes.forEach { it.consume() }
                                    }
                                } else if (pressedCount == 2) {
                                    // In Draw mode, only intercept 2-finger pinch/drag once movement exceeds touch slop
                                    // so quick 2-finger Undo and 3-finger Redo taps are NEVER swallowed.
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    accumulatedMove += hypot(panChange.x, panChange.y) + abs(zoomChange - 1f) * 180f
                                    if (!pinchMoved && accumulatedMove >= touchSlopPx) {
                                        pinchMoved = true
                                    }
                                    if (pinchMoved && (zoomChange != 1f || panChange.x != 0f || panChange.y != 0f)) {
                                        val nextZoom = (latestZoom * zoomChange).coerceIn(0.25f, 5.0f)
                                        val scaleRatio = nextZoom / latestZoom.coerceAtLeast(0.25f)
                                        val centroid = event.calculateCentroid(useCurrent = true)
                                        val screenCentroidX = latestCardScreenX + centroid.x
                                        val screenCentroidY = latestCardScreenY + centroid.y
                                        val nextPanX = screenCentroidX - (screenCentroidX - latestPanX) * scaleRatio + panChange.x
                                        val nextPanY = screenCentroidY - (screenCentroidY - latestPanY) * scaleRatio + panChange.y
                                        latestOnViewportChanged(nextZoom, nextPanX, nextPanY)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
            ) {
                when {
                    loadError != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF1A1D24)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = loadError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFCA5A5),
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }

                    safeBmp == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFFF8FAFC)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFF3B82F6),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    else -> {
                        Image(
                            bitmap = safeBmp.asImageBitmap(),
                            contentDescription = "PDF Page ${attachment.currentPage + 1}",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // ALWAYS composed so ink stays visible in Pan/Zoom mode.
                        // Uses identity local transform because parent graphicsLayer applies the exact
                        // TransformOrigin(0f, 0f) + translation + scale matrix to both drawing and touch dispatch.
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                PdfInkOverlayView(ctx).apply {
                                    bindController(pdfInkController)
                                    setPalmSensitivity(palmSensitivity)
                                    setGesturesEnabled(gesturesEnabled)
                                    setScratchOutEnabled(scratchOutEnabled)
                                    setInteractionEnabled(!effectivePanZoom && !toolbarWantsSelect)
                                    setViewportTransform(1f, 0f, 0f)
                                    this.onStrokeCommitted = onPdfStrokeCommitted
                                    this.onUndoTriggered = onPdfStrokeCommitted
                                    this.onRedoTriggered = onPdfStrokeCommitted
                                }
                            },
                            update = { overlay ->
                                overlay.bindController(pdfInkController)
                                overlay.setPalmSensitivity(palmSensitivity)
                                overlay.setGesturesEnabled(gesturesEnabled)
                                overlay.setScratchOutEnabled(scratchOutEnabled)
                                overlay.setInteractionEnabled(!effectivePanZoom && !toolbarWantsSelect)
                                overlay.setViewportTransform(1f, 0f, 0f)
                                overlay.onStrokeCommitted = onPdfStrokeCommitted
                                overlay.onUndoTriggered = onPdfStrokeCommitted
                                overlay.onRedoTriggered = onPdfStrokeCommitted
                                if (lastSyncedPage != attachment.currentPage) {
                                    lastSyncedPage = attachment.currentPage
                                    overlay.refreshFromController()
                                }
                            },
                        )

                        // Selector tool overlay: lets users tap to highlight (#3B82F6 border) and drag
                        // to reposition the PDF card without affecting Draw mode (0-offset ink) or Pan mode.
                        if (toolbarWantsSelect && !isSnipping && !simpleViewEnabled) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(containerW, containerH, cardWpx, cardHpx) {
                                        detectDragGestures(
                                            onDragStart = { isPdfSelected = true },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                isPdfSelected = true
                                                val att = latestAttachment
                                                val safeZ = latestZoom.coerceAtLeast(0.25f)
                                                val maxXf = ((containerW - cardWpx) / containerW).coerceAtLeast(0f)
                                                val maxYf = ((containerH - cardHpx) / containerH).coerceAtLeast(0f)
                                                val nextXf = (att.windowXFraction + (dragAmount.x / safeZ) / containerW).coerceIn(0f, maxXf)
                                                val nextYf = (att.windowYFraction + (dragAmount.y / safeZ) / containerH).coerceIn(0f, maxYf)
                                                latestOnGeometryChanged(
                                                    nextXf,
                                                    nextYf,
                                                    att.windowWidthFraction,
                                                    att.windowHeightFraction,
                                                )
                                            },
                                        )
                                    },
                            )
                        }
                    }
                }

                // Subtle bottom-right resize handle on the PDF card
                if (!simpleViewEnabled && !isSnipping) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .pointerInput(containerW, containerH, pageAspect) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val att = latestAttachment
                                    val deltaWFrac = (dragAmount.x / latestZoom.coerceAtLeast(0.25f)) / containerW
                                    val nextWFrac = (att.windowWidthFraction + deltaWFrac).coerceIn(0.28f, 0.72f)
                                    val nextHFrac = ((containerW * nextWFrac) / pageAspect / containerH).coerceIn(0.2f, 0.85f)
                                    latestOnGeometryChanged(
                                        att.windowXFraction,
                                        att.windowYFraction,
                                        nextWFrac,
                                        nextHFrac,
                                    )
                                }
                            },
                        contentAlignment = Alignment.BottomEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(3.dp)
                                .size(9.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF3B82F6).copy(alpha = 0.72f)),
                        )
                    }
                }

                // Custom Region Snip Overlay (freeform drag rectangle + Snip / Full Page / Cancel pills)
                if (isSnipping && safeBmp != null) {
                    val hasValidSelection = run {
                        val s = snipStart
                        val e = snipEnd
                        s != null && e != null && abs(e.x - s.x) >= 16f && abs(e.y - s.y) >= 16f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(attachment.currentPage, scaledWpx, scaledHpx) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val cx = offset.x.coerceIn(0f, size.width.toFloat().coerceAtLeast(1f))
                                        val cy = offset.y.coerceIn(0f, size.height.toFloat().coerceAtLeast(1f))
                                        snipStart = Offset(cx, cy)
                                        snipEnd = Offset(cx, cy)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val cx = change.position.x.coerceIn(0f, size.width.toFloat().coerceAtLeast(1f))
                                        val cy = change.position.y.coerceIn(0f, size.height.toFloat().coerceAtLeast(1f))
                                        snipEnd = Offset(cx, cy)
                                    },
                                )
                            },
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val dimColor = Color.Black.copy(alpha = 0.45f)
                            val s = snipStart
                            val e = snipEnd
                            if (s == null || e == null) {
                                drawRect(color = dimColor)
                            } else {
                                val left = minOf(s.x, e.x).coerceIn(0f, size.width)
                                val top = minOf(s.y, e.y).coerceIn(0f, size.height)
                                val right = maxOf(s.x, e.x).coerceIn(left, size.width)
                                val bottom = maxOf(s.y, e.y).coerceIn(top, size.height)
                                // Top dim
                                if (top > 0f) {
                                    drawRect(dimColor, Offset.Zero, Size(size.width, top))
                                }
                                // Bottom dim
                                if (bottom < size.height) {
                                    drawRect(dimColor, Offset(0f, bottom), Size(size.width, size.height - bottom))
                                }
                                // Left dim
                                if (left > 0f && bottom > top) {
                                    drawRect(dimColor, Offset(0f, top), Size(left, bottom - top))
                                }
                                // Right dim
                                if (right < size.width && bottom > top) {
                                    drawRect(dimColor, Offset(right, top), Size(size.width - right, bottom - top))
                                }
                                // Crisp #3B82F6 selection border
                                drawRect(
                                    color = Color(0xFF3B82F6),
                                    topLeft = Offset(left, top),
                                    size = Size((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f)),
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                        }

                        // Tiny Snip / Full Page / Cancel pill buttons right beneath selection
                        val selLeft = if (snipStart != null && snipEnd != null) minOf(snipStart!!.x, snipEnd!!.x) else scaledWpx * 0.5f
                        val selBottom = if (snipStart != null && snipEnd != null) maxOf(snipStart!!.y, snipEnd!!.y) else with(density) { 12.dp.toPx() }
                        val pillGapPx = with(density) { 6.dp.toPx() }
                        val pillBarMaxX = (scaledWpx - with(density) { 210.dp.toPx() }).coerceAtLeast(8f)
                        val pillBarMaxY = (scaledHpx - with(density) { 38.dp.toPx() }).coerceAtLeast(8f)
                        val pillX = selLeft.coerceIn(8f, pillBarMaxX)
                        val pillY = (selBottom + pillGapPx).coerceIn(8f, pillBarMaxY)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.offset { IntOffset(pillX.roundToInt(), pillY.roundToInt()) },
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (hasValidSelection) Color(0xFF3B82F6) else Color(0xFF1F2937).copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = if (hasValidSelection) 0.25f else 0.12f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(enabled = hasValidSelection) {
                                        val s = snipStart ?: return@clickable
                                        val e = snipEnd ?: return@clickable
                                        val w = scaledWpx.coerceAtLeast(1f)
                                        val h = scaledHpx.coerceAtLeast(1f)
                                        val lf = (minOf(s.x, e.x) / w).coerceIn(0f, 1f)
                                        val tf = (minOf(s.y, e.y) / h).coerceIn(0f, 1f)
                                        val rf = (maxOf(s.x, e.x) / w).coerceIn(0f, 1f)
                                        val bf = (maxOf(s.y, e.y) / h).coerceIn(0f, 1f)
                                        isSnipping = false
                                        snipStart = null
                                        snipEnd = null
                                        onSnipRegionToBoard(lf, tf, rf, bf)
                                    },
                            ) {
                                Text(
                                    text = "Snip",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasValidSelection) Color.White else Color(0xFF9CA3AF),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF14171D).copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        isSnipping = false
                                        snipStart = null
                                        snipEnd = null
                                        onSnipToBoard()
                                    },
                            ) {
                                Text(
                                    text = "Full Page",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE5E7EB),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF14171D).copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        isSnipping = false
                                        snipStart = null
                                        snipEnd = null
                                    },
                            ) {
                                Text(
                                    text = "Cancel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD1D5DB),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Slim control strip attached cleanly to the top edge of the PDF card (unscaled for crisp readability)
            if (!simpleViewEnabled) {
                val stripGapPx = with(density) { 6.dp.toPx() }
                val stripMinMarginPx = with(density) { 8.dp.toPx() }
                val stripW = stripSize.width.toFloat().coerceAtLeast(1f)
                val stripH = stripSize.height.toFloat().coerceAtLeast(with(density) { 36.dp.toPx() })
                val maxStripX = (containerW - stripW - stripMinMarginPx).coerceAtLeast(stripMinMarginPx)
                val maxStripY = (containerH - stripH - stripMinMarginPx).coerceAtLeast(stripMinMarginPx)
                val stripX = cardScreenX.coerceIn(stripMinMarginPx, maxStripX)
                val stripY = (cardScreenY - stripH - stripGapPx).coerceIn(stripMinMarginPx, maxStripY)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF14171D).copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .onSizeChanged { stripSize = it }
                        .graphicsLayer(
                            transformOrigin = TransformOrigin(0f, 0f),
                            translationX = stripX,
                            translationY = stripY,
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = attachment.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFF3F4F6),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(96.dp),
                        )

                        // Page Stepper: < 1/N >
                        IconButton(
                            onClick = { onPageChanged(attachment.currentPage - 1, totalPages) },
                            enabled = attachment.currentPage > 0,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous PDF Page",
                                tint = if (attachment.currentPage > 0) Color(0xFFF3F4F6) else Color(0xFF4B5563),
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        AnimatedContent(
                            targetState = "${attachment.currentPage + 1}/${totalPages.coerceAtLeast(1)}",
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "pdfPageText",
                        ) { txt ->
                            Text(
                                text = txt,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD1D5DB),
                            )
                        }
                        IconButton(
                            onClick = { onPageChanged(attachment.currentPage + 1, totalPages) },
                            enabled = attachment.currentPage < totalPages - 1,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next PDF Page",
                                tint = if (attachment.currentPage < totalPages - 1) Color(0xFFF3F4F6) else Color(0xFF4B5563),
                                modifier = Modifier.size(17.dp),
                            )
                        }

                        // Dark Ink quick preset for white PDF paper
                        val darkInkSelected = activeToolbarState.selectedColorArgb == 0xFF0F172AL
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                                .border(
                                    width = if (darkInkSelected) 2.dp else 1.dp,
                                    color = if (darkInkSelected) Color(0xFF3B82F6) else Color.White.copy(alpha = 0.45f),
                                    shape = CircleShape,
                                )
                                .clickable(onClick = onSelectDarkInkForPdf),
                        )

                        // Draw vs Pan toggle pill
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = if (!effectivePanZoom) {
                                Color(0xFF2563EB).copy(alpha = 0.24f)
                            } else {
                                Color(0xFF262A33)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (!effectivePanZoom) {
                                    Color(0xFF3B82F6).copy(alpha = 0.65f)
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable {
                                    interactionMode = if (interactionMode == PdfInteractionMode.ANNOTATE) {
                                        PdfInteractionMode.PAN_ZOOM
                                    } else {
                                        PdfInteractionMode.ANNOTATE
                                    }
                                },
                        ) {
                            Text(
                                text = if (!effectivePanZoom) "Draw" else "Pan",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF3F4F6),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }

                        // Snip button (toggles freeform region snip mode over the PDF page)
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = if (isSnipping) Color(0xFF3B82F6).copy(alpha = 0.30f) else Color(0xFF262A33),
                            border = BorderStroke(
                                1.dp,
                                if (isSnipping) Color(0xFF3B82F6) else Color.White.copy(alpha = 0.1f),
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable {
                                    isSnipping = !isSnipping
                                    snipStart = null
                                    snipEnd = null
                                },
                        ) {
                            Text(
                                text = "Snip",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSnipping) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSnipping) Color(0xFF93C5FD) else Color(0xFFF3F4F6),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }

                        // Zoom Reset when zoomed
                        if (safeZoom < 0.96f || safeZoom > 1.05f) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = Color(0xFF262A33),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { onViewportChanged(1f, 0f, 0f) },
                            ) {
                                Text(
                                    text = "${(safeZoom * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE5E7EB),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                        }

                        // Minimize
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onToggleMinimized(true) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .height(2.dp)
                                        .background(Color(0xFF9CA3AF)),
                                )
                            }
                        }

                        // Detach / Close PDF
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(22.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Detach PDF",
                                tint = Color(0xFF9CA3AF),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Matches the renderer's hard cap so the UI never requests a wider bitmap than it can use. */
private const val MAX_PDF_RENDER_WIDTH_PX = 1080
private const val DEFAULT_PDF_ASPECT = 0.707f
