package com.kazhdyy.whiteboard.ui.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kazhdyy.whiteboard.R
import com.kazhdyy.whiteboard.canvas.BoardShapePreset
import com.kazhdyy.whiteboard.canvas.PalmEraseSensitivity
import com.kazhdyy.whiteboard.data.UiSizePreset
import com.kazhdyy.whiteboard.model.BackgroundTemplate
import com.kazhdyy.whiteboard.ui.icons.KazhdyyIcons
import com.kazhdyy.whiteboard.ui.theme.KazhdyyTokens

private val BOARD_BG_COLORS = listOf(
    0xFF282B30L to "Slate",
    0xFF121212L to "Dark",
    0xFF000000L to "Black",
    0xFF0F291EL to "Chalkboard",
    0xFF0F172AL to "Navy",
    0xFFF8FAFC to "Paper",
)

private val FORMULA_SYMBOLS = listOf(
    "π", "θ", "α", "β", "Δ", "√", "∠", "⊥",
    "∥", "∴", "∵", "→", "⇌", "°", "±", "≈",
    "≤", "≥", "∞", "∑", "∫", "x²", "H₂O", "CO₂",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtraToolsSheet(
    visible: Boolean,
    dualModeEnabled: Boolean,
    lassoActive: Boolean,
    quickShapeEnabled: Boolean,
    scratchOutEnabled: Boolean,
    autoTextEnabled: Boolean,
    gesturesEnabled: Boolean,
    palmSensitivity: PalmEraseSensitivity,
    uiSizePreset: UiSizePreset,
    activeGeometryTools: Set<ActiveGeometryTool>,
    showCalculator: Boolean,
    showTimer: Boolean,
    hasActivePdf: Boolean,
    currentBgArgb: Long,
    currentTemplate: BackgroundTemplate,
    hasCustomBgImage: Boolean,
    onDismiss: () -> Unit,
    onToggleGeometryTool: (ActiveGeometryTool) -> Unit,
    onOpenGraphPlotter: (equation: String?) -> Unit,
    onToggleDualMode: () -> Unit,
    onActivateLasso: () -> Unit,
    onToggleQuickShape: (Boolean) -> Unit,
    onToggleScratchOut: (Boolean) -> Unit,
    onToggleAutoText: (Boolean) -> Unit,
    onToggleGestures: (Boolean) -> Unit,
    onChangePalmSensitivity: (PalmEraseSensitivity) -> Unit,
    onChangeUiSize: (UiSizePreset) -> Unit,
    onAddStudyTape: () -> Unit,
    onAddTextBox: (String) -> Unit,
    onInsertTable: (rows: Int, cols: Int) -> Unit,
    onInsertSymbol: (String) -> Unit,
    onInsertShape: (BoardShapePreset) -> Unit,
    onSnipPdfToBoard: () -> Unit,
    onSelectBgColor: (Long) -> Unit,
    onSelectTemplate: (BackgroundTemplate) -> Unit,
    onPickCustomBgImage: (android.net.Uri) -> Unit,
    onClearCustomBgImage: () -> Unit,
    onToggleCalculator: () -> Unit,
    onToggleTimer: () -> Unit,
    onExportPng: () -> Unit,
    onExportPdf: () -> Unit,
    onClearBoard: () -> Unit,
) {
    var showGraphDialog by remember { mutableStateOf(false) }
    var showTextDialog by remember { mutableStateOf(false) }
    var showTableDialog by remember { mutableStateOf(false) }
    var showSymbolsPanel by remember { mutableStateOf(false) }
    var showShapesPanel by remember { mutableStateOf(false) }
    var showBgPanel by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onPickCustomBgImage(uri)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(
                    animationSpec = tween(160, easing = FastOutSlowInEasing),
                ) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = tween(160, easing = FastOutSlowInEasing),
                ),
                exit = fadeOut(
                    animationSpec = tween(150, easing = FastOutSlowInEasing),
                ) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(150, easing = FastOutSlowInEasing),
                ),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF14171D).copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .padding(bottom = 84.dp)
                        .widthIn(max = 360.dp)
                        .heightIn(max = 320.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_extra_tools),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "Extra Tools",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KazhdyyTokens.TextPrimary,
                                )
                            }
                            IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = KazhdyyTokens.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        HorizontalDivider(color = KazhdyyTokens.BorderHairline)

                        // Compact 3-tab switcher (Geometry | Study | Board)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("Geometry", "Study", "Board").forEachIndexed { idx, name ->
                                val tabActive = activeTab == idx
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (tabActive) KazhdyyTokens.AccentCobalt.copy(alpha = 0.22f) else KazhdyyTokens.BgSubtle,
                                    border = BorderStroke(
                                        1.dp,
                                        if (tabActive) KazhdyyTokens.AccentCobalt else KazhdyyTokens.BorderHairline,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { activeTab = idx },
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (tabActive) Color.White else KazhdyyTokens.TextSecondary,
                                            fontWeight = if (tabActive) FontWeight.SemiBold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (activeTab == 0) {
                            // 1. Geometry Box
                            SectionTitle("Geometry Box")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ToolTile(
                                    icon = KazhdyyIcons.Ruler,
                                    label = "Ruler",
                                    active = ActiveGeometryTool.RULER in activeGeometryTools,
                                    onClick = {
                                        onToggleGeometryTool(ActiveGeometryTool.RULER)
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    icon = KazhdyyIcons.Protractor,
                                    label = "Protractor",
                                    active = ActiveGeometryTool.PROTRACTOR in activeGeometryTools,
                                    onClick = {
                                        onToggleGeometryTool(ActiveGeometryTool.PROTRACTOR)
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    icon = KazhdyyIcons.Compass,
                                    label = "Compass",
                                    active = ActiveGeometryTool.COMPASS in activeGeometryTools,
                                    onClick = {
                                        onToggleGeometryTool(ActiveGeometryTool.COMPASS)
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    icon = KazhdyyIcons.SetSquare,
                                    label = "Set Square",
                                    active = ActiveGeometryTool.SET_SQUARE_45 in activeGeometryTools ||
                                        ActiveGeometryTool.SET_SQUARE_30_60 in activeGeometryTools,
                                    onClick = {
                                        onToggleGeometryTool(ActiveGeometryTool.SET_SQUARE_45)
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_axes_graph,
                                    label = "Axes & Graph",
                                    active = false,
                                    onClick = { showGraphDialog = true },
                                )
                            }
                            } // end tab 0 — Geometry

                            if (activeTab == 1) {
                            // 2. Study Tools
                            SectionTitle("Study & Cleanup")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ToolTile(
                                    drawableRes = R.drawable.ic_dual_board,
                                    label = "Dual Boards",
                                    active = dualModeEnabled,
                                    onClick = {
                                        onToggleDualMode()
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_tool_lasso,
                                    label = "Lasso Select",
                                    active = lassoActive,
                                    onClick = {
                                        onActivateLasso()
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    icon = KazhdyyIcons.StudyTape,
                                    label = "Study Tape",
                                    active = false,
                                    onClick = {
                                        onAddStudyTape()
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_text_box,
                                    label = "Text Box",
                                    active = false,
                                    onClick = { showTextDialog = true },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_table,
                                    label = "Table",
                                    active = false,
                                    onClick = { showTableDialog = true },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_quickshape,
                                    label = "QuickShape",
                                    active = quickShapeEnabled,
                                    onClick = { onToggleQuickShape(!quickShapeEnabled) },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_scratch_erase,
                                    label = "Scratch Erase",
                                    active = scratchOutEnabled,
                                    onClick = { onToggleScratchOut(!scratchOutEnabled) },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_text_recognition,
                                    label = "Auto Text",
                                    active = autoTextEnabled,
                                    onClick = { onToggleAutoText(!autoTextEnabled) },
                                )
                            }

                            // 3. Classroom Extras
                            SectionTitle("Classroom & Export")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ToolTile(
                                    drawableRes = R.drawable.ic_formulas,
                                    label = "Formulas",
                                    active = showSymbolsPanel,
                                    onClick = { showSymbolsPanel = !showSymbolsPanel },
                                )
                                ToolTile(
                                    icon = KazhdyyIcons.Shapes3D,
                                    label = "2D / 3D Shapes",
                                    active = showShapesPanel,
                                    onClick = { showShapesPanel = !showShapesPanel },
                                )
                                if (hasActivePdf) {
                                    ToolTile(
                                        icon = KazhdyyIcons.CropSnip,
                                        label = "Snip PDF",
                                        active = false,
                                        onClick = {
                                            onSnipPdfToBoard()
                                            onDismiss()
                                        },
                                    )
                                }
                                ToolTile(
                                    drawableRes = R.drawable.ic_background,
                                    label = "Background",
                                    active = showBgPanel,
                                    onClick = { showBgPanel = !showBgPanel },
                                )
                                ToolTile(
                                    icon = KazhdyyIcons.Calculator,
                                    label = "Calculator",
                                    active = showCalculator,
                                    onClick = {
                                        onToggleCalculator()
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    icon = KazhdyyIcons.Timer,
                                    label = "Timer",
                                    active = showTimer,
                                    onClick = {
                                        onToggleTimer()
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_export_png,
                                    label = "Export PNG",
                                    active = false,
                                    onClick = {
                                        onExportPng()
                                        onDismiss()
                                    },
                                )
                                ToolTile(
                                    drawableRes = R.drawable.ic_export_pdf,
                                    label = "Export PDF",
                                    active = false,
                                    onClick = {
                                        onExportPdf()
                                        onDismiss()
                                    },
                                )
                            }

                            // Expandable Symbol Stamps
                            AnimatedVisibility(visible = showSymbolsPanel) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = KazhdyyTokens.BgElevated,
                                    border = BorderStroke(1.dp, KazhdyyTokens.BorderHairline),
                                ) {
                                    FlowRow(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        for (sym in FORMULA_SYMBOLS) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = KazhdyyTokens.BgSubtle,
                                                border = BorderStroke(1.dp, KazhdyyTokens.BorderHairline),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        onInsertSymbol(sym)
                                                        onDismiss()
                                                    },
                                            ) {
                                                Text(
                                                    text = sym,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = KazhdyyTokens.TextPrimary,
                                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Expandable 2D / 3D Shapes
                            AnimatedVisibility(visible = showShapesPanel) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = KazhdyyTokens.BgElevated,
                                    border = BorderStroke(1.dp, KazhdyyTokens.BorderHairline),
                                ) {
                                    FlowRow(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        for (shape in BoardShapePreset.entries) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = KazhdyyTokens.BgSubtle,
                                                border = BorderStroke(1.dp, KazhdyyTokens.BorderHairline),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        onInsertShape(shape)
                                                        onDismiss()
                                                    },
                                            ) {
                                                Text(
                                                    text = shape.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = KazhdyyTokens.TextPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Expandable Background & Template Picker
                            AnimatedVisibility(visible = showBgPanel) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = KazhdyyTokens.BgElevated,
                                    border = BorderStroke(1.dp, KazhdyyTokens.BorderHairline),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            for ((argb, name) in BOARD_BG_COLORS) {
                                                val selected = currentBgArgb == argb
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (selected) KazhdyyTokens.BgSubtle else Color.Transparent)
                                                        .clickable { onSelectBgColor(argb) }
                                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(argb))
                                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                                    )
                                                    Text(name, style = MaterialTheme.typography.labelSmall, color = KazhdyyTokens.TextPrimary)
                                                }
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            for (tpl in BackgroundTemplate.entries) {
                                                val selected = currentTemplate == tpl
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (selected) KazhdyyTokens.AccentCobalt.copy(alpha = 0.22f) else KazhdyyTokens.BgSubtle,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (selected) KazhdyyTokens.AccentCobalt else KazhdyyTokens.BorderHairline,
                                                    ),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable { onSelectTemplate(tpl) },
                                                ) {
                                                    Text(
                                                        text = tpl.label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = KazhdyyTokens.TextPrimary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    )
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = KazhdyyTokens.BgSubtle,
                                                border = BorderStroke(1.dp, KazhdyyTokens.BorderStrong),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { imagePickerLauncher.launch(arrayOf("image/*")) },
                                            ) {
                                                Text(
                                                    text = if (hasCustomBgImage) "Change Image" else "Device Image",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = KazhdyyTokens.AccentCobaltSoft,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }

                                            if (hasCustomBgImage) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = KazhdyyTokens.BgSubtle,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable(onClick = onClearCustomBgImage),
                                                ) {
                                                    Text(
                                                        text = "Remove Img",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = KazhdyyTokens.Danger,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = KazhdyyTokens.BorderHairline)
                            } // end tab 1 — Study

                            if (activeTab == 2) {
                            // 4. UI Size Setting
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Whiteboard UI Size",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KazhdyyTokens.TextPrimary,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    for (preset in UiSizePreset.entries) {
                                        val active = uiSizePreset == preset
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (active) KazhdyyTokens.AccentCobalt.copy(alpha = 0.22f) else KazhdyyTokens.BgElevated,
                                            border = BorderStroke(
                                                1.dp,
                                                if (active) KazhdyyTokens.AccentCobalt else KazhdyyTokens.BorderHairline,
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onChangeUiSize(preset) },
                                        ) {
                                            Text(
                                                text = "${preset.shortLabel} • ${preset.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (active) Color.White else KazhdyyTokens.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = KazhdyyTokens.BorderHairline)

                            // 5. Touch & Gesture Settings + Clear Page
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Palm Quick-Erase",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = KazhdyyTokens.TextPrimary,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (level in PalmEraseSensitivity.entries) {
                                            val active = palmSensitivity == level
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = if (active) KazhdyyTokens.AccentCobalt.copy(alpha = 0.22f) else KazhdyyTokens.BgElevated,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (active) KazhdyyTokens.AccentCobalt else KazhdyyTokens.BorderHairline,
                                                ),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .clickable { onChangePalmSensitivity(level) },
                                            ) {
                                                Text(
                                                    text = level.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = KazhdyyTokens.TextPrimary,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Gestures moved to Pen tab",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KazhdyyTokens.TextMuted,
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = Color(0xFF311518),
                                    border = BorderStroke(1.dp, KazhdyyTokens.Danger.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            onClearBoard()
                                            onDismiss()
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = null,
                                            tint = KazhdyyTokens.Danger,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Clear Page",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = KazhdyyTokens.Danger,
                                        )
                                    }
                                }
                            }
                            } // end tab 2 — Board
                        }
                    }
                }
            }
        }
    }

    if (showGraphDialog) {
        GraphPlotterDialog(
            onDismiss = { showGraphDialog = false },
            onPlot = { eq ->
                showGraphDialog = false
                onOpenGraphPlotter(eq)
                onDismiss()
            },
        )
    }

    if (showTextDialog) {
        TextInsertDialog(
            onDismiss = { showTextDialog = false },
            onInsert = { text ->
                showTextDialog = false
                if (text.isNotBlank()) onAddTextBox(text.trim())
                onDismiss()
            },
        )
    }

    if (showTableDialog) {
        TableInsertDialog(
            onDismiss = { showTableDialog = false },
            onInsert = { r, c ->
                showTableDialog = false
                onInsertTable(r, c)
                onDismiss()
            },
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = KazhdyyTokens.TextSecondary,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun ToolTile(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    @DrawableRes drawableRes: Int? = null,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) KazhdyyTokens.AccentCobalt.copy(alpha = 0.22f) else Color(0xFF111318),
        border = BorderStroke(
            if (active) 1.dp else 0.5.dp,
            if (active) KazhdyyTokens.AccentCobalt.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f),
        ),
        modifier = Modifier
            .width(102.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (drawableRes != null) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(28.dp),
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) KazhdyyTokens.AccentCobaltSoft else KazhdyyTokens.TextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) KazhdyyTokens.TextPrimary else KazhdyyTokens.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GraphPlotterDialog(
    onDismiss: () -> Unit,
    onPlot: (String?) -> Unit,
) {
    var eq by remember { mutableStateOf("x^2 - 2") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KazhdyyTokens.BgElevated,
        titleContentColor = KazhdyyTokens.TextPrimary,
        title = { Text("Coordinate Axes & Graph Plotter") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter equation y = f(x) (e.g. x^2 - 2, 2*x + 1, sin(x)*3), or leave blank for axes only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = KazhdyyTokens.TextSecondary,
                )
                OutlinedTextField(
                    value = eq,
                    onValueChange = { eq = it },
                    prefix = { Text("y = ", color = KazhdyyTokens.TextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KazhdyyTokens.AccentCobalt,
                        unfocusedBorderColor = KazhdyyTokens.BorderStrong,
                        focusedTextColor = KazhdyyTokens.TextPrimary,
                        unfocusedTextColor = KazhdyyTokens.TextPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onPlot(eq.trim().ifEmpty { null }) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = KazhdyyTokens.ActionLightBg,
                    contentColor = KazhdyyTokens.ActionLightFg,
                ),
            ) {
                Text("Stamp Graph")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = KazhdyyTokens.TextSecondary) }
        },
    )
}

@Composable
private fun TextInsertDialog(
    onDismiss: () -> Unit,
    onInsert: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KazhdyyTokens.BgElevated,
        titleContentColor = KazhdyyTokens.TextPrimary,
        title = { Text("Add Text Label") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Heading or note...", color = KazhdyyTokens.TextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = KazhdyyTokens.AccentCobalt,
                    unfocusedBorderColor = KazhdyyTokens.BorderStrong,
                    focusedTextColor = KazhdyyTokens.TextPrimary,
                    unfocusedTextColor = KazhdyyTokens.TextPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onInsert(text) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = KazhdyyTokens.ActionLightBg,
                    contentColor = KazhdyyTokens.ActionLightFg,
                ),
            ) {
                Text("Insert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = KazhdyyTokens.TextSecondary) }
        },
    )
}

@Composable
private fun TableInsertDialog(
    onDismiss: () -> Unit,
    onInsert: (rows: Int, cols: Int) -> Unit,
) {
    var rows by remember { mutableIntStateOf(4) }
    var cols by remember { mutableIntStateOf(3) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KazhdyyTokens.BgElevated,
        titleContentColor = KazhdyyTokens.TextPrimary,
        title = { Text("Insert Table") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Rows: $rows", color = KazhdyyTokens.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { if (rows > 2) rows-- }) { Text("-") }
                        TextButton(onClick = { if (rows < 8) rows++ }) { Text("+") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Columns: $cols", color = KazhdyyTokens.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { if (cols > 2) cols-- }) { Text("-") }
                        TextButton(onClick = { if (cols < 6) cols++ }) { Text("+") }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onInsert(rows, cols) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = KazhdyyTokens.ActionLightBg,
                    contentColor = KazhdyyTokens.ActionLightFg,
                ),
            ) {
                Text("Insert ${rows}×${cols}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = KazhdyyTokens.TextSecondary) }
        },
    )
}
