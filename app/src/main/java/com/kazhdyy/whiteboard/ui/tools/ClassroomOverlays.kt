package com.kazhdyy.whiteboard.ui.tools

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kazhdyy.whiteboard.R
import com.kazhdyy.whiteboard.canvas.MathExpressionEvaluator
import com.kazhdyy.whiteboard.model.BoardImageSnip
import com.kazhdyy.whiteboard.model.BoardTextItem
import com.kazhdyy.whiteboard.model.StudyTapeItem
import com.kazhdyy.whiteboard.ui.icons.KazhdyyIcons
import com.kazhdyy.whiteboard.ui.theme.KazhdyyTokens
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt

@Composable
fun PageItemsOverlayLayer(
    textItems: List<BoardTextItem>,
    studyTapes: List<StudyTapeItem>,
    imageSnips: List<BoardImageSnip>,
    simpleViewEnabled: Boolean,
    selectModeActive: Boolean = false,
    selectedTextIds: Set<String> = emptySet(),
    zoomScale: Float = 1f,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    onSelectText: (id: String) -> Unit = {},
    onMoveText: (id: String, xf: Float, yf: Float) -> Unit,
    onEditText: (id: String, newText: String) -> Unit = { _, _ -> },
    onDeleteText: (id: String) -> Unit,
    onMoveTape: (id: String, xf: Float, yf: Float) -> Unit,
    onToggleTapeReveal: (id: String) -> Unit,
    onDeleteTape: (id: String) -> Unit,
    onMoveSnip: (id: String, xf: Float, yf: Float, wf: Float) -> Unit,
    onDeleteSnip: (id: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (textItems.isEmpty() && studyTapes.isEmpty() && imageSnips.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // 1. PDF Image Snips pinned onto board (unified world coordinate transform + locked aspect ratio)
        val safeZoomSnip = zoomScale.coerceIn(0.25f, 5.0f)
        for (snip in imageSnips) {
            val bmp = remember(snip.imagePath) {
                if (File(snip.imagePath).exists()) BitmapFactory.decodeFile(snip.imagePath) else null
            }
            if (bmp != null) {
                var xf by remember(snip.id, snip.xFraction) { mutableFloatStateOf(snip.xFraction) }
                var yf by remember(snip.id, snip.yFraction) { mutableFloatStateOf(snip.yFraction) }
                var wf by remember(snip.id, snip.widthFraction) { mutableFloatStateOf(snip.widthFraction) }
                // Transient GPU-only transform during 1-finger drag or 2-finger pinch-resize
                // so the ViewModel is only updated once on gesture release (zero lag).
                var transientScale by remember(snip.id) { mutableFloatStateOf(1f) }
                var transientDx by remember(snip.id) { mutableFloatStateOf(0f) }
                var transientDy by remember(snip.id) { mutableFloatStateOf(0f) }

                val aspect = if (snip.aspectRatio > 0.05f && snip.aspectRatio < 20f) {
                    snip.aspectRatio
                } else {
                    bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                }
                val worldWPx = (containerW * wf).coerceAtLeast(80f * density.density)
                val worldHPx = worldWPx / aspect
                val scaledWPx = worldWPx * safeZoomSnip
                val scaledHPx = worldHPx * safeZoomSnip
                val screenX = (containerW * xf) * safeZoomSnip + panOffsetX
                val screenY = (containerH * yf) * safeZoomSnip + panOffsetY

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    border = BorderStroke(
                        1.dp,
                        if (simpleViewEnabled) Color.Transparent else KazhdyyTokens.BorderStrong,
                    ),
                    modifier = Modifier
                        .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                        .offset {
                            IntOffset(screenX.roundToInt(), screenY.roundToInt())
                        }
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0f)
                            translationX = transientDx
                            translationY = transientDy
                            scaleX = transientScale
                            scaleY = transientScale
                        }
                        .requiredSize(
                            width = with(density) { scaledWPx.toDp() },
                            height = with(density) { scaledHPx.toDp() },
                        )
                        .pointerInput(snip.id, containerW, containerH, safeZoomSnip) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                var curScale = 1f
                                var curDx = 0f
                                var curDy = 0f
                                var didTransform = false
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 1) {
                                        val zoomChange = if (pressedCount >= 2) event.calculateZoom() else 1f
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || panChange.x != 0f || panChange.y != 0f) {
                                            didTransform = true
                                            val minScale = (0.10f / wf.coerceAtLeast(0.01f)).coerceAtLeast(0.25f)
                                            val maxScale = (0.85f / wf.coerceAtLeast(0.01f)).coerceAtMost(4.0f)
                                            val nextScale = (curScale * zoomChange).coerceIn(minScale, maxScale)
                                            val scaleRatio = nextScale / curScale
                                            if (pressedCount >= 2 && zoomChange != 1f) {
                                                val centroid = event.calculateCentroid(useCurrent = true)
                                                curDx = centroid.x - (centroid.x - curDx) * scaleRatio + panChange.x
                                                curDy = centroid.y - (centroid.y - curDy) * scaleRatio + panChange.y
                                            } else {
                                                curDx += panChange.x
                                                curDy += panChange.y
                                            }
                                            curScale = nextScale
                                            transientScale = curScale
                                            transientDx = curDx
                                            transientDy = curDy
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })

                                if (didTransform) {
                                    val finalWf = (wf * curScale).coerceIn(0.10f, 0.85f)
                                    val finalXf = (xf + curDx / (containerW * safeZoomSnip)).coerceIn(-0.4f, 1.2f)
                                    val finalYf = (yf + curDy / (containerH * safeZoomSnip)).coerceIn(-0.4f, 1.2f)
                                    xf = finalXf
                                    yf = finalYf
                                    wf = finalWf
                                    transientScale = 1f
                                    transientDx = 0f
                                    transientDy = 0f
                                    onMoveSnip(snip.id, finalXf, finalYf, finalWf)
                                }
                            }
                        },
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF Snip",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (!simpleViewEnabled) {
                            IconButton(
                                onClick = { onDeleteSnip(snip.id) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(KazhdyyTokens.BgCanvas.copy(alpha = 0.78f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove Snip",
                                    tint = KazhdyyTokens.TextPrimary,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(24.dp)
                                    .pointerInput(snip.id, containerW, safeZoomSnip) {
                                        detectDragGestures(
                                            onDrag = { change, drag ->
                                                change.consume()
                                                wf = (wf + drag.x / (containerW * safeZoomSnip)).coerceIn(0.10f, 0.75f)
                                            },
                                            onDragEnd = { onMoveSnip(snip.id, xf, yf, wf) },
                                        )
                                    },
                                contentAlignment = Alignment.BottomEnd,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(KazhdyyTokens.AccentCobalt),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Clean Frameless Text & Formula Items (no background, no border, no X button!)
        //    Select or Lasso them to highlight, move, edit, recolor, duplicate, or delete.
        var editingItem by remember { mutableStateOf<BoardTextItem?>(null) }
        for (item in textItems) {
            var xf by remember(item.id, item.xFraction) { mutableFloatStateOf(item.xFraction) }
            var yf by remember(item.id, item.yFraction) { mutableFloatStateOf(item.yFraction) }
            val isSelected = !simpleViewEnabled && item.id in selectedTextIds
            val screenX = (containerW * xf) * zoomScale + panOffsetX
            val screenY = (containerH * yf) * zoomScale + panOffsetY
            val interactive = !simpleViewEnabled && (selectModeActive || isSelected)

            val baseModifier = Modifier
                .offset { IntOffset(screenX.roundToInt(), screenY.roundToInt()) }
                .then(
                    if (isSelected) {
                        Modifier
                            .border(
                                width = 1.dp,
                                color = KazhdyyTokens.AccentCobaltSoft.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(6.dp),
                            )
                            .background(
                                color = KazhdyyTokens.AccentCobalt.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (interactive) {
                        Modifier
                            .clickable {
                                if (isSelected) {
                                    editingItem = item
                                } else {
                                    onSelectText(item.id)
                                }
                            }
                            .pointerInput(item.id, containerW, containerH, zoomScale) {
                                detectDragGestures(
                                    onDrag = { change, drag ->
                                        change.consume()
                                        val safeZoom = zoomScale.coerceAtLeast(0.25f)
                                        xf = (xf + drag.x / (containerW * safeZoom)).coerceIn(0.01f, 0.94f)
                                        yf = (yf + drag.y / (containerH * safeZoom)).coerceIn(0.02f, 0.94f)
                                    },
                                    onDragEnd = { onMoveText(item.id, xf, yf) },
                                )
                            }
                    } else {
                        Modifier
                    }
                )

            Text(
                text = item.text,
                color = Color(item.colorArgb),
                fontSize = (item.fontSizeSp * zoomScale.coerceIn(0.25f, 5.0f)).sp,
                fontWeight = FontWeight.Medium,
                modifier = baseModifier,
            )
        }

        editingItem?.let { target ->
            var draft by remember(target.id) { mutableStateOf(target.text) }
            AlertDialog(
                onDismissRequest = { editingItem = null },
                containerColor = Color(0xFF0D0F14),
                titleContentColor = KazhdyyTokens.TextPrimary,
                title = { Text("Edit Text") },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        minLines = 1,
                        maxLines = 5,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KazhdyyTokens.AccentCobalt,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = KazhdyyTokens.TextPrimary,
                            unfocusedTextColor = KazhdyyTokens.TextPrimary,
                            focusedContainerColor = Color(0xFF07080B),
                            unfocusedContainerColor = Color(0xFF07080B),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            editingItem = null
                            onEditText(target.id, draft)
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KazhdyyTokens.AccentCobalt,
                            contentColor = Color.White,
                        ),
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { editingItem = null }) {
                        Text("Cancel", color = KazhdyyTokens.TextSecondary)
                    }
                },
            )
        }

        // 3. Study Tape / Reveal Masks
        for (tape in studyTapes) {
            var xf by remember(tape.id) { mutableFloatStateOf(tape.xFraction) }
            var yf by remember(tape.id) { mutableFloatStateOf(tape.yFraction) }
            val wPx = (containerW * tape.widthFraction).coerceAtLeast(120f * density.density)
            val hPx = (containerH * tape.heightFraction).coerceAtLeast(40f * density.density)

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (tape.isRevealed) Color(0xFF3B82F6).copy(alpha = 0.14f) else Color(0xFF232836),
                border = BorderStroke(
                    1.dp,
                    if (tape.isRevealed) Color(0xFF60A5FA).copy(alpha = 0.45f) else KazhdyyTokens.BorderStrong,
                ),
                modifier = Modifier
                    .offset {
                        IntOffset((containerW * xf).roundToInt(), (containerH * yf).roundToInt())
                    }
                    .size(
                        width = with(density) { wPx.toDp() },
                        height = with(density) { hPx.toDp() },
                    )
                    .pointerInput(tape.id, containerW, containerH) {
                        detectDragGestures(
                            onDrag = { change, drag ->
                                change.consume()
                                xf = (xf + drag.x / containerW).coerceIn(0f, 0.9f)
                                yf = (yf + drag.y / containerH).coerceIn(0f, 0.9f)
                            },
                            onDragEnd = { onMoveTape(tape.id, xf, yf) },
                        )
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (tape.isRevealed) "Revealed" else "Study Tape",
                        style = MaterialTheme.typography.labelSmall,
                        color = KazhdyyTokens.TextSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onToggleTapeReveal(tape.id) },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = if (tape.isRevealed) KazhdyyIcons.FocusEyeOff else KazhdyyIcons.FocusEye,
                                contentDescription = "Toggle Reveal",
                                tint = KazhdyyTokens.TextPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        if (!simpleViewEnabled) {
                            IconButton(
                                onClick = { onDeleteTape(tape.id) },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove Tape",
                                    tint = KazhdyyTokens.TextSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingMiniCalculator(
    visible: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier,
    ) {
        var expr by remember { mutableStateOf("") }
        var result by remember { mutableStateOf("0") }
        var offsetX by remember { mutableFloatStateOf(24f) }
        var offsetY by remember { mutableFloatStateOf(90f) }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = KazhdyyTokens.BgElevated.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
            shadowElevation = 14.dp,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .width(236.dp),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                offsetX += drag.x
                                offsetY += drag.y
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = KazhdyyIcons.Calculator,
                            contentDescription = null,
                            tint = KazhdyyTokens.AccentCobaltSoft,
                            modifier = Modifier.size(15.dp),
                        )
                        Text("Calculator", style = MaterialTheme.typography.labelMedium, color = KazhdyyTokens.TextPrimary)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(22.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = KazhdyyTokens.TextSecondary, modifier = Modifier.size(14.dp))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = KazhdyyTokens.BgCanvas,
                    border = BorderStroke(1.dp, KazhdyyTokens.BorderHairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = expr.ifEmpty { " " },
                            style = MaterialTheme.typography.labelSmall,
                            color = KazhdyyTokens.TextSecondary,
                            maxLines = 1,
                        )
                        Text(
                            text = result,
                            style = MaterialTheme.typography.titleLarge,
                            color = KazhdyyTokens.TextPrimary,
                            maxLines = 1,
                        )
                    }
                }

                val rows = listOf(
                    listOf("C", "(", ")", "/"),
                    listOf("7", "8", "9", "*"),
                    listOf("4", "5", "6", "-"),
                    listOf("1", "2", "3", "+"),
                    listOf("0", ".", "←", "="),
                )
                for (row in rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        for (key in row) {
                            val isEq = key == "="
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (isEq) KazhdyyTokens.ActionLightBg else KazhdyyTokens.BgSubtle,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable {
                                        when (key) {
                                            "C" -> {
                                                expr = ""
                                                result = "0"
                                            }
                                            "←" -> {
                                                if (expr.isNotEmpty()) expr = expr.dropLast(1)
                                            }
                                            "=" -> {
                                                val v = MathExpressionEvaluator.evaluate(expr, 0.0)
                                                result = if (v == null) {
                                                    "Err"
                                                } else if (v % 1.0 == 0.0) {
                                                    v.toLong().toString()
                                                } else {
                                                    "%.4f".format(v).trimEnd('0').trimEnd('.')
                                                }
                                            }
                                            else -> expr += key
                                        }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isEq) KazhdyyTokens.ActionLightFg else KazhdyyTokens.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingCountdownTimer(
    visible: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier,
    ) {
        var totalSeconds by remember { mutableIntStateOf(300) }
        var remainingSeconds by remember { mutableIntStateOf(300) }
        var running by remember { mutableStateOf(false) }
        var offsetX by remember { mutableFloatStateOf(280f) }
        var offsetY by remember { mutableFloatStateOf(90f) }

        LaunchedEffect(running) {
            while (running && remainingSeconds > 0) {
                delay(1_000L)
                remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
                if (remainingSeconds == 0) running = false
            }
        }

        val mm = remainingSeconds / 60
        val ss = remainingSeconds % 60
        val formatted = "%02d:%02d".format(mm, ss)

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = KazhdyyTokens.BgElevated.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
            shadowElevation = 14.dp,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .width(220.dp),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                offsetX += drag.x
                                offsetY += drag.y
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = KazhdyyIcons.Timer,
                            contentDescription = null,
                            tint = KazhdyyTokens.AccentCobaltSoft,
                            modifier = Modifier.size(15.dp),
                        )
                        Text("Timer", style = MaterialTheme.typography.labelMedium, color = KazhdyyTokens.TextPrimary)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(22.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = KazhdyyTokens.TextSecondary, modifier = Modifier.size(14.dp))
                    }
                }

                Text(
                    text = formatted,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (remainingSeconds == 0) KazhdyyTokens.Danger else KazhdyyTokens.TextPrimary,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    for (mins in listOf(1, 5, 10, 15)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = KazhdyyTokens.BgSubtle,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    running = false
                                    totalSeconds = mins * 60
                                    remainingSeconds = totalSeconds
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 5.dp)) {
                                Text("${mins}m", style = MaterialTheme.typography.labelSmall, color = KazhdyyTokens.TextSecondary)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = KazhdyyTokens.ActionLightBg,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (remainingSeconds == 0) remainingSeconds = totalSeconds
                                running = !running
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(
                                text = if (running) "Pause" else "Start",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = KazhdyyTokens.ActionLightFg,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = KazhdyyTokens.BgSubtle,
                        border = BorderStroke(1.dp, KazhdyyTokens.BorderHairline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                running = false
                                remainingSeconds = totalSeconds
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("Reset", style = MaterialTheme.typography.labelMedium, color = KazhdyyTokens.TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

private val SELECTION_RECOLOR_SWATCHES = listOf(
    0xFFF8FAFC,
    0xFF111827,
    0xFFEF4444,
    0xFFFACC15,
    0xFF22C55E,
    0xFF38BDF8,
)

@Composable
fun LassoSelectionActionPill(
    visible: Boolean,
    isRecognizingText: Boolean = false,
    onRecolor: (Long) -> Unit,
    onConvertToText: () -> Unit = {},
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = Color(0xFF0A0B0E),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (swatch in SELECTION_RECOLOR_SWATCHES) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(swatch))
                            .border(0.75.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .clickable { onRecolor(swatch) },
                    )
                }
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(16.dp)
                        .background(Color.White.copy(alpha = 0.18f)),
                )
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color(0xFF151922),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(enabled = !isRecognizingText, onClick = onConvertToText),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_text_recognition),
                            contentDescription = "Convert to Text",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isRecognizingText) "..." else "Text",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = KazhdyyIcons.DuplicateIcon,
                        contentDescription = "Duplicate Selection",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete Selection",
                        tint = KazhdyyTokens.Danger,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color(0xFF3B82F6),
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onDone),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Done Selecting",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
