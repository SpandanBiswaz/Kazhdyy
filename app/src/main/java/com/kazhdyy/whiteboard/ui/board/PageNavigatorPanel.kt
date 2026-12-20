package com.kazhdyy.whiteboard.ui.board

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.ui.icons.KazhdyyIcons
import com.kazhdyy.whiteboard.ui.theme.KazhdyyTokens

@Composable
fun PageNavigatorPanel(
    visible: Boolean,
    pages: List<PageNavPreview>,
    currentPageIndex: Int,
    backgroundColorArgb: Long,
    onSelectPage: (Int) -> Unit,
    onAddPage: () -> Unit,
    onDuplicatePage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.94f) + slideInVertically { it / 5 },
        exit = fadeOut() + scaleOut(targetScale = 0.94f) + slideOutVertically { it / 5 },
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0A0B0E),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.24f)),
            shadowElevation = 20.dp,
            modifier = Modifier
                .width(248.dp)
                .heightIn(max = 460.dp),
        ) {
            Column {
                // Header: "Pages" [current/total]       [X]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Pages",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF151820),
                            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
                        ) {
                            Text(
                                text = "${currentPageIndex + 1} / ${pages.size.coerceAtLeast(1)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = KazhdyyTokens.TextSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }

                    IconButton(onClick = onClose, modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Pages",
                            tint = KazhdyyTokens.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.10f))

                // Page Thumbnail List
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                ) {
                    items(items = pages, key = { it.index }) { page ->
                        val isActive = page.index == currentPageIndex
                        PageThumbnailCard(
                            pageNumber = page.index + 1,
                            strokes = page.strokes,
                            isActive = isActive,
                            canDelete = pages.size > 1,
                            backgroundColorArgb = backgroundColorArgb,
                            onClick = { onSelectPage(page.index) },
                            onDuplicate = { onDuplicatePage(page.index) },
                            onDelete = { onDeletePage(page.index) },
                        )
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.10f))

                // Footer "+ Add Page" button
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF12151C),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onAddPage),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = KazhdyyTokens.AccentCobaltSoft,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add Page",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageThumbnailCard(
    pageNumber: Int,
    strokes: List<StrokeData>,
    isActive: Boolean,
    canDelete: Boolean,
    backgroundColorArgb: Long,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = Color(0xFF101218),
        border = BorderStroke(
            width = if (isActive) 1.6.dp else 0.5.dp,
            color = if (isActive) KazhdyyTokens.AccentCobalt else Color.White.copy(alpha = 0.14f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9.2f)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(backgroundColorArgb).copy(alpha = 0.92f)),
        ) {
            // Dot grid + scaled stroke preview
            StrokeMiniPreviewCanvas(
                strokes = strokes,
                modifier = Modifier.fillMaxSize(),
            )

            // Page number badge (top-left)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0B0E).copy(alpha = 0.85f))
                    .border(
                        0.5.dp,
                        if (isActive) KazhdyyTokens.AccentCobaltSoft else Color.White.copy(alpha = 0.22f),
                        CircleShape,
                    ),
            ) {
                Text(
                    text = pageNumber.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }

            // Duplicate / Delete action buttons on active page (matching mockup)
            if (isActive) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF0A0B0E).copy(alpha = 0.88f),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onDuplicate),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = KazhdyyIcons.DuplicateIcon,
                                contentDescription = "Duplicate Page",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }

                    if (canDelete) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF281214).copy(alpha = 0.92f),
                            border = BorderStroke(0.5.dp, KazhdyyTokens.Danger.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onDelete),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete Page",
                                    tint = KazhdyyTokens.Danger,
                                    modifier = Modifier.size(13.dp),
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
fun StrokeMiniPreviewCanvas(
    strokes: List<StrokeData>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        // Faint dot pattern
        val spacing = 12.dp.toPx()
        val dotColor = Color.White.copy(alpha = 0.055f)
        var y = spacing * 0.5f
        while (y < size.height) {
            var x = spacing * 0.5f
            while (x < size.width) {
                drawCircle(color = dotColor, radius = 0.75.dp.toPx(), center = Offset(x, y))
                x += spacing
            }
            y += spacing
        }

        if (strokes.isEmpty()) return@Canvas

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (s in strokes) {
            if (s.isEraser) continue
            for (p in s.points) {
                if (p.x < minX) minX = p.x
                if (p.y < minY) minY = p.y
                if (p.x > maxX) maxX = p.x
                if (p.y > maxY) maxY = p.y
            }
        }
        if (minX == Float.MAX_VALUE) return@Canvas

        val pad = 12.dp.toPx()
        val srcW = (maxX - minX).coerceAtLeast(120f)
        val srcH = (maxY - minY).coerceAtLeast(80f)
        val availW = (size.width - pad * 2f).coerceAtLeast(1f)
        val availH = (size.height - pad * 2f).coerceAtLeast(1f)
        val scale = minOf(availW / srcW, availH / srcH)
        val drawW = srcW * scale
        val drawH = srcH * scale
        val offsetX = (size.width - drawW) * 0.5f - minX * scale
        val offsetY = (size.height - drawH) * 0.5f - minY * scale

        for (s in strokes) {
            if (s.isEraser || s.points.size < 2) continue
            val path = Path()
            path.moveTo(s.points[0].x * scale + offsetX, s.points[0].y * scale + offsetY)
            for (i in 1 until s.points.size) {
                path.lineTo(s.points[i].x * scale + offsetX, s.points[i].y * scale + offsetY)
            }
            drawPath(
                path = path,
                color = Color(s.colorArgb).copy(alpha = if (s.isHighlighter) 0.35f else 0.88f),
                style = Stroke(
                    width = (s.strokeWidth * scale).coerceIn(1f, 3.2f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}
