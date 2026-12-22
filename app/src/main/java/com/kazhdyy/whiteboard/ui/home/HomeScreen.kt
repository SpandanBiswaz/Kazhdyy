package com.kazhdyy.whiteboard.ui.home

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kazhdyy.whiteboard.BuildConfig
import com.kazhdyy.whiteboard.R
import com.kazhdyy.whiteboard.model.BoardSummary
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_DOT_COLOR_HEX
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_TITLE
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.ui.board.StrokeMiniPreviewCanvas
import com.kazhdyy.whiteboard.ui.theme.KazhdyyTokens
import com.kazhdyy.whiteboard.update.AppUpdateChecker
import com.kazhdyy.whiteboard.update.AppUpdateInfo
import com.kazhdyy.whiteboard.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// ── Comeback Season Palette ──────────────────────────────────────────────────
private val CS_BASE = Color(0xFF0E1117)
private val CS_SURFACE = Color(0xFF141821)
private val CS_SURFACE_ELEVATED = Color(0xFF191F2B)
private val CS_SURFACE_INSET = Color(0xFF0B0E14)
private val CS_BORDER = Color.White.copy(alpha = 0.08f)
private val CS_BORDER_STRONG = Color.White.copy(alpha = 0.14f)
private val CS_EMBER = Color(0xFFFF5722)
private val CS_AMBER = Color(0xFFF59E0B)
private val CS_EMBER_SOFT = Color(0xFFFF8A50)
private val CS_UPDATE_BG = Color(0xFF14171D)
private val CS_TEXT = Color(0xFFF4F6FA)
private val CS_TEXT_SOFT = Color(0xFFC4CCD9)
private val CS_TEXT_MUTED = Color(0xFF838FA3)
private val CS_ON_EMBER = Color(0xFFFFFFFF)
private val CS_CODE_BLUE = Color(0xFF93C5FD)
private val CS_HEADING_WHITE = Color(0xFFF8FAFC)

private data class DotColorOption(
    val name: String,
    val hex: String,
    val color: Color,
)

private val SUBJECT_DOT_PALETTE = listOf(
    DotColorOption("Grey", "#94A3B8", Color(0xFF94A3B8)),
    DotColorOption("Blue", "#3B82F6", Color(0xFF3B82F6)),
    DotColorOption("Cyan", "#06B6D4", Color(0xFF06B6D4)),
    DotColorOption("Emerald", "#10B981", Color(0xFF10B981)),
    DotColorOption("Amber", "#F59E0B", Color(0xFFF59E0B)),
    DotColorOption("Orange", "#FF5722", Color(0xFFFF5722)),
    DotColorOption("Rose", "#F43F5E", Color(0xFFF43F5E)),
    DotColorOption("Violet", "#8B5CF6", Color(0xFF8B5CF6)),
)

private fun parseDotColor(hex: String): Color {
    val clean = hex.trim()
    SUBJECT_DOT_PALETTE.firstOrNull { it.hex.equals(clean, ignoreCase = true) }?.let { return it.color }
    return runCatching { Color(android.graphics.Color.parseColor(clean)) }
        .getOrDefault(Color(0xFF94A3B8))
}

private fun textGlow(
    color: Color = CS_EMBER,
    alpha: Float = 0.45f,
    blurRadius: Float = 10f,
): Shadow = Shadow(
    color = color.copy(alpha = alpha),
    offset = Offset.Zero,
    blurRadius = blurRadius,
)

private val OFFLINE_QUOTES = listOf(
    "Every board begins with a single bold stroke." to "Class X-C",
    "Consistency beats intensity when preparing for boards." to "Kazhdyy",
    "Write clearly. Understand deeply. Revise daily." to "Class X-C 2026-27",
    "Discipline is turning today's effort into tomorrow's rank." to "Spandan Biswas",
    "One concept mastered today is one less worry in March." to "Kazhdyy",
)

private fun displayVersionLabel(): String =
    AppUpdateChecker.formatVersionLabel(BuildConfig.VERSION_NAME.substringBefore('-'))

/**
 * Lightweight, zero-blur Comeback Season ember/flame glowing border drawn purely via
 * Canvas strokes (`drawBehind`). Safe for 2–4 GB smartboards (< 100 MB RAM budget).
 */
private fun Modifier.emberGlowBorder(
    cornerRadius: Dp = 16.dp,
    borderAlpha: Float = 0.34f,
    glowAlpha: Float = 0.14f,
    strokeWidth: Dp = 1.dp,
): Modifier = this.drawBehind {
    val radiusPx = cornerRadius.toPx()
    val strokePx = strokeWidth.toPx()
    val gradient = Brush.linearGradient(
        colors = listOf(
            CS_EMBER.copy(alpha = borderAlpha),
            CS_AMBER.copy(alpha = borderAlpha * 0.88f),
            CS_EMBER.copy(alpha = borderAlpha * 0.72f),
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )

    if (glowAlpha > 0f) {
        val outerExpand = 4.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    CS_EMBER.copy(alpha = glowAlpha * 0.45f),
                    CS_AMBER.copy(alpha = glowAlpha * 0.35f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
            topLeft = Offset(-outerExpand, -outerExpand),
            size = Size(size.width + outerExpand * 2f, size.height + outerExpand * 2f),
            cornerRadius = CornerRadius(radiusPx + outerExpand, radiusPx + outerExpand),
            style = Stroke(width = 3.dp.toPx()),
        )
        val innerExpand = 1.8.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    CS_EMBER.copy(alpha = glowAlpha * 0.85f),
                    CS_AMBER.copy(alpha = glowAlpha * 0.70f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
            topLeft = Offset(-innerExpand, -innerExpand),
            size = Size(size.width + innerExpand * 2f, size.height + innerExpand * 2f),
            cornerRadius = CornerRadius(radiusPx + innerExpand, radiusPx + innerExpand),
            style = Stroke(width = 1.8.dp.toPx()),
        )
    }

    drawRoundRect(
        brush = gradient,
        topLeft = Offset(strokePx / 2f, strokePx / 2f),
        size = Size(
            (size.width - strokePx).coerceAtLeast(0f),
            (size.height - strokePx).coerceAtLeast(0f),
        ),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(width = strokePx),
    )
}

/**
 * Lightweight, zero-dependency Markdown renderer for GitHub release notes.
 * Strips raw `###`, `##`, `**`, and backticks while preserving clean visual hierarchy.
 */
private fun formatReleaseNotes(raw: String): AnnotatedString {
    val lines = raw.replace("\r\n", "\n").split('\n')
    val headingStyle = SpanStyle(
        color = CS_HEADING_WHITE,
        fontWeight = FontWeight.Bold,
        fontSize = 12.5.sp,
    )
    val boldStyle = SpanStyle(
        color = CS_HEADING_WHITE,
        fontWeight = FontWeight.Bold,
    )
    val codeStyle = SpanStyle(
        fontFamily = FontFamily.Monospace,
        color = CS_CODE_BLUE,
        background = Color(0xFF1E293B).copy(alpha = 0.72f),
    )
    val bulletStyle = SpanStyle(
        color = CS_AMBER,
        fontWeight = FontWeight.Bold,
    )

    return buildAnnotatedString {
        var wroteAny = false
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (wroteAny) append('\n')
                continue
            }
            if (wroteAny) append('\n')
            wroteAny = true

            when {
                trimmed.startsWith("###") || trimmed.startsWith("##") || trimmed.startsWith("# ") -> {
                    val headingText = trimmed.trimStart('#').trim()
                    val start = length
                    appendInlineMarkdown(headingText, boldStyle, codeStyle)
                    addStyle(headingStyle, start, length)
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    val bulletContent = trimmed.substring(2).trim()
                    val bStart = length
                    append("• ")
                    addStyle(bulletStyle, bStart, length)
                    appendInlineMarkdown(bulletContent, boldStyle, codeStyle)
                }
                else -> {
                    appendInlineMarkdown(trimmed, boldStyle, codeStyle)
                }
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    boldStyle: SpanStyle,
    codeStyle: SpanStyle,
) {
    var i = 0
    while (i < text.length) {
        if (text.startsWith("**", i)) {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                val start = length
                append(text.substring(i + 2, end))
                addStyle(boldStyle, start, length)
                i = end + 2
                continue
            }
        }
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                val start = length
                append(text.substring(i + 1, end))
                addStyle(codeStyle, start, length)
                i = end + 1
                continue
            }
        }
        append(text[i])
        i++
    }
}

/**
 * Kazhdyy Home Screen — Comeback Season edition.
 *
 * Features:
 * - Real-time looping flame & ember Canvas background (zero static bitmap, lifecycle-paused).
 * - Single clean non-overlapping top bar (logo + version pill, search bar, actions, About, menu).
 * - Full-width unclipped filter pills row (`All`, `Starred`, `Subjects`) + board count label.
 * - Full-width responsive subject cards grid (no right sidebar).
 * - Floating Google Drive–style collapsible bottom-right `CLASS X-C • 90%+` + Daily Quote widget.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    availableUpdate: AppUpdateInfo? = null,
    onAcceptUpdate: (AppUpdateInfo) -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    onCreateBoard: (customName: String?, dotColorHex: String) -> Unit,
    onOpenBoard: (boardId: String) -> Unit,
    onRenameBoard: (boardId: String, newTitle: String) -> Unit,
    onDeleteBoard: (boardId: String) -> Unit,
    onChangeDotColor: (boardId: String, dotColorHex: String) -> Unit = { _, _ -> },
    onSearchQueryChange: (String) -> Unit = {},
    onFilterChange: (HomeBoardFilter) -> Unit = {},
    onToggleStarred: (boardId: String, currentlyStarred: Boolean) -> Unit = { _, _ -> },
    onDismissError: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var manualUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var renameTarget by remember { mutableStateOf<BoardSummary?>(null) }
    var dotColorTarget by remember { mutableStateOf<BoardSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<BoardSummary?>(null) }
    var widgetExpanded by remember { mutableStateOf(false) }

    var quote by remember { mutableStateOf<DailyQuote?>(null) }
    var quoteStatus by remember { mutableStateOf<String?>(null) }
    var isFetchingQuote by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onDismissError()
        }
    }

    LaunchedEffect(Unit) {
        val cached = withContext(Dispatchers.IO) { loadCachedQuote(context) }
        if (cached != null) {
            quote = cached
        }
        isFetchingQuote = true
        val fetched = fetchDailyQuote()
        isFetchingQuote = false
        if (fetched != null) {
            quote = fetched
            quoteStatus = null
            withContext(Dispatchers.IO) { saveCachedQuote(context, fetched) }
        } else if (cached == null) {
            val fallback = OFFLINE_QUOTES[dayIndex() % OFFLINE_QUOTES.size]
            quote = DailyQuote(text = fallback.first, author = fallback.second, offline = true)
            quoteStatus = "Offline quote"
        }
    }

    val visibleBoards = uiState.visibleBoards
    val boardCountLabel = when {
        uiState.activeFilter == HomeBoardFilter.ALL && uiState.searchQuery.isBlank() -> {
            if (uiState.boards.size == 1) "1 board" else "${uiState.boards.size} boards"
        }
        else -> {
            val total = uiState.boards.size
            val shown = visibleBoards.size
            if (total == 1) "$shown of 1 board" else "$shown of $total boards"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real-time procedural flame & ember Canvas background (zero static images).
        ComebackFlameBackground(modifier = Modifier.fillMaxSize())

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                val isWide = maxWidth >= 700.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isWide) 24.dp else 14.dp)
                        .padding(top = 14.dp),
                ) {
                    // ── Top Bar ──
                    ComebackTopBar(
                        isWide = isWide,
                        boardCount = uiState.boards.size,
                        searchQuery = uiState.searchQuery,
                        isMutating = uiState.isMutating,
                        onSearchQueryChange = onSearchQueryChange,
                        onNewSubjectClick = {
                            showAboutDialog = false
                            showCreateDialog = true
                        },
                        onQuickUntitledClick = { onCreateBoard(null, DEFAULT_BOARD_DOT_COLOR_HEX) },
                        onAboutClick = {
                            showCreateDialog = false
                            showAboutDialog = true
                        },
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // ── Filter Pills Row (full-width, never clipped) ──
                    ComebackFilterRow(
                        activeFilter = uiState.activeFilter,
                        boardCountLabel = boardCountLabel,
                        onFilterSelected = onFilterChange,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // ── Full-Width Responsive Subject Cards Grid ──
                    val viewPhase = when {
                        uiState.isLoading -> 0
                        uiState.boards.isEmpty() -> 1
                        visibleBoards.isEmpty() -> 2
                        else -> 3
                    }

                    AnimatedContent(
                        targetState = viewPhase,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "homeContentState",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) { phase ->
                        when (phase) {
                            0 -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = CS_EMBER,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }

                            1 -> {
                                ComebackEmptyState(
                                    onQuickUntitledClick = { onCreateBoard(null, DEFAULT_BOARD_DOT_COLOR_HEX) },
                                    onNewSubjectClick = { showCreateDialog = true },
                                )
                            }

                            2 -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = 64.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = when {
                                                uiState.searchQuery.isNotBlank() ->
                                                    "No boards match \"${uiState.searchQuery.trim()}\""
                                                uiState.activeFilter == HomeBoardFilter.STARRED ->
                                                    "No starred boards yet"
                                                else ->
                                                    "No named subject boards yet"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = CS_TEXT_SOFT,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = "Try another filter or create a new subject board.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CS_TEXT_MUTED,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }

                            else -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = if (isWide) 248.dp else 160.dp),
                                    contentPadding = PaddingValues(top = 2.dp, bottom = 84.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    itemsIndexed(
                                        items = visibleBoards,
                                        key = { _, item -> item.id },
                                    ) { index, board ->
                                        SubjectBoardCard(
                                            board = board,
                                            previewStrokes = uiState.previewStrokesByBoardId[board.id].orEmpty(),
                                            entranceIndex = index,
                                            onOpen = { onOpenBoard(board.id) },
                                            onToggleStar = { onToggleStarred(board.id, board.isStarred) },
                                            onRename = { renameTarget = board },
                                            onChangeDotColor = { dotColorTarget = board },
                                            onDelete = { deleteTarget = board },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Floating Bottom-Right Collapsible Widget (Google Drive style) ──
        CollapsibleBoardsWidget(
            expanded = widgetExpanded,
            quote = quote,
            quoteStatus = quoteStatus,
            isFetching = isFetchingQuote,
            onToggleExpanded = { widgetExpanded = !widgetExpanded },
            onRefreshQuote = {
                if (isFetchingQuote) return@CollapsibleBoardsWidget
                scope.launch {
                    isFetchingQuote = true
                    quoteStatus = null
                    val fetched = fetchDailyQuote()
                    isFetchingQuote = false
                    if (fetched != null) {
                        quote = fetched
                        withContext(Dispatchers.IO) { saveCachedQuote(context, fetched) }
                    } else {
                        quoteStatus = "Couldn't refresh — offline"
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(16.dp),
        )

        // ── Slide-Down Floating Cards (Google Drive style) ──
        AnimatedVisibility(
            visible = showCreateDialog,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showCreateDialog = false },
                    ),
            )
        }
        AnimatedVisibility(
            visible = showCreateDialog,
            enter = scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { -it / 5 } + fadeIn(tween(180)),
            exit = scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(140, easing = FastOutSlowInEasing),
            ) + slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { -it / 6 } + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 18.dp, start = 16.dp, end = 16.dp),
        ) {
            CreateBoardCard(
                onDismiss = { showCreateDialog = false },
                onConfirm = { customName, dotColorHex ->
                    showCreateDialog = false
                    val resolvedDotColor = if (customName.isNullOrBlank()) {
                        DEFAULT_BOARD_DOT_COLOR_HEX
                    } else {
                        dotColorHex
                    }
                    onCreateBoard(customName, resolvedDotColor)
                },
            )
        }

        AnimatedVisibility(
            visible = showAboutDialog,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showAboutDialog = false },
                    ),
            )
        }
        AnimatedVisibility(
            visible = showAboutDialog,
            enter = scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { -it / 5 } + fadeIn(tween(180)),
            exit = scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(140, easing = FastOutSlowInEasing),
            ) + slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { -it / 6 } + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(top = 18.dp, start = 16.dp, end = 16.dp),
        ) {
            AboutFloatingCard(
                onDismiss = { showAboutDialog = false },
                onUpdateFound = { found ->
                    showAboutDialog = false
                    manualUpdateInfo = found
                },
            )
        }

        renameTarget?.let { target ->
            RenameBoardDialog(
                currentTitle = target.title,
                onDismiss = { renameTarget = null },
                onConfirm = { newTitle ->
                    renameTarget = null
                    onRenameBoard(target.id, newTitle)
                },
            )
        }

        dotColorTarget?.let { target ->
            DotColorPickerDialog(
                boardTitle = target.title,
                currentHex = target.dotColorHex,
                onDismiss = { dotColorTarget = null },
                onSelect = { chosenHex ->
                    dotColorTarget = null
                    onChangeDotColor(target.id, chosenHex)
                },
            )
        }

        deleteTarget?.let { target ->
            DeleteBoardConfirmDialog(
                boardTitle = target.title,
                onDismiss = { deleteTarget = null },
                onConfirm = {
                    deleteTarget = null
                    onDeleteBoard(target.id)
                },
            )
        }

        // ── macOS-Style Non-Blocking Right-Side Update Notification ──
        val activeUpdatePrompt = manualUpdateInfo ?: availableUpdate
        var lastUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
        if (activeUpdatePrompt != null) {
            lastUpdateInfo = activeUpdatePrompt
        }
        AnimatedVisibility(
            visible = activeUpdatePrompt != null && !showAboutDialog,
            enter = slideInHorizontally(
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { fullWidth -> fullWidth + 48 } + fadeIn(tween(180)),
            exit = slideOutHorizontally(
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { fullWidth -> fullWidth + 48 } + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(16.dp),
        ) {
            val update = activeUpdatePrompt ?: lastUpdateInfo
            if (update != null) {
                UpdateNotificationCard(
                    update = update,
                    onConfirm = {
                        manualUpdateInfo = null
                        onAcceptUpdate(update)
                    },
                    onDismiss = {
                        manualUpdateInfo = null
                        onDismissUpdate()
                    },
                )
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// ANIMATED FLAME & EMBER BACKGROUND (pure Canvas, zero bitmap, lifecycle-aware)
// ════════════════════════════════════════════════════════════════════════════

private class EmberParticle(
    var xNorm: Float,
    var yNorm: Float,
    var radiusDp: Float,
    var speedNormPerSec: Float,
    var swayAmp: Float,
    var swayFreq: Float,
    var phase: Float,
    var hueMix: Float,
)

@Composable
private fun ComebackFlameBackground(modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isRunning by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isRunning = when (event) {
                Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> isRunning
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val embers = remember {
        val rng = Random(2026)
        List(30) {
            EmberParticle(
                xNorm = rng.nextFloat(),
                yNorm = rng.nextFloat(),
                radiusDp = 1.5f + rng.nextFloat() * 2.0f, // 1.5dp – 3.5dp
                speedNormPerSec = 0.032f + rng.nextFloat() * 0.055f,
                swayAmp = 0.008f + rng.nextFloat() * 0.018f,
                swayFreq = 0.6f + rng.nextFloat() * 1.1f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                hueMix = rng.nextFloat(),
            )
        }
    }
    val wispPath = remember { Path() }
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt
                    for (i in embers.indices) {
                        val p = embers[i]
                        p.yNorm -= p.speedNormPerSec * dt
                        if (p.yNorm < -0.05f) {
                            p.yNorm = 1.03f
                            p.xNorm = ((p.xNorm + 0.37f + 0.13f * sin(elapsedSec + p.phase)) % 1f)
                                .let { if (it < 0f) it + 1f else it }
                        }
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = elapsedSec

        // 1. Clean dark-slate base (#0E1117)
        drawRect(color = CS_BASE)

        // 2. Soft breathing bottom ember radial glows (keeps center crisp for cards)
        val breatheLeft = 0.85f + 0.15f * sin(t * 0.9f)
        val breatheCenter = 0.88f + 0.12f * sin(t * 0.7f + 1.4f)
        val breatheRight = 0.84f + 0.16f * sin(t * 1.05f + 2.8f)

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to CS_EMBER.copy(alpha = 0.22f * breatheLeft),
                    0.45f to CS_AMBER.copy(alpha = 0.09f * breatheLeft),
                    1.0f to Color.Transparent,
                ),
                center = Offset(w * 0.18f, h * 1.02f),
                radius = w * 0.42f,
            ),
            radius = w * 0.42f,
            center = Offset(w * 0.18f, h * 1.02f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to CS_EMBER.copy(alpha = 0.26f * breatheCenter),
                    0.42f to CS_AMBER.copy(alpha = 0.10f * breatheCenter),
                    1.0f to Color.Transparent,
                ),
                center = Offset(w * 0.52f, h * 1.05f),
                radius = w * 0.52f,
            ),
            radius = w * 0.52f,
            center = Offset(w * 0.52f, h * 1.05f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to CS_AMBER.copy(alpha = 0.18f * breatheRight),
                    0.45f to CS_EMBER.copy(alpha = 0.08f * breatheRight),
                    1.0f to Color.Transparent,
                ),
                center = Offset(w * 0.84f, h * 1.01f),
                radius = w * 0.40f,
            ),
            radius = w * 0.40f,
            center = Offset(w * 0.84f, h * 1.01f),
        )

        // 3. Five procedural sine-wave flame wisps gently swaying along the bottom border
        val wispCount = 5
        for (i in 0 until wispCount) {
            val baseCenterX = w * (0.10f + i * 0.20f)
            val sway = sin(t * (0.85f + i * 0.14f) + i * 1.7f) * (w * 0.028f)
            val tipX = baseCenterX + sway * 1.45f
            val baseHalfW = w * (0.085f + (i % 2) * 0.03f)
            val flameH = h * (0.14f + 0.055f * (0.5f + 0.5f * sin(t * (1.2f + i * 0.2f) + i * 2.1f)))
            val tipY = h - flameH

            wispPath.reset()
            wispPath.moveTo(baseCenterX - baseHalfW, h + 4f)
            wispPath.cubicTo(
                baseCenterX - baseHalfW * 0.55f + sway * 0.35f, h - flameH * 0.40f,
                baseCenterX - baseHalfW * 0.25f - sway * 0.45f, h - flameH * 0.72f,
                tipX, tipY,
            )
            wispPath.cubicTo(
                baseCenterX + baseHalfW * 0.22f + sway * 0.50f, h - flameH * 0.70f,
                baseCenterX + baseHalfW * 0.58f - sway * 0.25f, h - flameH * 0.38f,
                baseCenterX + baseHalfW, h + 4f,
            )
            wispPath.close()

            val alpha = if (i % 2 == 0) 0.11f else 0.08f
            drawPath(
                path = wispPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        CS_AMBER.copy(alpha = alpha * 0.75f),
                        CS_EMBER.copy(alpha = alpha * 1.25f),
                    ),
                    startY = tipY,
                    endY = h,
                ),
            )
        }

        // 4. Rising drifting ember sparks (1.5dp – 3.5dp, smooth fade-out)
        for (i in embers.indices) {
            val p = embers[i]
            val swayX = sin(t * p.swayFreq + p.phase) * p.swayAmp
            val cx = ((p.xNorm + swayX).coerceIn(-0.02f, 1.02f)) * w
            val cy = p.yNorm * h

            // Fade smoothly in near bottom (yNorm > 0.88) and fade out cleanly near top
            val bottomFade = ((1.03f - p.yNorm) / 0.15f).coerceIn(0f, 1f)
            val topFade = (p.yNorm / 0.55f).coerceIn(0f, 1f)
            val flicker = 0.72f + 0.28f * sin(t * 3.8f + p.phase)
            val sparkAlpha = (bottomFade * topFade * flicker * 0.72f).coerceIn(0f, 0.85f)
            if (sparkAlpha <= 0.02f) continue

            val radiusPx = p.radiusDp.dp.toPx()
            val sparkColor = Color(
                red = 1.0f,
                green = 0.38f + p.hueMix * 0.42f, // #FF61xx -> #FFCCxx
                blue = 0.06f + p.hueMix * 0.10f,
                alpha = sparkAlpha,
            )
            // Soft outer halo
            drawCircle(
                color = sparkColor.copy(alpha = sparkAlpha * 0.28f),
                radius = radiusPx * 2.2f,
                center = Offset(cx, cy),
            )
            // Bright spark core
            drawCircle(
                color = sparkColor,
                radius = radiusPx,
                center = Offset(cx, cy),
            )
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// TOP BAR (single crisp non-overlapping row on smartboards/tablets/landscape)
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun ComebackTopBar(
    isWide: Boolean,
    boardCount: Int,
    searchQuery: String,
    isMutating: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onNewSubjectClick: () -> Unit,
    onQuickUntitledClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CS_SURFACE.copy(alpha = 0.92f),
        modifier = Modifier
            .fillMaxWidth()
            .emberGlowBorder(
                cornerRadius = 16.dp,
                borderAlpha = 0.36f,
                glowAlpha = 0.14f,
            ),
    ) {
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BrandLogoAndBoardCount(boardCount = boardCount)

                // Center: properly padded search bar
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 160.dp, max = 460.dp)
                        .padding(horizontal = 4.dp),
                )

                // Right actions
                NewSubjectButton(enabled = !isMutating, onClick = onNewSubjectClick)
                QuickUntitledButton(enabled = !isMutating, onClick = onQuickUntitledClick)
                AboutRingButton(onClick = onAboutClick)
            }
        } else {
            // Compact portrait-phone fallback so nothing ever clips or overlaps.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandLogoAndBoardCount(boardCount = boardCount)
                    Spacer(modifier = Modifier.weight(1f))
                    AboutRingButton(onClick = onAboutClick)
                }
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NewSubjectButton(
                        enabled = !isMutating,
                        onClick = onNewSubjectClick,
                        modifier = Modifier.weight(1f),
                    )
                    QuickUntitledButton(
                        enabled = !isMutating,
                        onClick = onQuickUntitledClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandLogoAndBoardCount(boardCount: Int) {
    val countLabel = if (boardCount == 1) "1 board" else "$boardCount boards"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Signature logo: flame K + blocky white 'azhdyy' on fully transparent background.
        Image(
            painter = painterResource(id = R.drawable.ic_kazhdyy_signature),
            contentDescription = "Kazhdyy",
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(28.dp),
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = CS_SURFACE_ELEVATED,
            border = BorderStroke(1.dp, CS_BORDER_STRONG),
            modifier = Modifier.wrapContentWidth(),
        ) {
            Text(
                text = countLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = CS_TEXT_SOFT,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun SearchBarField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CS_SURFACE_INSET,
        modifier = modifier
            .height(40.dp)
            .emberGlowBorder(
                cornerRadius = 10.dp,
                borderAlpha = if (query.isNotEmpty()) 0.55f else 0.24f,
                glowAlpha = if (query.isNotEmpty()) 0.16f else 0.07f,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = CS_TEXT_MUTED,
                modifier = Modifier.size(18.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search subjects...",
                        fontSize = 13.5.sp,
                        color = CS_TEXT_MUTED,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = CS_TEXT, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(CS_EMBER),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {}),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = CS_TEXT_MUTED,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") },
                )
            }
        }
    }
}

@Composable
private fun NewSubjectButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CS_EMBER,
        modifier = modifier
            .wrapContentWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = CS_ON_EMBER,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "New Subject",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = CS_ON_EMBER,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun QuickUntitledButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CS_SURFACE_ELEVATED,
        border = BorderStroke(1.dp, CS_BORDER_STRONG),
        modifier = modifier
            .wrapContentWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Quick Untitled",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = CS_TEXT,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun AboutRingButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_about_ring),
            contentDescription = "About Kazhdyy",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(30.dp),
        )
    }
}

// ════════════════════════════════════════════════════════════════════════════
// FILTER PILLS ROW (full-width, wrapContentWidth, never clipped)
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun ComebackFilterRow(
    activeFilter: HomeBoardFilter,
    boardCountLabel: String,
    onFilterSelected: (HomeBoardFilter) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (filter in HomeBoardFilter.entries) {
                val active = activeFilter == filter
                val bg by animateColorAsState(
                    targetValue = if (active) CS_EMBER.copy(alpha = 0.16f) else CS_SURFACE.copy(alpha = 0.78f),
                    animationSpec = tween(160),
                    label = "pillBg",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (active) CS_EMBER.copy(alpha = 0.75f) else CS_BORDER,
                    animationSpec = tween(160),
                    label = "pillBorder",
                )
                val textColor by animateColorAsState(
                    targetValue = if (active) CS_TEXT else CS_TEXT_SOFT,
                    animationSpec = tween(160),
                    label = "pillText",
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = bg,
                    border = if (active) null else BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .wrapContentWidth()
                        .height(34.dp)
                        .then(
                            if (active) {
                                Modifier.emberGlowBorder(
                                    cornerRadius = 999.dp,
                                    borderAlpha = 0.85f,
                                    glowAlpha = 0.22f,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onFilterSelected(filter) },
                ) {
                    Box(
                        modifier = Modifier
                            .wrapContentWidth()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            style = if (active) {
                                TextStyle(shadow = textGlow(CS_EMBER, alpha = 0.65f, blurRadius = 10f))
                            } else {
                                TextStyle.Default
                            },
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = boardCountLabel,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = CS_TEXT_MUTED,
            maxLines = 1,
            softWrap = false,
        )
    }
}

// ════════════════════════════════════════════════════════════════════════════
// SUBJECT BOARD CARD (16:10 live stroke preview, crisp 1dp border, 3-dot menu)
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun SubjectBoardCard(
    board: BoardSummary,
    previewStrokes: List<StrokeData>,
    entranceIndex: Int = 0,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onChangeDotColor: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "boardCardScale",
    )
    val glowStrength by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(140),
        label = "boardCardGlow",
    )

    // Staggered GPU-only entrance (fade + 12.dp upward float, ~35ms stagger capped at 10 cards).
    val density = LocalDensity.current
    val initialOffsetPx = with(density) { 12.dp.toPx() }
    val entranceProgress = remember(board.id) { Animatable(0f) }
    LaunchedEffect(board.id) {
        delay((entranceIndex.coerceAtMost(10) * 35L))
        entranceProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.84f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val dotColor = remember(board.dotColorHex) { parseDotColor(board.dotColorHex) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CS_SURFACE.copy(alpha = 0.94f),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = entranceProgress.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * initialOffsetPx
                scaleX = scale
                scaleY = scale
            }
            .emberGlowBorder(
                cornerRadius = 16.dp,
                borderAlpha = 0.28f + glowStrength * 0.57f,
                glowAlpha = 0.10f + glowStrength * 0.22f,
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onOpen,
            ),
    ) {
        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(CS_SURFACE_INSET),
            ) {
                StrokeMiniPreviewCanvas(
                    strokes = previewStrokes,
                    modifier = Modifier.fillMaxSize(),
                )
                if (board.isStarred) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0A0D13).copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, CS_AMBER.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(26.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Starred",
                                tint = CS_AMBER,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                Surface(
                    color = Color(0xFF0A0D13).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, CS_BORDER),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                ) {
                    val pageLabel = if (board.pageCount == 1) "1p" else "${board.pageCount}p"
                    val badgeText = when {
                        board.totalStrokeCount == 1 -> "$pageLabel • 1 stroke"
                        board.totalStrokeCount > 1 -> "$pageLabel • ${board.totalStrokeCount} strokes"
                        else -> pageLabel
                    }
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = CS_TEXT_MUTED,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            TornPaperDivider(
                seedKey = board.id,
                topColor = CS_SURFACE_INSET,
                bottomColor = CS_SURFACE.copy(alpha = 0.94f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp),
            )

            Spacer(modifier = Modifier.height(5.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .drawBehind {
                                    drawCircle(
                                        color = dotColor.copy(alpha = 0.42f),
                                        radius = size.minDimension * 0.95f,
                                    )
                                }
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = board.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CS_TEXT,
                            style = TextStyle(
                                shadow = textGlow(
                                    color = dotColor,
                                    alpha = 0.34f,
                                    blurRadius = 8f,
                                ),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatUpdatedTimestamp(board.updatedAtMillis),
                        fontSize = 11.5.sp,
                        color = CS_TEXT_MUTED,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Board options",
                            tint = CS_TEXT_MUTED,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier
                            .background(CS_SURFACE_ELEVATED)
                            .border(1.dp, CS_BORDER_STRONG, RoundedCornerShape(8.dp)),
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (board.isStarred) "Unstar" else "Star",
                                    color = CS_TEXT,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (board.isStarred) CS_AMBER else CS_TEXT_MUTED,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleStar()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Rename", color = CS_TEXT) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = CS_TEXT_MUTED,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Dot Color", color = CS_TEXT) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .drawBehind {
                                            drawCircle(
                                                color = dotColor.copy(alpha = 0.40f),
                                                radius = size.minDimension * 0.72f,
                                            )
                                        }
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onChangeDotColor()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = Color(0xFFF87171)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = Color(0xFFF87171),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// PROCEDURAL TORN-PAPER DIVIDER (seeded per board id, zero bitmap overhead)
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun TornPaperDivider(
    seedKey: String,
    topColor: Color,
    bottomColor: Color,
    modifier: Modifier = Modifier,
) {
    val points = remember(seedKey) {
        val rng = Random(seedKey.hashCode().toLong() xor 0x5A3C91L)
        val segments = 32
        List(segments + 1) { idx ->
            val xNorm = idx.toFloat() / segments.toFloat()
            val yNorm = when {
                idx == 0 || idx == segments -> 0.50f
                idx % 2 == 0 -> 0.14f + rng.nextFloat() * 0.20f // crisp upper peak
                else -> 0.64f + rng.nextFloat() * 0.24f // crisp lower valley (~2–3.dp variance)
            }
            xNorm to yNorm
        }
    }
    val tearPath = remember { Path() }
    val fillPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Upper inset backing
        drawRect(color = topColor)

        tearPath.reset()
        fillPath.reset()
        points.forEachIndexed { idx, (xn, yn) ->
            val px = xn * w
            val py = yn * h
            if (idx == 0) {
                tearPath.moveTo(px, py)
                fillPath.moveTo(px, py)
            } else {
                tearPath.lineTo(px, py)
                fillPath.lineTo(px, py)
            }
        }
        fillPath.lineTo(w, h + 1f)
        fillPath.lineTo(0f, h + 1f)
        fillPath.close()

        // Lower card surface fills cleanly up to the torn edge
        drawPath(path = fillPath, color = bottomColor)

        // Subtle dark tear ridge beneath the paper edge
        drawPath(
            path = tearPath,
            color = Color.Black.copy(alpha = 0.55f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Faint theme-matching ember/amber highlight along the torn crest
        drawPath(
            path = tearPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    CS_EMBER.copy(alpha = 0.62f),
                    CS_AMBER.copy(alpha = 0.72f),
                    Color.White.copy(alpha = 0.36f),
                    CS_EMBER.copy(alpha = 0.58f),
                ),
            ),
            style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

// ════════════════════════════════════════════════════════════════════════════
// FLOATING COLLAPSIBLE BOTTOM-RIGHT POP-UP CARD (Google Drive style)
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun CollapsibleBoardsWidget(
    expanded: Boolean,
    quote: DailyQuote?,
    quoteStatus: String?,
    isFetching: Boolean,
    onToggleExpanded: () -> Unit,
    onRefreshQuote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = expanded,
        transitionSpec = {
            if (targetState) {
                (scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) + fadeIn(tween(180))) togetherWith
                    (scaleOut(targetScale = 0.95f, animationSpec = tween(120)) + fadeOut(tween(120)))
            } else {
                (scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(
                        dampingRatio = 0.80f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) + fadeIn(tween(150))) togetherWith
                    (scaleOut(targetScale = 0.92f, animationSpec = tween(140)) + fadeOut(tween(140)))
            }
        },
        label = "floatingBoardsWidget",
        modifier = modifier,
    ) { isOpen ->
        if (!isOpen) {
            // Minimized compact pill (default) — never blocks cards underneath
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CS_SURFACE.copy(alpha = 0.95f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .wrapContentWidth()
                    .height(40.dp)
                    .emberGlowBorder(
                        cornerRadius = 999.dp,
                        borderAlpha = 0.72f,
                        glowAlpha = 0.22f,
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleExpanded),
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_kazhdyy_flame_k),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "CLASS X-C • 90%+",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CS_TEXT,
                        letterSpacing = 0.4.sp,
                        style = TextStyle(
                            shadow = textGlow(CS_AMBER, alpha = 0.52f, blurRadius = 10f),
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Expand widget",
                        tint = CS_AMBER,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            // Expanded floating card (~300.dp wide)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CS_SURFACE.copy(alpha = 0.96f),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(300.dp)
                    .emberGlowBorder(
                        cornerRadius = 16.dp,
                        borderAlpha = 0.60f,
                        glowAlpha = 0.20f,
                    ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CS_SURFACE_ELEVATED.copy(alpha = 0.9f))
                            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_kazhdyy_flame_k),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CLASS X-C",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CS_TEXT,
                                letterSpacing = 0.8.sp,
                                style = TextStyle(
                                    shadow = textGlow(CS_AMBER, alpha = 0.48f, blurRadius = 9f),
                                ),
                            )
                            Text(
                                text = "Comeback Season 2026-27",
                                fontSize = 10.5.sp,
                                color = CS_TEXT_MUTED,
                            )
                        }
                        IconButton(
                            onClick = onToggleExpanded,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Minimize widget",
                                tint = CS_TEXT_SOFT,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = CS_BORDER)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Ember goal badge
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CS_EMBER.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CS_EMBER.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "90%+ IN BOARDS",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CS_EMBER_SOFT,
                                    letterSpacing = 0.5.sp,
                                    style = TextStyle(
                                        shadow = textGlow(CS_EMBER, alpha = 0.58f, blurRadius = 11f),
                                    ),
                                )
                                Text(
                                    text = "GOAL",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CS_AMBER,
                                    letterSpacing = 0.9.sp,
                                )
                            }
                        }

                        // Daily quote section
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "DAILY QUOTE",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CS_AMBER,
                                    letterSpacing = 1.0.sp,
                                )
                                IconButton(
                                    onClick = onRefreshQuote,
                                    enabled = !isFetching,
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    if (isFetching) {
                                        CircularProgressIndicator(
                                            color = CS_AMBER,
                                            strokeWidth = 1.5.dp,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh quote",
                                            tint = CS_TEXT_MUTED,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }

                            val currentQuote = quote
                            if (currentQuote != null) {
                                Text(
                                    text = "\"${currentQuote.text}\"",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        fontStyle = FontStyle.Italic,
                                    ),
                                    color = CS_TEXT,
                                )
                                Text(
                                    text = "— ${currentQuote.author}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CS_AMBER,
                                )
                            } else {
                                Text(
                                    text = "Loading daily quote...",
                                    fontSize = 12.sp,
                                    color = CS_TEXT_MUTED,
                                )
                            }
                            quoteStatus?.let { status ->
                                Text(
                                    text = status,
                                    fontSize = 11.sp,
                                    color = CS_TEXT_MUTED,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// EMPTY STATE
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun ComebackEmptyState(
    onQuickUntitledClick: () -> Unit,
    onNewSubjectClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CS_SURFACE.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, CS_BORDER_STRONG),
            modifier = Modifier.widthIn(max = 460.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_kazhdyy_signature),
                    contentDescription = "Kazhdyy",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(42.dp)
                        .alpha(0.95f),
                )
                Text(
                    text = "NO WHITEBOARDS YET",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        shadow = textGlow(CS_EMBER, alpha = 0.48f, blurRadius = 12f),
                    ),
                    color = CS_TEXT,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Create your first subject board — every stroke saves automatically every 10 seconds.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CS_TEXT_SOFT,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickUntitledButton(enabled = true, onClick = onQuickUntitledClick)
                    NewSubjectButton(enabled = true, onClick = onNewSubjectClick)
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// UPDATE / ABOUT / BOARD DIALOGS
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun UpdateNotificationCard(
    update: AppUpdateInfo,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notesScroll = rememberScrollState()
    val currentLabel = displayVersionLabel()
    val targetLabel = AppUpdateChecker.formatVersionLabel(update.versionName)
    val formattedNotes = remember(update.releaseNotes) {
        formatReleaseNotes(update.releaseNotes)
    }

    var cachedApk by remember(update.versionName) {
        mutableStateOf(AppUpdateChecker.getCachedUpdateApk(context, update.versionName))
    }
    var isDownloading by remember(update.versionName) { mutableStateOf(false) }
    var downloadProgress by remember(update.versionName) { mutableIntStateOf(0) }
    var downloadError by remember(update.versionName) { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CS_UPDATE_BG.copy(alpha = 0.96f),
        shadowElevation = 14.dp,
        modifier = Modifier
            .widthIn(min = 280.dp, max = 340.dp)
            .fillMaxWidth()
            .emberGlowBorder(
                cornerRadius = 16.dp,
                borderAlpha = 0.64f,
                glowAlpha = 0.24f,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact macOS-style notification header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CS_SURFACE_ELEVATED.copy(alpha = 0.78f))
                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_about_ring),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "New Update Found",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CS_HEADING_WHITE,
                        style = TextStyle(
                            shadow = textGlow(CS_AMBER, alpha = 0.52f, blurRadius = 10f),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$currentLabel  →  $targetLabel",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = CS_AMBER,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (!isDownloading) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss update notification",
                            tint = CS_TEXT_MUTED,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = CS_BORDER)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (cachedApk != null) {
                        "Kazhdyy $targetLabel is downloaded and ready to install."
                    } else {
                        "Do you want to update to Kazhdyy $targetLabel?"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = CS_TEXT_SOFT,
                )

                if (update.releaseNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CS_SURFACE_INSET,
                        border = BorderStroke(1.dp, CS_BORDER),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                    ) {
                        Text(
                            text = formattedNotes,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 16.5.sp,
                            ),
                            color = CS_TEXT_SOFT,
                            modifier = Modifier
                                .verticalScroll(notesScroll)
                                .padding(10.dp),
                        )
                    }
                }

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                            color = CS_EMBER,
                            trackColor = CS_SURFACE_ELEVATED,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                        Text(
                            text = "Downloading… $downloadProgress%",
                            style = MaterialTheme.typography.labelSmall,
                            color = CS_AMBER,
                        )
                    }
                }

                downloadError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFCA5A5),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        enabled = !isDownloading,
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("No", color = CS_TEXT_MUTED, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        enabled = !isDownloading,
                        onClick = {
                            val existing = cachedApk
                            if (existing != null && existing.exists()) {
                                downloadError = null
                                scope.launch {
                                    AppUpdateChecker.installWithPackageInstaller(
                                        context = context,
                                        apkFile = existing,
                                        onError = { err -> downloadError = err },
                                    )
                                }
                                return@Button
                            }
                            isDownloading = true
                            downloadProgress = 0
                            downloadError = null
                            scope.launch {
                                val file = AppUpdateChecker.downloadApkWithProgress(
                                    context = context,
                                    update = update,
                                    onProgress = { progress -> downloadProgress = progress.percent },
                                )
                                isDownloading = false
                                if (file != null) {
                                    cachedApk = file
                                    AppUpdateChecker.installWithPackageInstaller(
                                        context = context,
                                        apkFile = file,
                                        onError = { err -> downloadError = err },
                                    )
                                } else {
                                    downloadError = "Download failed. Check your connection and try again."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CS_EMBER,
                            contentColor = CS_ON_EMBER,
                        ),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = when {
                                isDownloading -> "$downloadProgress%"
                                cachedApk != null -> "Install Now"
                                else -> "Yes"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutFloatingCard(
    onDismiss: () -> Unit,
    onUpdateFound: (AppUpdateInfo) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val versionLabel = displayVersionLabel()
    val isTestBuild = remember { AppUpdateChecker.isTestBuild(BuildConfig.VERSION_NAME) }

    var isChecking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusTone by remember { mutableIntStateOf(0) } // 0 = success/info, 1 = test notice, 2 = error
    var readyCachedUpdate by remember { mutableStateOf<Pair<String, File>?>(null) }

    LaunchedEffect(Unit) {
        readyCachedUpdate = withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            if (isTestBuild) {
                AppUpdateChecker.findCachedNewerTestApk(appCtx, BuildConfig.VERSION_NAME)
            } else {
                AppUpdateChecker.findCachedNewerApk(appCtx, BuildConfig.VERSION_NAME)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CS_SURFACE.copy(alpha = 0.98f),
        shadowElevation = 14.dp,
        modifier = Modifier
            .widthIn(min = 290.dp, max = 350.dp)
            .fillMaxWidth()
            .emberGlowBorder(
                cornerRadius = 18.dp,
                borderAlpha = 0.62f,
                glowAlpha = 0.22f,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card header (Google Drive-style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CS_SURFACE_ELEVATED.copy(alpha = 0.92f))
                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_about_ring),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = "About",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CS_TEXT,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close About",
                        tint = CS_TEXT_SOFT,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = CS_BORDER)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_kazhdyy_signature),
                    contentDescription = "Kazhdyy",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(34.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isTestBuild) "Kazhdyy TEST" else "Kazhdyy",
                    style = MaterialTheme.typography.titleMedium.copy(
                        shadow = textGlow(CS_EMBER, alpha = 0.52f, blurRadius = 12f),
                    ),
                    fontWeight = FontWeight.Bold,
                    color = CS_TEXT,
                )
                Spacer(modifier = Modifier.height(5.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = CS_EMBER.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CS_EMBER.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = versionLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CS_AMBER,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CS_SURFACE_INSET,
                    border = BorderStroke(1.dp, CS_BORDER),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "© Class X-C 2026-27",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = CS_TEXT,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Developed by Spandan Biswas",
                            style = MaterialTheme.typography.bodySmall,
                            color = CS_TEXT_SOFT,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Updates weekly",
                            style = MaterialTheme.typography.labelSmall,
                            color = CS_TEXT_MUTED,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        readyCachedUpdate?.let { (cachedVer, cachedFile) ->
                            val cachedLabel = AppUpdateChecker.formatVersionLabel(cachedVer)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CS_SURFACE_ELEVATED,
                                border = BorderStroke(1.dp, CS_EMBER.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Ready to restart ($cachedLabel)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CS_AMBER,
                                    )
                                    Button(
                                        onClick = {
                                            statusMessage = null
                                            scope.launch {
                                                AppUpdateChecker.installWithPackageInstaller(
                                                    context = context,
                                                    apkFile = cachedFile,
                                                    onError = { err ->
                                                        statusTone = 2
                                                        statusMessage = err
                                                    },
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CS_EMBER,
                                            contentColor = CS_ON_EMBER,
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text("Restart", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = CS_SURFACE_ELEVATED,
                            border = BorderStroke(
                                1.dp,
                                if (isChecking) CS_EMBER else CS_BORDER_STRONG,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(enabled = !isChecking) {
                                    isChecking = true
                                    statusMessage = null
                                    statusTone = 0
                                    scope.launch {
                                        when (val result = AppUpdateChecker.checkForUpdateResult(BuildConfig.VERSION_NAME)) {
                                            is UpdateCheckResult.UpdateAvailable -> {
                                                isChecking = false
                                                onUpdateFound(result.info)
                                            }
                                            is UpdateCheckResult.UpToDateTestBuild -> {
                                                isChecking = false
                                                statusTone = 1
                                                val publicNote = result.latestPublicTag
                                                    ?.let { "\nLatest public release: ${AppUpdateChecker.formatVersionLabel(it)}" }
                                                    .orEmpty()
                                                statusMessage =
                                                    "Test build ${AppUpdateChecker.formatVersionLabel(result.currentVersionName)} — no newer test prerelease found.$publicNote"
                                            }
                                            UpdateCheckResult.UpToDate -> {
                                                isChecking = false
                                                statusTone = 0
                                                statusMessage = "You're on the latest public release ($versionLabel)."
                                            }
                                            UpdateCheckResult.Error -> {
                                                isChecking = false
                                                statusTone = 2
                                                statusMessage = "Couldn't check for updates. Check your internet connection."
                                            }
                                        }
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isChecking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        color = CS_EMBER,
                                        strokeWidth = 1.8.dp,
                                    )
                                }
                                Text(
                                    text = if (isChecking) "Checking..." else "Check for Updates",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isChecking) CS_AMBER else CS_TEXT,
                                )
                            }
                        }

                        statusMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = when (statusTone) {
                                    2 -> Color(0xFFFCA5A5)
                                    1 -> CS_AMBER
                                    else -> Color(0xFF86EFAC)
                                },
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DotColorSwatchRow(
    selectedHex: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (option in SUBJECT_DOT_PALETTE) {
            val isSelected = selectedHex.equals(option.hex, ignoreCase = true)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .drawBehind {
                        if (isSelected) {
                            drawCircle(
                                color = option.color.copy(alpha = 0.36f),
                                radius = size.minDimension * 0.62f,
                            )
                            drawCircle(
                                color = option.color,
                                radius = size.minDimension * 0.50f,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }
                    .clip(CircleShape)
                    .clickable { onSelect(option.hex) },
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isSelected) 16.dp else 18.dp)
                        .clip(CircleShape)
                        .background(option.color)
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = if (isSelected) 0.70f else 0.18f),
                            shape = CircleShape,
                        ),
                )
            }
        }
    }
}

@Composable
private fun CreateBoardCard(
    onDismiss: () -> Unit,
    onConfirm: (customName: String?, dotColorHex: String) -> Unit,
) {
    var nameInput by remember { mutableStateOf("") }
    var selectedDotHex by remember { mutableStateOf(DEFAULT_BOARD_DOT_COLOR_HEX) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CS_SURFACE.copy(alpha = 0.98f),
        shadowElevation = 14.dp,
        modifier = Modifier
            .widthIn(min = 300.dp, max = 420.dp)
            .fillMaxWidth()
            .emberGlowBorder(
                cornerRadius = 18.dp,
                borderAlpha = 0.62f,
                glowAlpha = 0.22f,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CS_SURFACE_ELEVATED.copy(alpha = 0.92f))
                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = CS_EMBER,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "New Subject Whiteboard",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CS_TEXT,
                    style = TextStyle(
                        shadow = textGlow(CS_EMBER, alpha = 0.44f, blurRadius = 9f),
                    ),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = CS_TEXT_SOFT,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = CS_BORDER)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Name this board (or leave blank for \"$DEFAULT_BOARD_TITLE\").",
                    style = MaterialTheme.typography.bodySmall,
                    color = CS_TEXT_SOFT,
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    placeholder = { Text(DEFAULT_BOARD_TITLE, color = CS_TEXT_MUTED) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CS_EMBER,
                        unfocusedBorderColor = CS_BORDER_STRONG,
                        focusedTextColor = CS_TEXT,
                        unfocusedTextColor = CS_TEXT,
                        focusedContainerColor = CS_SURFACE_INSET,
                        unfocusedContainerColor = CS_SURFACE_INSET,
                        cursorColor = CS_EMBER,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        onConfirm(
                            nameInput,
                            if (nameInput.isBlank()) DEFAULT_BOARD_DOT_COLOR_HEX else selectedDotHex,
                        )
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (nameInput.isBlank()) {
                            "Subject Dot Color (blank defaults to Grey)"
                        } else {
                            "Subject Dot Color"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = CS_TEXT_MUTED,
                    )
                    DotColorSwatchRow(
                        selectedHex = selectedDotHex,
                        onSelect = { selectedDotHex = it },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = CS_TEXT_MUTED)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(
                                nameInput,
                                if (nameInput.isBlank()) DEFAULT_BOARD_DOT_COLOR_HEX else selectedDotHex,
                            )
                        },
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CS_EMBER,
                            contentColor = CS_ON_EMBER,
                        ),
                    ) {
                        Text("Create & Open", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DotColorPickerDialog(
    boardTitle: String,
    currentHex: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CS_SURFACE,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.emberGlowBorder(
            cornerRadius = 16.dp,
            borderAlpha = 0.52f,
            glowAlpha = 0.16f,
        ),
        titleContentColor = CS_TEXT,
        textContentColor = CS_TEXT_SOFT,
        title = {
            Text(
                text = "Dot Color",
                style = MaterialTheme.typography.titleMedium.copy(
                    shadow = textGlow(CS_AMBER, alpha = 0.42f, blurRadius = 9f),
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose a dot color for \"$boardTitle\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = CS_TEXT_SOFT,
                )
                DotColorSwatchRow(
                    selectedHex = currentHex,
                    onSelect = onSelect,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = CS_AMBER, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
private fun RenameBoardDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var nameInput by remember(currentTitle) { mutableStateOf(currentTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CS_SURFACE,
        titleContentColor = CS_TEXT,
        textContentColor = CS_TEXT_SOFT,
        title = { Text("Rename Whiteboard") },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = { Text(DEFAULT_BOARD_TITLE, color = CS_TEXT_MUTED) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CS_EMBER,
                    unfocusedBorderColor = CS_BORDER_STRONG,
                    focusedTextColor = CS_TEXT,
                    unfocusedTextColor = CS_TEXT,
                    focusedContainerColor = CS_SURFACE_INSET,
                    unfocusedContainerColor = CS_SURFACE_INSET,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm(nameInput) }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput) },
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CS_EMBER,
                    contentColor = CS_ON_EMBER,
                ),
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CS_TEXT_MUTED)
            }
        },
    )
}

@Composable
private fun DeleteBoardConfirmDialog(
    boardTitle: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CS_SURFACE,
        titleContentColor = CS_TEXT,
        textContentColor = CS_TEXT_SOFT,
        title = { Text("Delete Whiteboard?") },
        text = {
            Text("Permanently remove \"$boardTitle\" and its saved board file from this device.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KazhdyyTokens.Danger,
                    contentColor = Color(0xFF2A0606),
                ),
            ) {
                Text("Delete", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CS_TEXT_MUTED)
            }
        },
    )
}

private fun formatUpdatedTimestamp(updatedAtMillis: Long): String {
    if (updatedAtMillis <= 0L) return "Just now"
    val diffMs = (System.currentTimeMillis() - updatedAtMillis).coerceAtLeast(0L)
    if (diffMs < 60_000L) return "Just now"
    val fmt = SimpleDateFormat("d MMM • h:mm a", Locale.getDefault())
    return fmt.format(Date(updatedAtMillis))
        .lowercase(Locale.getDefault())
        .replaceFirstChar { it.uppercase() }
}

// ════════════════════════════════════════════════════════════════════════════
// DAILY QUOTE (JSON fetch + local cache + offline fallback)
// ════════════════════════════════════════════════════════════════════════════

private data class DailyQuote(
    val text: String,
    val author: String,
    val offline: Boolean = false,
)

private fun dayIndex(): Int {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return (cal.timeInMillis / 86_400_000L).toInt()
}

private fun loadCachedQuote(context: Context): DailyQuote? {
    val file = File(context.filesDir, "daily_quote.json")
    if (!file.exists()) return null
    return runCatching {
        val obj = JSONObject(file.readText())
        val text = obj.optString("text", "").trim()
        if (text.isEmpty()) return null
        DailyQuote(
            text = text,
            author = obj.optString("author", "Class X-C").ifBlank { "Class X-C" },
            offline = false,
        )
    }.getOrNull()
}

private fun saveCachedQuote(context: Context, quote: DailyQuote) {
    runCatching {
        val obj = JSONObject().apply {
            put("text", quote.text)
            put("author", quote.author)
        }
        val target = File(context.filesDir, "daily_quote.json")
        val tmp = File(context.filesDir, "daily_quote.json.tmp")
        tmp.writeText(obj.toString())
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }
}

private suspend fun fetchDailyQuote(): DailyQuote? = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL("https://raw.githubusercontent.com/SpandanBiswaz/Kazhdyy/main/site/quotes.json")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 5_000
            useCaches = false
            setRequestProperty("User-Agent", "Kazhdyy-Android/${BuildConfig.VERSION_NAME}")
        }
        if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
        val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("quotes") ?: return@withContext null
        if (arr.length() == 0) return@withContext null

        val todayDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        var matched: JSONObject? = null
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (item.optInt("day", -1) == todayDay) {
                matched = item
                break
            }
        }
        val selected = matched ?: arr.optJSONObject(dayIndex() % arr.length()) ?: return@withContext null
        val text = selected.optString("text", "").trim()
        val author = selected.optString("author", "Class X-C").trim().ifEmpty { "Class X-C" }
        if (text.isEmpty()) return@withContext null
        DailyQuote(text = text, author = author)
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}
