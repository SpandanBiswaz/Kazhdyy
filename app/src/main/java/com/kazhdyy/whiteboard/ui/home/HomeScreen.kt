package com.kazhdyy.whiteboard.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kazhdyy.whiteboard.BuildConfig
import com.kazhdyy.whiteboard.R
import com.kazhdyy.whiteboard.model.BoardSummary
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_TITLE
import com.kazhdyy.whiteboard.model.StrokeData
import com.kazhdyy.whiteboard.ui.board.StrokeMiniPreviewCanvas
import com.kazhdyy.whiteboard.ui.theme.KazhdyyTokens
import com.kazhdyy.whiteboard.update.AppUpdateChecker
import com.kazhdyy.whiteboard.update.AppUpdateInfo
import com.kazhdyy.whiteboard.update.UpdateCheckResult
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ── Comeback Season palette ──
private val CS_BASE = Color(0xFF111318)        // dark slate base
private val CS_PANEL = Color(0xFF161922)       // raised panel
private val CS_BORDER = Color.White.copy(alpha = 0.08f) // crisp thin translucent border
private val CS_BORDER_BRIGHT = Color.White.copy(alpha = 0.16f)
private val CS_EMBER = Color(0xFFF59E0B)       // warm ember glow accent
private val CS_EMBER_DIM = Color(0xFF9C4A0A)
private val CS_FLAME_CORE = Color(0xFFFFFAEA)
private val CS_FLAME_OUTER = Color(0xFFFF6B00).copy(alpha = 0.35f)
private val CS_TEXT = Color(0xFFF4F4F5)
private val CS_TEXT_SOFT = Color(0xFFC9D1DE)
private val CS_TEXT_MUTED = Color(0xFF8A93A5)
private val CS_ON_ACCENT = Color(0xFF0B0D11)

private val OFFLINE_QUOTES = listOf(
    Pair("Every board begins with a single stroke.", "Class X-C"),
    Pair("Write loud. Erase bold. Learn louder.", "Kazhdyy"),
    Pair("A clean page is a quiet mind waiting to speak.", "Spandan Biswas"),
    Pair("Flames of thought, ink of truth.", "Class 2026-27"),
    Pair("One subject, one canvas, infinite possibilities.", "Kazhdyy TEST"),
)

/**
 * Comeback Season Home Screen — dark slate + flames aesthetic.
 *
 * Kept API-compatible with [MainActivity]'s call site so the board navigation,
 * update flow, rename/delete/search/filter all keep working.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    availableUpdate: AppUpdateInfo? = null,
    onAcceptUpdate: (AppUpdateInfo) -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    onCreateBoard: (customName: String?) -> Unit,
    onOpenBoard: (boardId: String) -> Unit,
    onRenameBoard: (boardId: String, newTitle: String) -> Unit,
    onDeleteBoard: (boardId: String) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onFilterChange: (HomeBoardFilter) -> Unit = {},
    onToggleStarred: (boardId: String, currentlyStarred: Boolean) -> Unit = { _, _ -> },
    onDismissError: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var showCreateDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var manualUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var renameTarget by remember { mutableStateOf<BoardSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<BoardSummary?>(null) }
    var quote by remember { mutableStateOf<DailyQuote?>(null) }
    var quoteError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onDismissError()
        }
    }

    // Load the daily quote once when home is visible.
    LaunchedEffect(Unit) {
        scope.launch {
            val cached = loadCachedQuote(context)
            if (cached != null) {
                quote = cached
            }
            val fetched = fetchDailyQuote(context)
            if (fetched != null) {
                quote = fetched
                saveCachedQuote(context, fetched)
            } else if (cached == null) {
                quote = OFFLINE_QUOTES[dayIndex() % OFFLINE_QUOTES.size]
                    .let { DailyQuote(it.first, it.second, offline = true) }
                quoteError = "Offline — showing saved wisdom."
            }
        }
    }

    val visibleBoards = uiState.visibleBoards

    Box(modifier = Modifier.fillMaxSize()) {
        // ── Fire background animation (pauses when home leaves composition) ──
        ComebackFireBackground(
            modifier = Modifier.fillMaxSize(),
        )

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
                val showSidebar = maxWidth >= 760.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    // ── Header bar ──
                    ComebackHeaderBar(
                        boardCount = uiState.boards.size,
                        searchQuery = uiState.searchQuery,
                        isMutating = uiState.isMutating,
                        onSearchQueryChange = onSearchQueryChange,
                        onAboutClick = { showAboutDialog = true },
                        onQuickUntitledClick = { onCreateBoard(null) },
                        onNewNamedClick = { showCreateDialog = true },
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // ── Filter pills ──
                    ComebackFilterTabs(
                        activeFilter = uiState.activeFilter,
                        onFilterSelected = onFilterChange,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val viewPhase = when {
                        uiState.isLoading -> 0
                        uiState.boards.isEmpty() -> 1
                        visibleBoards.isEmpty() -> 2
                        else -> 3
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        // ── Main content (cards / empty) ──
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            AnimatedContent(
                                targetState = viewPhase,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "hubState",
                                modifier = Modifier.fillMaxWidth(),
                            ) { phase ->
                                when (phase) {
                                    0 -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(300.dp)
                                                .padding(top = 40.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CircularProgressIndicator(
                                                color = CS_EMBER,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(30.dp),
                                            )
                                        }
                                    }

                                    1 -> {
                                        ComebackEmptyState(
                                            onQuickUntitledClick = { onCreateBoard(null) },
                                            onNamedCreateClick = { showCreateDialog = true },
                                        )
                                    }

                                    2 -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(300.dp)
                                                .padding(top = 40.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (uiState.activeFilter == HomeBoardFilter.STARRED) {
                                                    "No starred subjects yet"
                                                } else {
                                                    "No matching subjects found"
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = CS_TEXT_MUTED,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }

                                    else -> {
                                        LazyVerticalGrid(
                                            columns = GridCells.Adaptive(minSize = 250.dp),
                                            contentPadding = PaddingValues(bottom = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            items(
                                                items = visibleBoards,
                                                key = { it.id },
                                            ) { board ->
                                                ComebackSubjectBoardCard(
                                                    board = board,
                                                    previewStrokes = uiState.previewStrokesByBoardId[board.id].orEmpty(),
                                                    onOpen = { onOpenBoard(board.id) },
                                                    onToggleStar = { onToggleStarred(board.id, board.isStarred) },
                                                    onRename = { renameTarget = board },
                                                    onDelete = { deleteTarget = board },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ── Right sidebar ──
                        if (showSidebar) {
                            Column(
                                modifier = Modifier
                                    .width(320.dp)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                ComebackSidebarHeader()
                                Spacer(modifier = Modifier.height(8.dp))
                                ComebackDailyQuoteWidget(
                                    quote = quote,
                                    quoteError = quoteError,
                                    onRetry = {
                                        scope.launch {
                                            val fetched = fetchDailyQuote(context)
                                            if (fetched != null) {
                                                quote = fetched
                                                quoteError = null
                                                saveCachedQuote(context, fetched)
                                            } else {
                                                quoteError = "Couldn't fetch quote — check your connection."
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showCreateDialog) {
            CreateBoardDialog(
                onDismiss = { showCreateDialog = false },
                onConfirm = { customName ->
                    showCreateDialog = false
                    onCreateBoard(customName)
                },
            )
        }

        if (showAboutDialog) {
            AboutDialog(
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

        val activeUpdatePrompt = manualUpdateInfo ?: availableUpdate
        activeUpdatePrompt?.let { update ->
            UpdateAvailableDialog(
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

// ════════════════════════════════════════════════════════════════════════════
// FIRE BACKGROUND — lightweight looping ember/flame ambient loop
// ════════════════════════════════════════════════════════════════════════════

private data class Ember(
    var x: Float,
    var y: Float,
    var size: Float,
    var life: Float,      // 0 -> 1 -> 0
    var speed: Float,
    var flicker: Float,
    var hueShift: Float,
)

@Composable
private fun ComebackFireBackground(modifier: Modifier = Modifier) {
    val embers = remember { mutableListOf<Ember>() }
    if (embers.isEmpty()) {
        val r = java.util.Random(42)
        val list = List(22) {
            Ember(
                x = r.nextFloat(),
                y = r.nextFloat(),
                size = 4f + r.nextFloat() * 10f,
                life = r.nextFloat(),
                speed = 0.5f + r.nextFloat() * 1.5f,
                flicker = r.nextFloat(),
                hueShift = r.nextFloat(),
            )
        }
        embers.addAll(list)
    }

    var time by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        var start = System.nanoTime()
        while (true) {
            val now = System.nanoTime()
            val dt = (now - start) / 1_000_000_000f
            start = now
            time += dt
            for (e in embers) {
                e.y -= e.speed * dt * 18f
                e.flicker += dt * 6f
                if (e.y < -0.15f) {
                    e.y = 1.15f
                    e.x = (e.x + 0.3f + (java.lang.Math.sin((time * e.hueShift).toDouble()) * 0.2).toFloat()).coerceIn(0f, 1f)
                    e.life = 0f
                }
                e.life = (e.life + dt * 0.9f).coerceIn(0f, 1f)
            }
            // ~15 fps — low CPU on smartboards
            delay(66L)
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Base slate
        drawRect(color = CS_BASE)

        // Distant embers layer (soft, slow)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    CS_EMBER_DIM.copy(alpha = 0.02f),
                    Color.Transparent,
                    CS_EMBER_DIM.copy(alpha = 0.02f),
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h * 0.6f),
            ),
            topLeft = Offset.Zero,
            size = Size(w, h * 0.6f),
        )

        for (e in embers) {
            val cx = e.x * w
            val cy = e.y * h
            val life = e.life
            val alpha = (1f - life) * 0.55f
            val size = e.size * (1f + 0.3f * kotlin.math.sin(e.flicker).toFloat())
            val color = Color(
                red = 1f,
                green = 0.55f + 0.25f * kotlin.math.sin((e.flicker + e.hueShift).toDouble()).toFloat(),
                blue = 0.15f,
                alpha = alpha.coerceIn(0f, 0.8f),
            )
            drawCircle(
                color = color,
                center = Offset(cx, cy),
                radius = size,
            )
        }

        // Occasional flame tongues near bottom edge
        val flameTime = time * 2f
        repeat(3) { i ->
            val fx = (0.12f + i.toFloat() * 0.35f + 0.06f * kotlin.math.sin(flameTime.toDouble() + i.toDouble()).toFloat()).coerceIn(0f, 1f) * w
            val baseY = h * 0.92f
            val flameH = 45f + 20f * kotlin.math.sin(flameTime.toDouble() * 1.3 + i.toDouble()).toFloat()
            drawArc(
                color = CS_FLAME_OUTER,
                topLeft = Offset(fx - 22f, baseY - flameH),
                size = Size(44f, flameH + 12f),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                style = Stroke(width = 3f),
            )
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// HEADER BAR
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun ComebackHeaderBar(
    boardCount: Int,
    searchQuery: String,
    isMutating: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onAboutClick: () -> Unit,
    onQuickUntitledClick: () -> Unit,
    onNewNamedClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CS_PANEL,
        border = BorderStroke(1.dp, CS_BORDER_BRIGHT),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left: K signature logo + Kazhdyy TEST
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier.size(34.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_kazhdyy_signature),
                        contentDescription = "Kazhdyy TEST logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Text(
                    text = "Kazhdyy TEST",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = CS_TEXT,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF1C212C),
                    border = BorderStroke(0.5.dp, CS_BORDER_BRIGHT),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (boardCount == 1) "1 subject" else "$boardCount subjects",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = CS_TEXT_MUTED,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Center/right: Search bar
            Box(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF0E1116),
                    border = BorderStroke(0.75.dp, CS_BORDER),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = CS_TEXT_MUTED,
                            modifier = Modifier.size(17.dp),
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search subjects…",
                                    fontSize = 13.5.sp,
                                    color = CS_TEXT_MUTED,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(color = CS_TEXT, fontSize = 13.5.sp),
                                cursorBrush = SolidColor(CS_EMBER),
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {}),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Menu
            IconButton(onClick = { /* menu reserved */ }, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Menu",
                    tint = CS_TEXT_SOFT,
                    modifier = Modifier.size(20.dp),
                )
            }

            // About (circular K ring logo)
            Surface(
                shape = CircleShape,
                color = Color(0xFF101319),
                border = BorderStroke(0.75.dp, CS_BORDER_BRIGHT),
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAboutClick),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_about_ring),
                        contentDescription = "About",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Quick Untitled
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF101319),
                border = BorderStroke(0.75.dp, CS_BORDER_BRIGHT),
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !isMutating, onClick = onQuickUntitledClick),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = "Quick Untitled",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = CS_TEXT,
                    )
                }
            }

            // New Subject
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CS_EMBER,
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !isMutating, onClick = onNewNamedClick),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = CS_ON_ACCENT,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "New Subject",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CS_ON_ACCENT,
                    )
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// FILTER PILLS
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun ComebackFilterTabs(
    activeFilter: HomeBoardFilter,
    onFilterSelected: (HomeBoardFilter) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CS_PANEL,
        border = BorderStroke(0.75.dp, CS_BORDER),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (filter in HomeBoardFilter.entries) {
                val active = activeFilter == filter
                val indicator = animateFloatAsState(targetValue = if (active) 1f else 0f)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(CS_EMBER, CS_EMBER_DIM),
                            ),
                            alpha = indicator.value,
                        )
                        .size(52.dp, 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (active) Color(0xFF1E2430) else Color.Transparent,
                        border = if (active) BorderStroke(0.75.dp, CS_EMBER.copy(alpha = 0.5f)) else null,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { onFilterSelected(filter) },
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) CS_TEXT else CS_TEXT_SOFT,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// SUBJECT BOARD CARD
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun ComebackSubjectBoardCard(
    board: BoardSummary,
    previewStrokes: List<StrokeData>,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cardInteraction = remember { MutableInteractionSource() }
    val isPressed by cardInteraction.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "cardScale",
    )

    val dotColor = if (board.title == DEFAULT_BOARD_TITLE) {
        Color(0xFF64748B)
    } else {
        SUBJECT_DOT_COLORS[abs(board.title.hashCode()) % SUBJECT_DOT_COLORS.size]
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
                        .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onOpen,
            ),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF161922),
        border = BorderStroke(
            0.75.dp,
            if (isPressed) Color.White.copy(alpha = 0.25f) else CS_BORDER,
        ),
    ) {
        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10.5f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(Color(0xFF0E1116))
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    ),
            ) {
                StrokeMiniPreviewCanvas(
                    strokes = previewStrokes,
                    modifier = Modifier.fillMaxSize(),
                )
                if (board.isStarred) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Starred",
                        tint = CS_EMBER,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(18.dp),
                    )
                }
                Surface(
                    color = Color(0xFF0A0B0F).copy(alpha = 0.88f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.5.dp, CS_BORDER_BRIGHT),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                ) {
                    val pageLabel = if (board.pageCount == 1) "1p" else "${board.pageCount}p"
                    val badgeText = if (board.totalStrokeCount > 0) {
                        "$pageLabel • ${board.totalStrokeCount} strokes"
                    } else {
                        pageLabel
                    }
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = CS_TEXT_MUTED,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = board.title,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CS_TEXT,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatUpdatedTimestamp(board.updatedAtMillis),
                        fontSize = 11.sp,
                        color = CS_TEXT_MUTED,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(32.dp),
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
                        modifier = Modifier.background(Color(0xFF161922)),
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (board.isStarred) "Unstar" else "Star",
                                    color = CS_TEXT,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (board.isStarred) CS_EMBER else CS_TEXT_MUTED,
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
// EMPTY STATE
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun ComebackEmptyState(
    onQuickUntitledClick: () -> Unit,
    onNamedCreateClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CS_PANEL,
        border = BorderStroke(0.75.dp, CS_BORDER_BRIGHT),
        modifier = Modifier
            .fillMaxWidth()
            .height(420.dp)
            .padding(top = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 34.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1C212C),
                border = BorderStroke(0.75.dp, CS_BORDER_BRIGHT),
                modifier = Modifier.size(56.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_kazhdyy_signature),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                        .alpha(0.9f),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "NO WHITEBOARDS YET!!",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                ),
                color = CS_TEXT,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Start your first subject — every board saves automatically every 10 seconds.",
                style = MaterialTheme.typography.bodyMedium,
                color = CS_TEXT_SOFT,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1C212C),
                    border = BorderStroke(0.75.dp, CS_BORDER_BRIGHT),
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onQuickUntitledClick),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                        Text(
                            text = "Quick Untitled",
                            style = MaterialTheme.typography.labelLarge,
                            color = CS_TEXT,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CS_EMBER,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onNamedCreateClick),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 15.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = CS_ON_ACCENT,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "New Subject",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = CS_ON_ACCENT,
                        )
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// RIGHT SIDEBAR — CLASS X-C header, boards card, daily quotes
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun ComebackSidebarHeader() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "CLASS X-C",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = CS_EMBER,
            letterSpacing = 1.2.sp,
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF1A1F2A),
            border = BorderStroke(0.75.dp, CS_EMBER.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "90%+ IN BOARDS",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = CS_TEXT,
                )
                Text(
                    text = "Average across all subjects this term",
                    fontSize = 11.5.sp,
                    color = CS_TEXT_MUTED,
                )
            }
        }
    }
}

@Composable
private fun ComebackDailyQuoteWidget(
    quote: DailyQuote?,
    quoteError: String?,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "DAILY QUOTE",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = CS_EMBER,
            letterSpacing = 1.1.sp,
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CS_PANEL,
            border = BorderStroke(0.75.dp, CS_BORDER_BRIGHT),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val q = quote
                if (q != null) {
                    Text(
                        text = "\"${q.text}\"",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontStyle = FontStyle.Italic,
                        ),
                        color = CS_TEXT,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "— ${q.author}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = CS_EMBER,
                    )
                }
                if (quoteError != null) {
                    Text(
                        text = quoteError,
                        fontSize = 11.5.sp,
                        color = Color(0xFFFCA5A5),
                    )
                }
                if (q == null && quoteError == null) {
                    CircularProgressIndicator(
                        color = CS_EMBER,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (q == null && quoteError != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF161922),
                        border = BorderStroke(0.5.dp, Color(0xFFFCA5A5).copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRetry),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Retry",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFFCA5A5),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════
// SUBJECT DOT COLORS
// ════════════════════════════════════════════════════════════════════════════

private val SUBJECT_DOT_COLORS = listOf(
    Color(0xFF3B82F6), // Cobalt
    Color(0xFF22D3EE), // Cyan
    Color(0xFF22C55E), // Green
    Color(0xFFA855F7), // Purple
    Color(0xFFF97316), // Orange
    Color(0xFFEC4899), // Pink
)

// ════════════════════════════════════════════════════════════════════════════
// UPDATE / ABOUT / DIALOGS (kept compatible, refreshed branding)
// ════════════════════════════════════════════════════════════════════════════

@Composable
private fun UpdateAvailableDialog(
    update: AppUpdateInfo,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notesScroll = rememberScrollState()
    val currentVersionClean = BuildConfig.VERSION_NAME.substringBefore('-')

    var cachedApk by remember(update.versionName) {
        mutableStateOf(AppUpdateChecker.getCachedUpdateApk(context, update.versionName))
    }
    var isDownloading by remember(update.versionName) { mutableStateOf(false) }
    var downloadProgress by remember(update.versionName) { mutableIntStateOf(0) }
    var downloadError by remember(update.versionName) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        containerColor = Color(0xFF13161D),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.border(
            width = 1.dp,
            color = Color.White.copy(alpha = 0.12f),
            shape = RoundedCornerShape(16.dp),
        ),
        title = {
            Text(
                text = "New Update Found (v${update.versionName})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (cachedApk != null) {
                        "Kazhdyy TEST v${update.versionName} is downloaded and ready to install."
                    } else {
                        "Do you want to update to Kazhdyy TEST v${update.versionName}?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE5E7EB),
                )
                Text(
                    text = "Current: v$currentVersionClean  →  Latest: v${update.versionName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF60A5FA),
                )
                if (update.releaseNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0B0D11),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                    ) {
                        Text(
                            text = update.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = KazhdyyTokens.TextSecondary,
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
                            color = Color(0xFF3B82F6),
                            trackColor = Color(0xFF1F2430),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                        Text(
                            text = "Downloading… $downloadProgress%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF93C5FD),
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
            }
        },
        confirmButton = {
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
                    containerColor = Color(0xFF3B82F6),
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = when {
                        isDownloading -> "$downloadProgress%"
                        cachedApk != null -> "Install Now"
                        else -> "Yes"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isDownloading,
                onClick = onDismiss,
            ) {
                Text("No", color = KazhdyyTokens.TextSecondary)
            }
        },
    )
}

@Composable
private fun AboutDialog(
    onDismiss: () -> Unit,
    onUpdateFound: (AppUpdateInfo) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val currentVersionClean = BuildConfig.VERSION_NAME.substringBefore('-')
    var isChecking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var readyCachedUpdate by remember { mutableStateOf<Pair<String, java.io.File>?>(null) }
    var readyCachedTest by remember { mutableStateOf<Pair<String, java.io.File>?>(null) }

    LaunchedEffect(Unit) {
        readyCachedUpdate = withContext(Dispatchers.IO) {
            AppUpdateChecker.findCachedNewerApk(context.applicationContext, BuildConfig.VERSION_NAME)
        }
        readyCachedTest = withContext(Dispatchers.IO) {
            AppUpdateChecker.findCachedNewerTestApk(context.applicationContext, BuildConfig.VERSION_NAME)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF13161D),
            border = BorderStroke(1.dp, CS_BORDER_BRIGHT),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_about_ring),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "About",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = CS_TEXT,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Kazhdyy TEST",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = CS_EMBER,
                )
                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0B0D11),
                    border = BorderStroke(0.75.dp, CS_BORDER),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "© Class X-C 2026-27",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = CS_TEXT,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Developed by Spandan Biswas",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CS_TEXT_SOFT,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Updates weekly",
                            style = MaterialTheme.typography.bodySmall,
                            color = CS_TEXT_MUTED,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "v1TEST",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = CS_EMBER,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        val ready = readyCachedTest ?: readyCachedUpdate
                        ready?.let { (cachedVer, cachedFile) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF131A27),
                                border = BorderStroke(1.dp, CS_EMBER.copy(alpha = 0.55f)),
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
                                        text = "Ready to restart (v$cachedVer)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF93C5FD),
                                    )
                                    Button(
                                        onClick = {
                                            statusMessage = null
                                            statusIsError = false
                                            scope.launch {
                                                AppUpdateChecker.installWithPackageInstaller(
                                                    context = context,
                                                    apkFile = cachedFile,
                                                    onError = { err ->
                                                        statusIsError = true
                                                        statusMessage = err
                                                    },
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF3B82F6),
                                            contentColor = Color.White,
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
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1C2029),
                            border = BorderStroke(
                                1.dp,
                                if (isChecking) Color(0xFF3B82F6) else Color(0xFF2D3342),
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !isChecking) {
                                    isChecking = true
                                    statusMessage = null
                                    statusIsError = false
                                    scope.launch {
                                        when (val result = AppUpdateChecker.checkForUpdateResult(BuildConfig.VERSION_NAME)) {
                                            is UpdateCheckResult.UpdateAvailable -> {
                                                isChecking = false
                                                onUpdateFound(result.info)
                                            }
                                            UpdateCheckResult.UpToDate -> {
                                                isChecking = false
                                                statusIsError = false
                                                statusMessage = "You're on the latest version (v$currentVersionClean)"
                                            }
                                            UpdateCheckResult.Error -> {
                                                isChecking = false
                                                statusIsError = true
                                                statusMessage = "Couldn't check for updates. Check your internet connection."
                                            }
                                        }
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isChecking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        color = Color(0xFF3B82F6),
                                        strokeWidth = 1.8.dp,
                                    )
                                }
                                Text(
                                    text = if (isChecking) "Checking..." else "Check for Updates",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isChecking) Color(0xFF93C5FD) else Color(0xFFF3F4F6),
                                )
                            }
                        }

                        statusMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (statusIsError) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                TextButton(onClick = onDismiss) {
                    Text("Close", color = KazhdyyTokens.AccentCobaltSoft)
                }
            }
        }
    }
}

@Composable
private fun EmptyHubState(
    onQuickUntitledClick: () -> Unit,
    onNamedCreateClick: () -> Unit,
) {
    ComebackEmptyState(
        onQuickUntitledClick = onQuickUntitledClick,
        onNamedCreateClick = onNamedCreateClick,
    )
}

@Composable
private fun CreateBoardDialog(
    onDismiss: () -> Unit,
    onConfirm: (customName: String?) -> Unit,
) {
    var nameInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1016),
        titleContentColor = Color.White,
        textContentColor = KazhdyyTokens.TextSecondary,
        title = { Text("New Subject Whiteboard") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Name this board (or leave blank for \"$DEFAULT_BOARD_TITLE\").",
                    style = MaterialTheme.typography.bodySmall,
                    color = KazhdyyTokens.TextSecondary,
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    placeholder = { Text(DEFAULT_BOARD_TITLE, color = KazhdyyTokens.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KazhdyyTokens.AccentCobalt,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.20f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color(0xFF08090C),
                        unfocusedContainerColor = Color(0xFF08090C),
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirm(nameInput) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput) },
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KazhdyyTokens.AccentCobalt,
                    contentColor = Color.White,
                ),
            ) {
                Text("Create & Open")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = KazhdyyTokens.TextSecondary)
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
        containerColor = Color(0xFF0E1016),
        titleContentColor = Color.White,
        textContentColor = KazhdyyTokens.TextSecondary,
        title = { Text("Rename Whiteboard") },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = { Text(DEFAULT_BOARD_TITLE, color = KazhdyyTokens.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = KazhdyyTokens.AccentCobalt,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.20f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0xFF08090C),
                    unfocusedContainerColor = Color(0xFF08090C),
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
                    containerColor = KazhdyyTokens.AccentCobalt,
                    contentColor = Color.White,
                ),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = KazhdyyTokens.TextSecondary)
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
        containerColor = Color(0xFF0E1016),
        titleContentColor = Color.White,
        textContentColor = KazhdyyTokens.TextSecondary,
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
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = KazhdyyTokens.TextSecondary)
            }
        },
    )
}

private fun formatUpdatedTimestamp(updatedAtMillis: Long): String {
    if (updatedAtMillis <= 0L) return "Just now"
    val now = Calendar.getInstance()
    val diffMs = (now.timeInMillis - updatedAtMillis).coerceAtLeast(0L)
    if (diffMs < 60_000L) return "Just now"
    val fmt = SimpleDateFormat("d MMM • h:mm a", Locale.getDefault())
    return fmt.format(Date(updatedAtMillis)).lowercase(Locale.getDefault())
        .replaceFirstChar { it.uppercase() }
}

// ════════════════════════════════════════════════════════════════════════════
// DAILY QUOTE MODEL & NETWORK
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

private fun loadCachedQuote(context: android.content.Context): DailyQuote? {
    val file = File(context.filesDir, "daily_quote.json")
    if (!file.exists()) return null
    return runCatching {
        val obj = org.json.JSONObject(file.readText())
        DailyQuote(
            text = obj.optString("text", ""),
            author = obj.optString("author", "Kazhdyy"),
            offline = false,
        )
    }.getOrNull()
}

private fun saveCachedQuote(context: android.content.Context, quote: DailyQuote) {
    runCatching {
        val obj = org.json.JSONObject().apply {
            put("text", quote.text)
            put("author", quote.author)
        }
        File(context.filesDir, "daily_quote.json").writeText(obj.toString())
    }
}

private suspend fun fetchDailyQuote(context: android.content.Context): DailyQuote? {
    return withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL("https://api.github.com/repos/SpandanBiswaz/Kazhdyy/contents/site/quotes.json")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Kazhdyy-Android/${BuildConfig.VERSION_NAME}")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val obj = org.json.JSONObject(body)
            val content = obj.optString("content", "")
            val decoded = java.util.Base64.getDecoder().decode(content)
            val json = String(decoded, java.nio.charset.StandardCharsets.UTF_8)
            val arr = org.json.JSONArray(json)
            val idx = dayIndex() % arr.length()
            val item = arr.optJSONObject(idx) ?: return@withContext null
            val text = item.optString("text", "").trim()
            val author = item.optString("author", "Class X-C").trim()
            if (text.isEmpty()) return@withContext null
            return@withContext DailyQuote(text = text, author = author)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
