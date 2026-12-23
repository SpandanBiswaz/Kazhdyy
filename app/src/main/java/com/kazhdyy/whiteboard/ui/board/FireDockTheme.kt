package com.kazhdyy.whiteboard.ui.board

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.sin

internal object FirePalette {
    val DockBgTop = Color(0xFF101319)
    val DockBgBottom = Color(0xFF090B0F)
    val DockBorder = Color.White.copy(alpha = 0.16f)
    val DockBorderEmber = Color(0xFFFF6B2B).copy(alpha = 0.28f)
    val Ember = Color(0xFFFF5722)
    val Amber = Color(0xFFF59E0B)
    val WhiteInk = Color(0xFFF4F4F5)
    val MutedInk = Color(0xFF6B7280)
    val ActiveTileBg = Color(0xFF1A1E27)
}

/**
 * Lightweight lifecycle-aware phase clock for procedural white flame wisps.
 * Automatically pauses on ON_PAUSE / ON_STOP and cleans up on dispose.
 */
@Composable
internal fun rememberFireAnimationPhase(): State<Float> {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val phaseState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    phaseState.floatValue = (phaseState.floatValue + dt * 1.45f) % (2f * PI.toFloat() * 100f)
                }
                lastNanos = nanos
            }
        }
    }

    return phaseState
}

/**
 * Shared floating dock shell with a subtle, very low animated white flame background
 * (~65% transparent / alpha = 0.35f) along the bottom edge.
 */
@Composable
internal fun FireDockContainer(
    cornerRadius: Dp = 14.dp,
    shadowElevation: Dp = 14.dp,
    flamePhase: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val wispPath = remember { Path() }
    val wispPath2 = remember { Path() }
    val borderBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.11f),
                Color(0xFFFF6B2B).copy(alpha = 0.24f),
            ),
        )
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(0.65.dp, borderBrush),
        shadowElevation = shadowElevation,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            FirePalette.DockBgTop.copy(alpha = 0.94f),
                            FirePalette.DockBgBottom.copy(alpha = 0.97f),
                        ),
                    ),
                ),
        ) {
            // Subtle, low-height animated white flame wisps (~65% transparent => alpha ~0.35f max)
            Canvas(
                modifier = Modifier
                    .matchParentSize(),
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                // Primary low white flame wave along bottom edge
                val baseH1 = (h * 0.26f).coerceAtMost(14.dp.toPx())
                val steps = 16
                val stepW = w / steps

                wispPath.reset()
                wispPath.moveTo(0f, h)
                for (i in 0..steps) {
                    val x = i * stepW
                    val norm = x / w
                    val sway = sin(norm * 10.5f + flamePhase * 1.4f) * 0.48f +
                        sin(norm * 19.0f - flamePhase * 2.1f) * 0.30f +
                        sin(norm * 5.2f + flamePhase * 0.9f) * 0.22f
                    val y = h - (baseH1 * (0.45f + 0.55f * (sway * 0.5f + 0.5f)))
                    if (i == 0) {
                        wispPath.lineTo(x, y)
                    } else {
                        val prevX = (i - 1) * stepW
                        val midX = (prevX + x) * 0.5f
                        wispPath.quadraticTo(prevX, y, midX, y)
                    }
                }
                wispPath.lineTo(w, h)
                wispPath.close()

                drawPath(
                    path = wispPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.0f),
                            Color.White.copy(alpha = 0.19f),
                            Color.White.copy(alpha = 0.35f),
                        ),
                        startY = h - baseH1 * 1.35f,
                        endY = h,
                    ),
                )

                // Secondary counter-phase low white flame lick for organic motion
                val baseH2 = (h * 0.20f).coerceAtMost(11.dp.toPx())
                wispPath2.reset()
                wispPath2.moveTo(0f, h)
                for (i in 0..steps) {
                    val x = i * stepW
                    val norm = x / w
                    val sway = sin(norm * 14.0f - flamePhase * 1.75f + 1.3f) * 0.55f +
                        sin(norm * 7.5f + flamePhase * 1.15f) * 0.45f
                    val y = h - (baseH2 * (0.35f + 0.65f * (sway * 0.5f + 0.5f)))
                    wispPath2.lineTo(x, y)
                }
                wispPath2.lineTo(w, h)
                wispPath2.close()

                drawPath(
                    path = wispPath2,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.0f),
                            Color.White.copy(alpha = 0.28f),
                        ),
                        startY = h - baseH2 * 1.25f,
                        endY = h,
                    ),
                )
            }

            content()
        }
    }
}

/**
 * Narrow, ~60% transparent (alpha = 0.40f) side-swap button for Dock 1 (RHS) and Dock 3 (LHS).
 */
@Composable
internal fun SideSwapHandleButton(
    label: String,
    heightDp: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "swapScale",
    )

    Box(
        modifier = modifier
            .width(22.dp)
            .height(heightDp)
            .scale(scale)
            .alpha(if (pressed) 0.72f else 0.40f)
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            lineHeight = 9.sp,
            color = FirePalette.WhiteInk,
            maxLines = 1,
        )
    }
}

/**
 * Animated flame backdrop rendered behind the crossed-out Eye icon when Simple View is active.
 */
@Composable
internal fun AnimatedFireBehindEye(
    flamePhase: Float,
    modifier: Modifier = Modifier,
) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sway = sin(flamePhase * 2.4f) * w * 0.07f
        val sway2 = sin(flamePhase * 3.1f + 1.2f) * w * 0.04f

        // Outer white-ember flame silhouette
        path.reset()
        path.moveTo(w * 0.5f, h * 0.92f)
        path.cubicTo(w * 0.16f, h * 0.80f, w * 0.14f, h * 0.42f, w * 0.42f + sway2, h * 0.22f)
        path.quadraticTo(w * 0.50f + sway, h * 0.04f, w * 0.58f + sway2, h * 0.24f)
        path.cubicTo(w * 0.86f, h * 0.44f, w * 0.84f, h * 0.80f, w * 0.5f, h * 0.92f)
        path.close()

        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(
                    FirePalette.Amber.copy(alpha = 0.55f),
                    FirePalette.Ember.copy(alpha = 0.70f),
                    Color.White.copy(alpha = 0.25f),
                ),
                startY = h * 0.08f,
                endY = h * 0.92f,
            ),
        )
    }
}

/**
 * Fire-themed Dock Icon Button with crisp custom vector content.
 */
@Composable
internal fun FireDockIconButton(
    contentDescription: String,
    selected: Boolean,
    accentColor: Color = FirePalette.Ember,
    sizeDp: Dp,
    onClick: () -> Unit,
    iconContent: @Composable (tint: Color, accent: Color, iconSize: Dp) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.91f
            selected -> 1.04f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fireBtnScale",
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) FirePalette.ActiveTileBg else Color.Transparent,
        border = if (selected) BorderStroke(0.8.dp, accentColor.copy(alpha = 0.78f)) else null,
        modifier = Modifier
            .size(sizeDp)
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
                    if (selected) {
                        Brush.verticalGradient(
                            listOf(accentColor.copy(alpha = 0.14f), accentColor.copy(alpha = 0.04f)),
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            iconContent(
                if (selected) Color.White else FirePalette.WhiteInk,
                if (selected) accentColor else FirePalette.Amber.copy(alpha = 0.85f),
                sizeDp * 0.54f,
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .width(sizeDp * 0.42f)
                        .height(2.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.horizontalGradient(listOf(FirePalette.Ember, accentColor, Color.White)),
                        ),
                )
            }
        }
    }
}

// =====================================================================
// Custom Fire-Themed Crisp Vector Icons (No generic Material icons)
// =====================================================================

@Composable
internal fun FireMenuIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(w * 0.12f, h * 0.24f), Offset(w * 0.88f, h * 0.24f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.12f, h * 0.50f), Offset(w * 0.72f, h * 0.50f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.12f, h * 0.76f), Offset(w * 0.88f, h * 0.76f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        // Small sharp flame tip accent on the right of middle line
        path.reset()
        path.moveTo(w * 0.84f, h * 0.60f)
        path.quadraticTo(w * 0.72f, h * 0.52f, w * 0.84f, h * 0.36f)
        path.quadraticTo(w * 0.94f, h * 0.52f, w * 0.84f, h * 0.60f)
        path.close()
        drawPath(path, color = accent)
    }
}

@Composable
internal fun FireEyeOpenIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val eyePath = remember { Path() }
    val flamePath = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f

        eyePath.reset()
        eyePath.moveTo(w * 0.06f, h * 0.50f)
        eyePath.quadraticTo(w * 0.50f, h * 0.10f, w * 0.94f, h * 0.50f)
        eyePath.quadraticTo(w * 0.50f, h * 0.90f, w * 0.06f, h * 0.50f)
        eyePath.close()
        drawPath(eyePath, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round))

        // Flame inside the eye
        flamePath.reset()
        flamePath.moveTo(w * 0.50f, h * 0.72f)
        flamePath.cubicTo(w * 0.32f, h * 0.66f, w * 0.34f, h * 0.44f, w * 0.50f, h * 0.28f)
        flamePath.cubicTo(w * 0.66f, h * 0.44f, w * 0.68f, h * 0.66f, w * 0.50f, h * 0.72f)
        flamePath.close()
        drawPath(
            flamePath,
            brush = Brush.verticalGradient(listOf(Color.White, accent, FirePalette.Ember)),
        )
    }
}

@Composable
internal fun FireEyeClosedIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val eyePath = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f

        eyePath.reset()
        eyePath.moveTo(w * 0.08f, h * 0.50f)
        eyePath.quadraticTo(w * 0.50f, h * 0.14f, w * 0.92f, h * 0.50f)
        eyePath.quadraticTo(w * 0.50f, h * 0.86f, w * 0.08f, h * 0.50f)
        eyePath.close()
        drawPath(eyePath, color = tint.copy(alpha = 0.92f), style = Stroke(width = sw, join = StrokeJoin.Round))

        // Cross slash
        drawLine(
            color = accent,
            start = Offset(w * 0.14f, h * 0.84f),
            end = Offset(w * 0.86f, h * 0.16f),
            strokeWidth = sw * 1.15f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun FireWrenchHammerIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f

        // Hammer shaft (top-left to bottom-right)
        drawLine(
            color = tint,
            start = Offset(w * 0.28f, h * 0.28f),
            end = Offset(w * 0.82f, h * 0.82f),
            strokeWidth = sw * 1.15f,
            cap = StrokeCap.Round,
        )
        // Hammer head at top-left
        rotate(degrees = -45f, pivot = Offset(w * 0.28f, h * 0.28f)) {
            drawRoundRect(
                color = accent,
                topLeft = Offset(w * 0.12f, h * 0.18f),
                size = Size(w * 0.34f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            )
        }

        // Wrench shaft (bottom-left to top-right)
        drawLine(
            color = tint,
            start = Offset(w * 0.18f, h * 0.82f),
            end = Offset(w * 0.72f, h * 0.28f),
            strokeWidth = sw * 1.05f,
            cap = StrokeCap.Round,
        )
        // Wrench open C-jaw at top-right
        path.reset()
        path.moveTo(w * 0.63f, h * 0.18f)
        path.quadraticTo(w * 0.76f, h * 0.06f, w * 0.88f, h * 0.18f)
        path.lineTo(w * 0.77f, h * 0.28f)
        path.lineTo(w * 0.84f, h * 0.35f)
        path.quadraticTo(w * 0.94f, h * 0.24f, w * 0.86f, h * 0.38f)
        drawCircle(
            color = tint,
            radius = w * 0.11f,
            center = Offset(w * 0.76f, h * 0.24f),
            style = Stroke(width = sw * 0.9f),
        )
        drawCircle(
            color = FirePalette.DockBgTop,
            radius = w * 0.06f,
            center = Offset(w * 0.83f, h * 0.17f),
        )
    }
}

@Composable
internal fun FireContentIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.08f
        // Open book pages
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.18f),
            size = Size(w * 0.76f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = sw),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.18f),
            end = Offset(w * 0.50f, h * 0.82f),
            strokeWidth = sw * 0.8f,
        )
        // Page lines
        drawLine(tint.copy(alpha = 0.7f), Offset(w * 0.23f, h * 0.38f), Offset(w * 0.40f, h * 0.38f), strokeWidth = sw * 0.65f, cap = StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.7f), Offset(w * 0.23f, h * 0.54f), Offset(w * 0.40f, h * 0.54f), strokeWidth = sw * 0.65f, cap = StrokeCap.Round)
        // Flame bookmark on right page
        path.reset()
        path.moveTo(w * 0.69f, h * 0.64f)
        path.quadraticTo(w * 0.57f, h * 0.54f, w * 0.69f, h * 0.34f)
        path.quadraticTo(w * 0.81f, h * 0.54f, w * 0.69f, h * 0.64f)
        path.close()
        drawPath(path, color = accent)
    }
}

@Composable
internal fun FireWebSearchIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f
        val r = w * 0.28f
        val center = Offset(w * 0.43f, h * 0.43f)
        // Search lens
        drawCircle(color = tint, radius = r, center = center, style = Stroke(width = sw))
        // Subtle globe latitude arc
        drawLine(tint.copy(alpha = 0.55f), Offset(center.x - r * 0.78f, center.y), Offset(center.x + r * 0.78f, center.y), strokeWidth = sw * 0.55f)
        // Handle with warm ember accent
        drawLine(
            color = accent,
            start = Offset(center.x + r * 0.70f, center.y + r * 0.70f),
            end = Offset(w * 0.86f, h * 0.86f),
            strokeWidth = sw * 1.25f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun FirePenIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f
        // Angled sharp nib body
        path.reset()
        path.moveTo(w * 0.16f, h * 0.84f)
        path.lineTo(w * 0.28f, h * 0.58f)
        path.lineTo(w * 0.72f, h * 0.14f)
        path.lineTo(w * 0.86f, h * 0.28f)
        path.lineTo(w * 0.42f, h * 0.72f)
        path.close()
        drawPath(path, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round))
        // Accent tip
        path.reset()
        path.moveTo(w * 0.16f, h * 0.84f)
        path.lineTo(w * 0.28f, h * 0.58f)
        path.lineTo(w * 0.42f, h * 0.72f)
        path.close()
        drawPath(path, color = accent)
    }
}

@Composable
internal fun FireEraserIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f
        path.reset()
        path.moveTo(w * 0.14f, h * 0.62f)
        path.lineTo(w * 0.56f, h * 0.20f)
        path.lineTo(w * 0.86f, h * 0.50f)
        path.lineTo(w * 0.52f, h * 0.84f)
        path.lineTo(w * 0.28f, h * 0.84f)
        path.close()
        drawPath(path, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round))
        drawLine(accent, Offset(w * 0.22f, h * 0.84f), Offset(w * 0.86f, h * 0.84f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
internal fun FireShapesIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val tri = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.08f
        drawCircle(tint, radius = w * 0.20f, center = Offset(w * 0.30f, h * 0.32f), style = Stroke(width = sw))
        drawRect(tint, topLeft = Offset(w * 0.52f, h * 0.52f), size = Size(w * 0.36f, h * 0.36f), style = Stroke(width = sw))
        tri.reset()
        tri.moveTo(w * 0.32f, h * 0.54f)
        tri.lineTo(w * 0.12f, h * 0.86f)
        tri.lineTo(w * 0.52f, h * 0.86f)
        tri.close()
        drawPath(tri, color = accent, style = Stroke(width = sw, join = StrokeJoin.Round))
    }
}

@Composable
internal fun FireSelectIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    val arrow = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.08f
        drawRoundRect(
            color = tint.copy(alpha = 0.72f),
            topLeft = Offset(w * 0.10f, h * 0.10f),
            size = Size(w * 0.62f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.12f, w * 0.10f))),
        )
        arrow.reset()
        arrow.moveTo(w * 0.48f, h * 0.46f)
        arrow.lineTo(w * 0.88f, h * 0.62f)
        arrow.lineTo(w * 0.70f, h * 0.68f)
        arrow.lineTo(w * 0.62f, h * 0.88f)
        arrow.close()
        drawPath(arrow, color = accent)
    }
}

@Composable
internal fun FirePanIcon(tint: Color, accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f
        val c = Offset(w * 0.5f, h * 0.5f)
        drawLine(tint, Offset(w * 0.14f, h * 0.5f), Offset(w * 0.86f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), strokeWidth = sw, cap = StrokeCap.Round)
        // Arrowheads
        drawLine(tint, Offset(w * 0.40f, h * 0.24f), Offset(w * 0.5f, h * 0.12f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.60f, h * 0.24f), Offset(w * 0.5f, h * 0.12f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.40f, h * 0.76f), Offset(w * 0.5f, h * 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.60f, h * 0.76f), Offset(w * 0.5f, h * 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, h * 0.40f), Offset(w * 0.12f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, h * 0.60f), Offset(w * 0.12f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.76f, h * 0.40f), Offset(w * 0.88f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.76f, h * 0.60f), Offset(w * 0.88f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
        drawCircle(accent, radius = w * 0.08f, center = c)
    }
}

@Composable
internal fun FireUndoIcon(tint: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.10f
        path.reset()
        path.moveTo(w * 0.22f, h * 0.42f)
        path.lineTo(w * 0.62f, h * 0.42f)
        path.cubicTo(w * 0.88f, h * 0.42f, w * 0.88f, h * 0.78f, w * 0.58f, h * 0.78f)
        path.lineTo(w * 0.34f, h * 0.78f)
        drawPath(path, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.36f, h * 0.24f), Offset(w * 0.18f, h * 0.42f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.36f, h * 0.60f), Offset(w * 0.18f, h * 0.42f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
internal fun FireRedoIcon(tint: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.10f
        path.reset()
        path.moveTo(w * 0.78f, h * 0.42f)
        path.lineTo(w * 0.38f, h * 0.42f)
        path.cubicTo(w * 0.12f, h * 0.42f, w * 0.12f, h * 0.78f, w * 0.42f, h * 0.78f)
        path.lineTo(w * 0.66f, h * 0.78f)
        drawPath(path, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.64f, h * 0.24f), Offset(w * 0.82f, h * 0.42f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.64f, h * 0.60f), Offset(w * 0.82f, h * 0.42f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
internal fun FirePlusIcon(accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.11f
        drawLine(accent, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(accent, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
internal fun FireChevronLeftIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.11f
        drawLine(tint, Offset(w * 0.64f, h * 0.22f), Offset(w * 0.34f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.50f), Offset(w * 0.64f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
internal fun FireChevronRightIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.11f
        drawLine(tint, Offset(w * 0.36f, h * 0.22f), Offset(w * 0.66f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.66f, h * 0.50f), Offset(w * 0.36f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}
