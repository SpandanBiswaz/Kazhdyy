package com.kazhdyy.whiteboard.ui.pdf

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kazhdyy.whiteboard.pdf.NcertCatalog
import com.kazhdyy.whiteboard.pdf.NcertChapter
import com.kazhdyy.whiteboard.pdf.NcertSubject
import com.kazhdyy.whiteboard.pdf.PdfLibraryManager
import com.kazhdyy.whiteboard.pdf.RecentLocalPdf
import kotlinx.coroutines.launch

private enum class ContentTab(val label: String) {
    NCERT("Class 10 NCERT"),
    DEVICE("Device PDFs"),
}

@Composable
fun ContentLibrarySheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenPdf: (sourceId: String, displayName: String, sourceUriOrPath: String) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val context = LocalContext.current
        val library = remember(context) { PdfLibraryManager(context.applicationContext) }
        val scope = rememberCoroutineScope()

        var activeTab by remember { mutableStateOf(ContentTab.NCERT) }
        var selectedSubject by remember { mutableStateOf(NcertSubject.MATHEMATICS) }
        var searchQuery by remember { mutableStateOf("") }
        var recentPdfs by remember { mutableStateOf<List<RecentLocalPdf>>(emptyList()) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        val downloadProgress = remember { mutableStateMapOf<String, Float>() }
        val cachedCodes = remember { mutableStateMapOf<String, Boolean>() }

        LaunchedEffect(visible) {
            if (visible) {
                recentPdfs = library.listRecentLocalPdfs()
                for (ch in NcertCatalog.chapters) {
                    cachedCodes[ch.code] = library.isNcertCached(ch.code)
                }
            }
        }

        val openDocumentLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    errorMessage = null
                    runCatching { library.importLocalDocument(uri) }
                        .onSuccess { entry ->
                            recentPdfs = library.listRecentLocalPdfs()
                            onOpenPdf("local:${entry.id}", entry.displayName, entry.sourceUriOrPath)
                            onDismiss()
                        }
                        .onFailure { err ->
                            errorMessage = err.message ?: "Unable to open selected PDF"
                        }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn() + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMedium,
                    ),
                ),
                exit = fadeOut() + scaleOut(targetScale = 0.96f),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF16181D),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
                    shadowElevation = 20.dp,
                    modifier = Modifier
                        .padding(20.dp)
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top SaaS Sheet Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "Content & Textbooks",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFF3F4F6),
                                )
                                Text(
                                    text = "Opens inside a movable window on the whiteboard",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8E96A4),
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Content Menu",
                                    tint = Color(0xFF9CA3AF),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.07f))

                        // Segmented Tab Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (tab in ContentTab.entries) {
                                val selected = activeTab == tab
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Color(0xFF232730) else Color.Transparent,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) Color(0xFF3B82F6).copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.08f),
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            errorMessage = null
                                            activeTab = tab
                                        },
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Color(0xFFF9FAFB) else Color(0xFF9CA3AF),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Button(
                                onClick = { openDocumentLauncher.launch(arrayOf("application/pdf")) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF2563EB),
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Device PDF",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        if (errorMessage != null) {
                            Surface(
                                color = Color(0xFF3B181C),
                                border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFCA5A5),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier.weight(1f),
                            label = "contentTabSwitch",
                        ) { tab ->
                            when (tab) {
                                ContentTab.NCERT -> {
                                    NcertBrowserSection(
                                        selectedSubject = selectedSubject,
                                        searchQuery = searchQuery,
                                        cachedCodes = cachedCodes,
                                        downloadProgress = downloadProgress,
                                        onSelectSubject = { selectedSubject = it },
                                        onSearchChange = { searchQuery = it },
                                        onChapterClick = { chapter ->
                                            if (downloadProgress.containsKey(chapter.code)) return@NcertBrowserSection
                                            errorMessage = null
                                            val file = library.ncertFileFor(chapter.code)
                                            if (library.isNcertCached(chapter.code)) {
                                                onOpenPdf(
                                                    "ncert:${chapter.code}",
                                                    "Ch ${chapter.chapterNumber}: ${chapter.title}",
                                                    file.absolutePath,
                                                )
                                                onDismiss()
                                            } else {
                                                scope.launch {
                                                    downloadProgress[chapter.code] = 0.02f
                                                    runCatching {
                                                        library.downloadNcertChapter(chapter) { progress ->
                                                            downloadProgress[chapter.code] = progress
                                                        }
                                                    }.onSuccess { downloaded ->
                                                        downloadProgress.remove(chapter.code)
                                                        cachedCodes[chapter.code] = true
                                                        onOpenPdf(
                                                            "ncert:${chapter.code}",
                                                            "Ch ${chapter.chapterNumber}: ${chapter.title}",
                                                            downloaded.absolutePath,
                                                        )
                                                        onDismiss()
                                                    }.onFailure { err ->
                                                        downloadProgress.remove(chapter.code)
                                                        errorMessage =
                                                            "Could not download ${chapter.code}.pdf (${err.message ?: "check connection"})."
                                                    }
                                                }
                                            }
                                        },
                                    )
                                }

                                ContentTab.DEVICE -> {
                                    DevicePdfSection(
                                        recentPdfs = recentPdfs,
                                        onPickPdf = {
                                            openDocumentLauncher.launch(arrayOf("application/pdf"))
                                        },
                                        onOpenRecent = { item ->
                                            onOpenPdf(
                                                "local:${item.id}",
                                                item.displayName,
                                                item.sourceUriOrPath,
                                            )
                                            onDismiss()
                                        },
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
private fun NcertBrowserSection(
    selectedSubject: NcertSubject,
    searchQuery: String,
    cachedCodes: Map<String, Boolean>,
    downloadProgress: Map<String, Float>,
    onSelectSubject: (NcertSubject) -> Unit,
    onSearchChange: (String) -> Unit,
    onChapterClick: (NcertChapter) -> Unit,
) {
    val filteredChapters = remember(selectedSubject, searchQuery) {
        val base = NcertCatalog.chaptersFor(selectedSubject)
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base else base.filter {
            it.title.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.chapterNumber.toString() == q
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (subject in NcertSubject.entries) {
                val selected = selectedSubject == subject
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) Color(0xFF1F2937) else Color(0xFF1C1F26),
                    border = BorderStroke(
                        1.dp,
                        if (selected) Color(0xFF3B82F6).copy(alpha = 0.5f)
                        else Color.White.copy(alpha = 0.06f),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectSubject(subject) },
                ) {
                    Text(
                        text = subject.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Color(0xFFF3F4F6) else Color(0xFF8E96A4),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        "Filter chapters...",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF6B7280),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color(0xFF6B7280),
                        modifier = Modifier.size(16.dp),
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF3B82F6),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                    focusedTextColor = Color(0xFFF3F4F6),
                    unfocusedTextColor = Color(0xFFF3F4F6),
                    focusedContainerColor = Color(0xFF121419),
                    unfocusedContainerColor = Color(0xFF121419),
                ),
                modifier = Modifier
                    .width(210.dp)
                    .height(46.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(filteredChapters, key = { it.code }) { chapter ->
                val isCached = cachedCodes[chapter.code] == true
                val progress = downloadProgress[chapter.code]

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1C1F26),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onChapterClick(chapter) },
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF252932),
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = chapter.chapterNumber.toString().padStart(2, '0'),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFD1D5DB),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chapter.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFF3F4F6),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = if (chapter.subtitle.isNotEmpty()) {
                                    "${chapter.subtitle} • ${chapter.code}.pdf"
                                } else {
                                    "${chapter.subject.label} • ${chapter.code}.pdf"
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF8E96A4),
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            if (progress != null) {
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF60A5FA),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCached) Color(0xFF172B23) else Color(0xFF232730),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isCached) Color(0xFF34D399).copy(alpha = 0.4f)
                                        else Color.White.copy(alpha = 0.08f),
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        if (isCached) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF34D399)),
                                            )
                                        }
                                        Text(
                                            text = if (isCached) "Open" else "Download",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isCached) Color(0xFFA7F3D0) else Color(0xFFE5E7EB),
                                        )
                                    }
                                }
                            }
                        }

                        if (progress != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0.05f, 1f) },
                                color = Color(0xFF3B82F6),
                                trackColor = Color(0xFF262A33),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicePdfSection(
    recentPdfs: List<RecentLocalPdf>,
    onPickPdf: () -> Unit,
    onOpenRecent: (RecentLocalPdf) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF1C1F26),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onPickPdf),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Browse Device Storage",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF3F4F6),
                    )
                    Text(
                        text = "Select any PDF from Downloads, Drive, or USB storage",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF8E96A4),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF2563EB),
                ) {
                    Text(
                        text = "Choose File",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }

        if (recentPdfs.isNotEmpty()) {
            Text(
                text = "Recent Device PDFs",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF8E96A4),
            )
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(recentPdfs, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1C1F26),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenRecent(item) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = item.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFF3F4F6),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF60A5FA),
                            )
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No recent device PDFs yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF6B7280),
                )
            }
        }
    }
}
