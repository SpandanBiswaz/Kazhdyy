package com.kazhdyy.whiteboard.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kazhdyy.whiteboard.canvas.SnapEdge
import com.kazhdyy.whiteboard.model.StrokePoint
import com.kazhdyy.whiteboard.ui.theme.KazhdyyTokens
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ActiveGeometryTool {
    RULER,
    PROTRACTOR,
    COMPASS,
    SET_SQUARE_45,
    SET_SQUARE_30_60,
}

@Composable
fun GeometryInstrumentsLayer(
    activeTools: Set<ActiveGeometryTool>,
    onSnapEdgesUpdated: (List<SnapEdge>) -> Unit,
    onDrawCompassCircle: (List<StrokePoint>) -> Unit,
    onSwitchSetSquare: (ActiveGeometryTool) -> Unit,
    onCloseTool: (ActiveGeometryTool) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (activeTools.isEmpty()) {
        LaunchedEffect(Unit) { onSnapEdgesUpdated(emptyList()) }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val parentW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val parentH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        var rulerEdge by remember { mutableStateOf<SnapEdge?>(null) }
        var setSquareEdges by remember { mutableStateOf<List<SnapEdge>>(emptyList()) }

        LaunchedEffect(activeTools, rulerEdge, setSquareEdges) {
            val all = mutableListOf<SnapEdge>()
            if (ActiveGeometryTool.RULER in activeTools) {
                rulerEdge?.let { all.add(it) }
            }
            if (ActiveGeometryTool.SET_SQUARE_45 in activeTools ||
                ActiveGeometryTool.SET_SQUARE_30_60 in activeTools
            ) {
                all.addAll(setSquareEdges)
            }
            onSnapEdgesUpdated(all)
        }

        if (ActiveGeometryTool.RULER in activeTools) {
            RulerOverlay(
                parentW = parentW,
                parentH = parentH,
                density = density.density,
                onEdgeChanged = { rulerEdge = it },
                onClose = { onCloseTool(ActiveGeometryTool.RULER) },
            )
        }

        if (ActiveGeometryTool.PROTRACTOR in activeTools) {
            ProtractorOverlay(
                parentW = parentW,
                parentH = parentH,
                density = density.density,
                onClose = { onCloseTool(ActiveGeometryTool.PROTRACTOR) },
            )
        }

        if (ActiveGeometryTool.SET_SQUARE_45 in activeTools ||
            ActiveGeometryTool.SET_SQUARE_30_60 in activeTools
        ) {
            val is45 = ActiveGeometryTool.SET_SQUARE_45 in activeTools
            SetSquareOverlay(
                is45Degree = is45,
                parentW = parentW,
                parentH = parentH,
                density = density.density,
                onEdgesChanged = { setSquareEdges = it },
                onToggleType = {
                    onSwitchSetSquare(
                        if (is45) ActiveGeometryTool.SET_SQUARE_30_60 else ActiveGeometryTool.SET_SQUARE_45
                    )
                },
                onClose = {
                    onCloseTool(if (is45) ActiveGeometryTool.SET_SQUARE_45 else ActiveGeometryTool.SET_SQUARE_30_60)
                },
            )
        }

        if (ActiveGeometryTool.COMPASS in activeTools) {
            CompassOverlay(
                parentW = parentW,
                parentH = parentH,
                density = density.density,
                onDrawArcOrCircle = onDrawCompassCircle,
                onClose = { onCloseTool(ActiveGeometryTool.COMPASS) },
            )
        }
    }
}

@Composable
private fun RulerOverlay(
    parentW: Float,
    parentH: Float,
    density: Float,
    onEdgeChanged: (SnapEdge) -> Unit,
    onClose: () -> Unit,
) {
    val rulerW = 420f * density
    val rulerH = 68f * density
    var centerX by remember { mutableFloatStateOf(parentW * 0.5f) }
    var centerY by remember { mutableFloatStateOf(parentH * 0.45f) }
    var angleDeg by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(centerX, centerY, angleDeg) {
        val rad = Math.toRadians(angleDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val halfW = rulerW * 0.5f
        val halfH = rulerH * 0.5f
        // Top straight-edge coordinates in parent canvas space
        val topCx = centerX + sinA * halfH
        val topCy = centerY - cosA * halfH
        onEdgeChanged(
            SnapEdge(
                x1 = topCx - cosA * halfW,
                y1 = topCy - sinA * halfW,
                x2 = topCx + cosA * halfW,
                y2 = topCy + sinA * halfW,
            )
        )
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset((centerX - rulerW * 0.5f).roundToInt(), (centerY - rulerH * 0.5f).roundToInt())
            }
            .size(420.dp, 68.dp)
            .graphicsLayer(rotationZ = angleDeg)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, _, rotation ->
                    centerX = (centerX + pan.x).coerceIn(40f, parentW - 40f)
                    centerY = (centerY + pan.y).coerceIn(40f, parentH - 40f)
                    angleDeg = (angleDeg + rotation) % 360f
                }
            },
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFF1A1F28).copy(alpha = 0.84f),
            border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tickStepPx = 10.dp.toPx()
                    var x = tickStepPx
                    var idx = 1
                    while (x < size.width - tickStepPx) {
                        val isCm = idx % 5 == 0
                        val tickLen = if (isCm) 16.dp.toPx() else 8.dp.toPx()
                        drawLine(
                            color = Color.White.copy(alpha = if (isCm) 0.78f else 0.4f),
                            start = Offset(x, 0f),
                            end = Offset(x, tickLen),
                            strokeWidth = if (isCm) 1.5.dp.toPx() else 1.dp.toPx(),
                        )
                        x += tickStepPx
                        idx++
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val normAngle = ((angleDeg % 360f) + 360f) % 360f
                    Text(
                        text = "${normAngle.roundToInt()}°",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF93C5FD),
                    )
                    // Rotation knob
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = KazhdyyTokens.BgSubtle,
                        border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
                        modifier = Modifier.pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                angleDeg = (angleDeg + dragAmount.y * 0.45f) % 360f
                            }
                        },
                    ) {
                        Text(
                            text = "Rotate",
                            style = MaterialTheme.typography.labelSmall,
                            color = KazhdyyTokens.TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(22.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Ruler",
                            tint = KazhdyyTokens.TextSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtractorOverlay(
    parentW: Float,
    parentH: Float,
    density: Float,
    onClose: () -> Unit,
) {
    var is360 by remember { mutableStateOf(false) }
    val sizeDp = 240.dp
    val sizePx = 240f * density
    var centerX by remember { mutableFloatStateOf(parentW * 0.5f) }
    var centerY by remember { mutableFloatStateOf(parentH * 0.5f) }
    var angleDeg by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .offset {
                IntOffset((centerX - sizePx * 0.5f).roundToInt(), (centerY - sizePx * 0.5f).roundToInt())
            }
            .size(sizeDp)
            .graphicsLayer(rotationZ = angleDeg)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, _, rotation ->
                    centerX = (centerX + pan.x).coerceIn(40f, parentW - 40f)
                    centerY = (centerY + pan.y).coerceIn(40f, parentH - 40f)
                    angleDeg = (angleDeg + rotation) % 360f
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.46f
            val cx = size.width * 0.5f
            val cy = if (is360) size.height * 0.5f else size.height * 0.72f

            if (is360) {
                drawCircle(
                    color = Color(0xFF1A1F28).copy(alpha = 0.74f),
                    radius = r,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color(0xFF60A5FA).copy(alpha = 0.65f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            } else {
                drawArc(
                    color = Color(0xFF1A1F28).copy(alpha = 0.74f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - r, cy - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                )
                drawArc(
                    color = Color(0xFF60A5FA).copy(alpha = 0.65f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - r, cy - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }

            val maxDeg = if (is360) 360 else 180
            for (deg in 0..maxDeg step 5) {
                val rad = Math.toRadians(-deg.toDouble())
                val major = deg % 30 == 0
                val med = deg % 10 == 0
                val inner = r - when {
                    major -> 16.dp.toPx()
                    med -> 11.dp.toPx()
                    else -> 6.dp.toPx()
                }
                drawLine(
                    color = Color.White.copy(alpha = if (major) 0.85f else 0.45f),
                    start = Offset(cx + (inner * cos(rad)).toFloat(), cy + (inner * sin(rad)).toFloat()),
                    end = Offset(cx + (r * cos(rad)).toFloat(), cy + (r * sin(rad)).toFloat()),
                    strokeWidth = if (major) 1.5.dp.toPx() else 1.dp.toPx(),
                )
            }
            drawCircle(color = Color(0xFF60A5FA), radius = 3.dp.toPx(), center = Offset(cx, cy))
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = KazhdyyTokens.BgElevated,
                border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { is360 = !is360 },
            ) {
                Text(
                    text = if (is360) "360°" else "180°",
                    style = MaterialTheme.typography.labelSmall,
                    color = KazhdyyTokens.TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = KazhdyyTokens.BgElevated,
                border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
                modifier = Modifier.pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        angleDeg = (angleDeg + drag.x * 0.45f) % 360f
                    }
                },
            ) {
                Text(
                    text = "${((angleDeg % 360f + 360f) % 360f).roundToInt()}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF93C5FD),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Surface(
                shape = CircleShape,
                color = KazhdyyTokens.BgElevated,
                border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Protractor",
                        tint = KazhdyyTokens.TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SetSquareOverlay(
    is45Degree: Boolean,
    parentW: Float,
    parentH: Float,
    density: Float,
    onEdgesChanged: (List<SnapEdge>) -> Unit,
    onToggleType: () -> Unit,
    onClose: () -> Unit,
) {
    val wDp = if (is45Degree) 220.dp else 185.dp
    val hDp = if (is45Degree) 220.dp else 280.dp
    val boxW = (if (is45Degree) 220f else 185f) * density
    val boxH = (if (is45Degree) 220f else 280f) * density

    var centerX by remember { mutableFloatStateOf(parentW * 0.5f) }
    var centerY by remember { mutableFloatStateOf(parentH * 0.5f) }
    var angleDeg by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(centerX, centerY, angleDeg, is45Degree) {
        val rad = Math.toRadians(angleDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        fun toParent(lx: Float, ly: Float): Offset {
            val dx = lx - boxW * 0.5f
            val dy = ly - boxH * 0.5f
            return Offset(
                centerX + dx * cosA - dy * sinA,
                centerY + dx * sinA + dy * cosA,
            )
        }
        val pTop = toParent(12f * density, 12f * density)
        val pCorner = toParent(12f * density, boxH - 12f * density)
        val pRight = toParent(boxW - 12f * density, boxH - 12f * density)
        onEdgesChanged(
            listOf(
                SnapEdge(pTop.x, pTop.y, pCorner.x, pCorner.y),
                SnapEdge(pCorner.x, pCorner.y, pRight.x, pRight.y),
                SnapEdge(pTop.x, pTop.y, pRight.x, pRight.y),
            )
        )
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset((centerX - boxW * 0.5f).roundToInt(), (centerY - boxH * 0.5f).roundToInt())
            }
            .size(wDp, hDp)
            .graphicsLayer(rotationZ = angleDeg)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, _, rotation ->
                    centerX = (centerX + pan.x).coerceIn(40f, parentW - 40f)
                    centerY = (centerY + pan.y).coerceIn(40f, parentH - 40f)
                    angleDeg = (angleDeg + rotation) % 360f
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 12.dp.toPx()
            val outer = Path().apply {
                moveTo(pad, pad)
                lineTo(pad, size.height - pad)
                lineTo(size.width - pad, size.height - pad)
                close()
            }
            drawPath(outer, color = Color(0xFF1A1F28).copy(alpha = 0.72f))
            drawPath(
                outer,
                color = Color(0xFF60A5FA).copy(alpha = 0.65f),
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 24.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = KazhdyyTokens.BgElevated,
                border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleType),
            ) {
                Text(
                    text = if (is45Degree) "45°" else "30°-60°",
                    style = MaterialTheme.typography.labelSmall,
                    color = KazhdyyTokens.TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Surface(
                shape = CircleShape,
                color = KazhdyyTokens.BgElevated,
                border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Set Square",
                        tint = KazhdyyTokens.TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompassOverlay(
    parentW: Float,
    parentH: Float,
    density: Float,
    onDrawArcOrCircle: (List<StrokePoint>) -> Unit,
    onClose: () -> Unit,
) {
    var needleX by remember { mutableFloatStateOf(parentW * 0.45f) }
    var needleY by remember { mutableFloatStateOf(parentH * 0.48f) }
    var radiusPx by remember { mutableFloatStateOf(110f * density) }
    var tipAngleRad by remember { mutableFloatStateOf(0f) }

    val tipX = needleX + radiusPx * cos(tipAngleRad)
    val tipY = needleY + radiusPx * sin(tipAngleRad)

    Box(modifier = Modifier.fillMaxSize()) {
        // Guide circle + compass legs
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color(0xFF60A5FA).copy(alpha = 0.25f),
                radius = radiusPx,
                center = Offset(needleX, needleY),
                style = Stroke(width = 1.4.dp.toPx()),
            )
            // Hinge apex above midpoint
            val apexX = (needleX + tipX) * 0.5f
            val apexY = (needleY + tipY) * 0.5f - (radiusPx * 0.85f).coerceAtLeast(70.dp.toPx())
            drawLine(
                color = Color(0xFFE5E7EB),
                start = Offset(apexX, apexY),
                end = Offset(needleX, needleY),
                strokeWidth = 3.dp.toPx(),
            )
            drawLine(
                color = Color(0xFF60A5FA),
                start = Offset(apexX, apexY),
                end = Offset(tipX, tipY),
                strokeWidth = 3.dp.toPx(),
            )
        }

        // Draggable Needle Center Handle
        Box(
            modifier = Modifier
                .offset { IntOffset((needleX - 18f * density).roundToInt(), (needleY - 18f * density).roundToInt()) }
                .size(36.dp)
                .clip(CircleShape)
                .background(KazhdyyTokens.BgElevated.copy(alpha = 0.92f))
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        needleX = (needleX + drag.x).coerceIn(30f, parentW - 30f)
                        needleY = (needleY + drag.y).coerceIn(30f, parentH - 30f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }

        // Draggable Radius / Swing Pencil Leg Handle
        Box(
            modifier = Modifier
                .offset { IntOffset((tipX - 18f * density).roundToInt(), (tipY - 18f * density).roundToInt()) }
                .size(36.dp)
                .clip(CircleShape)
                .background(KazhdyyTokens.AccentCobalt.copy(alpha = 0.92f))
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val nx = tipX + drag.x
                        val ny = tipY + drag.y
                        radiusPx = hypot(nx - needleX, ny - needleY).coerceIn(30f * density, 320f * density)
                        tipAngleRad = atan2(ny - needleY, nx - needleX)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }

        // Compact Compass Controls Pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = KazhdyyTokens.BgElevated.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
            modifier = Modifier
                .offset {
                    IntOffset((needleX - 95f * density).roundToInt(), (needleY + 28f * density).roundToInt())
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "r ${(radiusPx / (38f * density)).let { "%.1f".format(it) }}cm",
                    style = MaterialTheme.typography.labelSmall,
                    color = KazhdyyTokens.TextSecondary,
                )
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = KazhdyyTokens.ActionLightBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable {
                            val pts = (0..48).map { i ->
                                val a = tipAngleRad + (2.0 * PI * i / 48.0)
                                StrokePoint(
                                    needleX + (radiusPx * cos(a)).toFloat(),
                                    needleY + (radiusPx * sin(a)).toFloat(),
                                )
                            }
                            onDrawArcOrCircle(pts)
                        },
                ) {
                    Text(
                        text = "Circle",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = KazhdyyTokens.ActionLightFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = KazhdyyTokens.BgSubtle,
                    border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable {
                            val pts = (0..20).map { i ->
                                val a = tipAngleRad + (PI * 0.65 * i / 20.0)
                                StrokePoint(
                                    needleX + (radiusPx * cos(a)).toFloat(),
                                    needleY + (radiusPx * sin(a)).toFloat(),
                                )
                            }
                            onDrawArcOrCircle(pts)
                        },
                ) {
                    Text(
                        text = "Arc",
                        style = MaterialTheme.typography.labelSmall,
                        color = KazhdyyTokens.TextPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(22.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Compass",
                        tint = KazhdyyTokens.TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}
