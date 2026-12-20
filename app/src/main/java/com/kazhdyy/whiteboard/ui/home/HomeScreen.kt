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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val SUBJECT_DOT_COLORS = listOf(
    Color(0xFF3B82F6), // Cobalt
    Color(0xFF22D3EE), // Cyan
    Color(0xFF22C55E), // Green
    Color(0xFFA855F7), // Purple
    Color(0xFFF97316), // Orange
    Color(0xFFEC4899), // Pink
)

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
    var showCreateDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var manualUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var renameTarget by remember { mutableStateOf<BoardSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<BoardSummary?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onDismissError()
        }
    }

    val visibleBoards = uiState.visibleBoards

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0D11)),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Image(
                painter = painterResource(id = R.drawable.home_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.65f),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B0D11).copy(alpha = 0.45f)),
            )

            SubtleDarkBackdrop(modifier = Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            ) {
                // Floating dark header bar (exact match to home screen proposal)
                HomeProposalHeaderBar(
                    boardCount = uiState.boards.size,
                    searchQuery = uiState.searchQuery,
                    isMutating = uiState.isMutating,
                    onSearchQueryChange = onSearchQueryChange,
                    onAboutClick = { showAboutDialog = true },
                    onQuickUntitledClick = { onCreateBoard(null) },
                    onNewNamedClick = { showCreateDialog = true },
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Filter segmented pill: All | Recent | Starred
                HomeFilterTabsRow(
                    activeFilter = uiState.activeFilter,
                    onFilterSelected = onFilterChange,
                )

                Spacer(modifier = Modifier.height(16.dp))

                val viewPhase = when {
                    uiState.isLoading -> 0
                    uiState.boards.isEmpty() -> 1
                    visibleBoards.isEmpty() -> 2
                    else -> 3
                }

                AnimatedContent(
                    targetState = viewPhase,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "hubState",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { phase ->
                    when (phase) {
                        0 -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    color = KazhdyyTokens.TextPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }

                        1 -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyHubState(
                                    onQuickUntitledClick = { onCreateBoard(null) },
                                    onNamedCreateClick = { showCreateDialog = true },
                                )
                            }
                        }

                        2 -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (uiState.activeFilter == HomeBoardFilter.STARRED) {
                                        "No starred boards yet"
                                    } else {
                                        "No matching subjects found"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = KazhdyyTokens.TextSecondary,
                                )
                            }
                        }

                        else -> {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 232.dp),
                                contentPadding = PaddingValues(bottom = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(
                                    items = visibleBoards,
                                    key = { it.id },
                                ) { board ->
                                    SubjectBoardCard(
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
                        "Kazhdyy v${update.versionName} is downloaded and ready to install."
                    } else {
                        "Do you want to update to Kazhdyy v${update.versionName}?"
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
private fun SubtleDarkBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF3B82F6).copy(alpha = 0.06f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.5f, 0f),
                radius = maxOf(size.width, size.height) * 0.6f,
            ),
        )
    }
}

@Composable
private fun HomeProposalHeaderBar(
    boardCount: Int,
    searchQuery: String,
    isMutating: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onAboutClick: () -> Unit,
    onQuickUntitledClick: () -> Unit,
    onNewNamedClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0C0E13),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left: Logo + Kazhdyy + board count pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_kazhdyy_k_glyph),
                        contentDescription = "Kazhdyy Logo",
                        colorFilter = ColorFilter.tint(Color(0xFF60A5FA)),
                        modifier = Modifier.size(28.dp),
                    )
                }
                Text(
                    text = "Kazhdyy",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    letterSpacing = (-0.3).sp,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF171A22),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Text(
                        text = if (boardCount == 1) "1 board" else "$boardCount boards",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = KazhdyyTokens.TextSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }

            // Center: Search bar ("Search subjects...")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFF0A0C10),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .height(36.dp),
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
                            tint = KazhdyyTokens.TextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search subjects...",
                                    fontSize = 13.sp,
                                    color = KazhdyyTokens.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 13.sp,
                                ),
                                cursorBrush = SolidColor(KazhdyyTokens.AccentCobaltSoft),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // Right: About button + Quick Untitled + New Board
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFF101319),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onAboutClick),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "About",
                            tint = KazhdyyTokens.TextSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFF101319),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = !isMutating, onClick = onQuickUntitledClick),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 13.dp),
                    ) {
                        Text(
                            text = "Quick Untitled",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = KazhdyyTokens.AccentCobalt,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = !isMutating, onClick = onNewNamedClick),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "New Board",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeFilterTabsRow(
    activeFilter: HomeBoardFilter,
    onFilterSelected: (HomeBoardFilter) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0C0E13),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (filter in HomeBoardFilter.entries) {
                val active = activeFilter == filter
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (active) Color(0xFF1E222D) else Color.Transparent,
                    border = if (active) BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)) else null,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable { onFilterSelected(filter) },
                ) {
                    Text(
                        text = filter.label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) Color.White else KazhdyyTokens.TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectBoardCard(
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
        targetValue = if (isPressed) 0.975f else 1f,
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
            .scale(cardScale)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onOpen,
            ),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0E1016),
        border = BorderStroke(
            0.5.dp,
            if (isPressed) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
        ),
    ) {
        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            // Top Preview Canvas with live miniature strokes + dot grid
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10.5f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(Color(0xFF10131A))
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.06f),
                        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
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
                        tint = Color(0xFFFACC15),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(16.dp),
                    )
                }

                // Bottom-right badge: "2p • 93 strokes"
                Surface(
                    color = Color(0xFF0A0B0F).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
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
                        color = KazhdyyTokens.TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 13.dp, end = 6.dp),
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
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatUpdatedTimestamp(board.updatedAtMillis),
                        fontSize = 11.sp,
                        color = KazhdyyTokens.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Board options",
                            tint = KazhdyyTokens.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(Color(0xFF13161E)),
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (board.isStarred) "Unstar" else "Star",
                                    color = KazhdyyTokens.TextPrimary,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (board.isStarred) Color(0xFFFACC15) else KazhdyyTokens.TextSecondary,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleStar()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Rename", color = KazhdyyTokens.TextPrimary) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = KazhdyyTokens.TextSecondary,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = KazhdyyTokens.Danger) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = KazhdyyTokens.Danger,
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

    LaunchedEffect(Unit) {
        readyCachedUpdate = withContext(Dispatchers.IO) {
            AppUpdateChecker.findCachedNewerApk(context.applicationContext, BuildConfig.VERSION_NAME)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0C0E13),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_kazhdyy_k_glyph),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color(0xFF60A5FA)),
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "About",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF08090C),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "© Class X-C 2026-27",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Developed by Spandan Biswas",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KazhdyyTokens.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Updates weekly",
                            style = MaterialTheme.typography.bodySmall,
                            color = KazhdyyTokens.TextMuted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "v3.2",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = KazhdyyTokens.AccentCobaltSoft,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        readyCachedUpdate?.let { (cachedVer, cachedFile) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF131A27),
                                border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f)),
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

                Spacer(modifier = Modifier.height(12.dp))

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
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0C0E13),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.widthIn(max = 440.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF13161E),
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.size(48.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_kazhdyy_k_glyph),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color(0xFF60A5FA)),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(11.dp)
                        .alpha(0.9f),
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "Create your first subject board",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Every subject stays isolated on its own canvas with automatic 10-second saves.",
                style = MaterialTheme.typography.bodyMedium,
                color = KazhdyyTokens.TextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFF13161E),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onQuickUntitledClick),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                        Text(
                            text = "Start Untitled",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = KazhdyyTokens.AccentCobalt,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onNamedCreateClick),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 15.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "New Subject",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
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
