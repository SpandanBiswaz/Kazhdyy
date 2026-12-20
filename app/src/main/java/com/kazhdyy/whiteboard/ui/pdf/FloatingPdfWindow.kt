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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.kazhdyy.whiteboard.canvas.BoardPaneController
import com.kazhdyy.whiteboard.canvas.BoardTool
import com.kazhdyy.whiteboard.canvas.PalmEraseSensitivity
import com.kazhdyy.whiteboard.canvas.PaneToolState
import com.kazhdyy.whiteboard.model.PdfAttachment
import com.kazhdyy.whiteboard.pdf.LazyPdfPageRenderer
import com.kazhdyy.whiteboard.pdf.PdfInkOverlayView
import kotlin.math.roundToInt

private enum class PdfInteractionMode {
    ANNOTATE,
    PAN_ZOOM,
}

/**
 * Renders the active PDF as a pinned/attached full-board layer sharing the exact same
 * zoom/pan transform matrix as the whiteboard canvas, with a slim docked control strip.
 * Keeps single-page lazy caching via [LazyPdfPageRenderer] so peak RAM stays well under 100 MB.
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
    onPdfStrokeCommitted: () -> Unit,
    onSelectDarkInkForPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val renderer = remember(context) { LazyPdfPageRenderer(context.applicationContext) }
    val cleanupScope = rememberCoroutineScope()

    var totalPages by remember(attachment.sourceUriOrPath) { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var interactionMode by remember { mutableStateOf(PdfInteractionMode.ANNOTATE) }

    val toolbarWantsPanZoom = activeToolbarState.selectedTool == BoardTool.PAN ||
        activeToolbarState.selectedTool == BoardTool.SELECT ||
        activeToolbarState.selectedTool == BoardTool.LASSO
    val effectivePanZoom = interactionMode == PdfInteractionMode.PAN_ZOOM || toolbarWantsPanZoom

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
        runCatching { renderer.open(attachment.sourceUriOrPath) }
            .onSuccess { count -> totalPages = count }
            .onFailure { err -> loadError = err.message ?: "Unable to open PDF" }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val renderWidthPx = (containerW * zoomScale.coerceAtLeast(1f))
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

        // Attached Full-Board PDF Layer (shares exact zoom/pan transform with whiteboard)
        AnimatedVisibility(
            visible = !attachment.isMinimized,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E1116).copy(alpha = 0.92f))
                    .clipToBounds()
                    .pointerInput(attachment.sourceUriOrPath, attachment.currentPage, effectivePanZoom, zoomScale, panOffsetX, panOffsetY) {
                        var currentZoom = zoomScale
                        var currentPanX = panOffsetX
                        var currentPanY = panOffsetY
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                // In Pan/Zoom mode handle 1-finger pan + 2-finger pinch.
                                // In Draw mode handle ONLY 2+ finger pinch/pan so 1-finger writing passes through untouched.
                                if (effectivePanZoom || pressedCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f || panChange.x != 0f || panChange.y != 0f) {
                                        val nextZoom = (currentZoom * zoomChange).coerceIn(0.6f, 5.0f)
                                        currentZoom = nextZoom
                                        currentPanX += panChange.x
                                        currentPanY += panChange.y
                                        onViewportChanged(currentZoom, currentPanX, currentPanY)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    loadError != null -> {
                        Text(
                            text = loadError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(16.dp),
                        )
                    }

                    pageBitmap == null -> {
                        CircularProgressIndicator(
                            color = Color(0xFF3B82F6),
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    else -> {
                        val rawBmp = pageBitmap
                        val bmp = rawBmp?.takeUnless { it.isRecycled }
                        if (bmp == null) {
                            if (rawBmp != null) {
                                LaunchedEffect(rawBmp) { pageBitmap = null }
                            }
                            CircularProgressIndicator(
                                color = Color(0xFF3B82F6),
                                modifier = Modifier.size(28.dp),
                            )
                        } else {
                            val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat())
                                .coerceIn(0.4f, 2.2f)

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 56.dp, bottom = 76.dp, start = 12.dp, end = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val maxW = maxWidth
                                val maxH = maxHeight
                                if (maxW > 4.dp && maxH > 4.dp) {
                                    val fitW = if (maxW / maxH > aspect) maxH * aspect else maxW
                                    val fitH = (fitW / aspect).coerceAtLeast(4.dp)

                                    var lastSyncedPage by remember { mutableIntStateOf(-1) }

                                    // Single unified transform container for both PDF page bitmap and ink overlay
                                    Box(
                                        modifier = Modifier
                                            .size(width = fitW, height = fitH)
                                            .graphicsLayer(
                                                scaleX = zoomScale,
                                                scaleY = zoomScale,
                                                translationX = panOffsetX,
                                                translationY = panOffsetY,
                                            ),
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "PDF Page ${attachment.currentPage + 1}",
                                            contentScale = ContentScale.FillBounds,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(4.dp)),
                                        )

                                        // ALWAYS composed so ink stays visible in Pan/Zoom mode.
                                        // Uses identity local transform because parent graphicsLayer already
                                        // applies zoomScale/panOffsetX/panOffsetY to both rendering & touch dispatch.
                                        AndroidView(
                                            modifier = Modifier.fillMaxSize(),
                                            factory = { ctx ->
                                                PdfInkOverlayView(ctx).apply {
                                                    bindController(pdfInkController)
                                                    setPalmSensitivity(palmSensitivity)
                                                    setGesturesEnabled(gesturesEnabled)
                                                    setScratchOutEnabled(scratchOutEnabled)
                                                    setInteractionEnabled(!effectivePanZoom)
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
                                                overlay.setInteractionEnabled(!effectivePanZoom)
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
                                    }
                                }
                            }
                        }
                    }
                }

                // Slim Docked Control Strip in Top HUD (no floating borders/drag chrome blocking canvas)
                if (!simpleViewEnabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF14171D).copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp, start = 12.dp, end = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = attachment.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFF3F4F6),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(120.dp),
                            )

                            // Page Stepper: < 1/N >
                            IconButton(
                                onClick = { onPageChanged(attachment.currentPage - 1, totalPages) },
                                enabled = attachment.currentPage > 0,
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous PDF Page",
                                    tint = if (attachment.currentPage > 0) Color(0xFFF3F4F6) else Color(0xFF4B5563),
                                    modifier = Modifier.size(18.dp),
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
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next PDF Page",
                                    tint = if (attachment.currentPage < totalPages - 1) Color(0xFFF3F4F6) else Color(0xFF4B5563),
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            // Dark Ink quick preset for white PDF paper
                            val darkInkSelected = activeToolbarState.selectedColorArgb == 0xFF0F172AL
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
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
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }

                            // Snip button
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = Color(0xFF262A33),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(onClick = onSnipToBoard),
                            ) {
                                Text(
                                    text = "Snip",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFF3F4F6),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }

                            // Zoom Reset when zoomed
                            if (zoomScale < 0.96f || zoomScale > 1.05f) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = Color(0xFF262A33),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { onViewportChanged(1f, 0f, 0f) },
                                ) {
                                    Text(
                                        text = "${(zoomScale * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFE5E7EB),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            // Minimize
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .size(24.dp)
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
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Detach PDF",
                                    tint = Color(0xFF9CA3AF),
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Matches the renderer's hard cap so the UI never requests a wider bitmap than it can use. */
private const val MAX_PDF_RENDER_WIDTH_PX = 1080
