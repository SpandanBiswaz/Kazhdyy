package com.kazhdyy.whiteboard.ui.board

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.kazhdyy.whiteboard.R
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
    val DockBg = Color(0xFF14171D)
    val DockBorder = Color.White.copy(alpha = 0.14f)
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
 * Shared floating dock shell with a crisp deep #14171D surface (~94% alpha),
 * a thin 1.dp border with a gently breathing ember-to-amber bottom accent,
 * and tiny rising ember sparks inside the bottom 10.dp. No white fog/wash.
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
    val breath = 0.5f + 0.5f * sin(flamePhase * 1.15f)
    val emberBottomAlpha = 0.45f + 0.10f * breath // 0.45..0.55 subtle breathing glow
    val borderBrush = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = 0.13f),
        0.65f to Color.White.copy(alpha = 0.08f),
        1.0f to FirePalette.Ember.copy(alpha = emberBottomAlpha),
    )

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = shadowElevation,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(FirePalette.DockBg.copy(alpha = 0.94f)),
        ) {
            // Crisp bottom ember-to-amber edge accent + tiny rising ember sparks (bottom 10.dp only)
            Canvas(
                modifier = Modifier.matchParentSize(),
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                // Bottom accent hairline (#FF5722 -> #F59E0B)
                val lineHeight = 1.5.dp.toPx()
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.15f to FirePalette.Ember.copy(alpha = emberBottomAlpha),
                        0.50f to FirePalette.Amber.copy(alpha = emberBottomAlpha),
                        0.85f to FirePalette.Ember.copy(alpha = emberBottomAlpha),
                        1.0f to Color.Transparent,
                    ),
                    topLeft = Offset(0f, h - lineHeight),
                    size = Size(w, lineHeight),
                )

                // 4 tiny crisp rising ember sparks drifting inside the bottom 10.dp
                val maxRise = 10.dp.toPx().coerceAtMost(h * 0.35f)
                val sparkRadius = 0.85.dp.toPx() // ~1.7.dp diameter
                val seeds = floatArrayOf(0.14f, 0.38f, 0.64f, 0.86f)
                val speeds = floatArrayOf(0.32f, 0.41f, 0.27f, 0.37f)
                val offsets = floatArrayOf(0.0f, 0.35f, 0.68f, 0.19f)
                for (i in seeds.indices) {
                    val raw = (flamePhase * speeds[i] + offsets[i]) % 1f
                    val progress = if (raw < 0f) raw + 1f else raw
                    val cx = w * seeds[i] + sin(flamePhase * 1.3f + i * 2.1f) * 3.dp.toPx()
                    val cy = h - 1.5.dp.toPx() - progress * maxRise
                    val sparkAlpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * 0.62f
                    val sparkColor = if (i % 2 == 0) FirePalette.Ember else FirePalette.Amber
                    drawCircle(
                        color = sparkColor.copy(alpha = sparkAlpha),
                        radius = sparkRadius,
                        center = Offset(cx, cy),
                    )
                }
            }

            content()
        }
    }
}

/**
 * Narrow (~24.dp), translucent (alpha = 0.45f) side-swap handle button
 * with a clean Firetheme arrow drawable (→ sends dock right, ← sends dock left).
 */
@Composable
internal fun SideSwapHandleButton(
    sendRight: Boolean,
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
            .width(24.dp)
            .height(heightDp)
            .scale(scale)
            .alpha(if (pressed) 0.85f else 0.45f)
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(
                id = if (sendRight) R.drawable.ic_dock_swap_right else R.drawable.ic_dock_swap_left,
            ),
            contentDescription = if (sendRight) "Move dock right" else "Move dock left",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(16.dp),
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
            color = FirePalette.DockBg,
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
