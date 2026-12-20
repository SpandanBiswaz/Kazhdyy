package com.kazhdyy.whiteboard.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Complete crisp 24x24 custom vector icon set for Kazhdyy.
 * Zero external icon-pack bloat; renders sharply at any smartboard DPI.
 */
object KazhdyyIcons {

    private fun strokeIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    private fun ImageVector.Builder.linePath(
        width: Float = 2.15f,
        d: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = d,
        )
    }

    private fun ImageVector.Builder.solidPath(
        d: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) {
        path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.EvenOdd,
            pathBuilder = d,
        )
    }

    val Pen: ImageVector by lazy {
        strokeIcon("Pen") {
            solidPath {
                // Sculpted filled pen body with crisp collar gap + sharp nib
                moveTo(16.8f, 2.8f)
                curveTo(17.4f, 2.2f, 18.4f, 2.2f, 19.0f, 2.8f)
                lineTo(21.2f, 5.0f)
                curveTo(21.8f, 5.6f, 21.8f, 6.6f, 21.2f, 7.2f)
                lineTo(18.9f, 9.5f)
                lineTo(14.5f, 5.1f)
                close()
                moveTo(13.3f, 6.3f)
                lineTo(17.7f, 10.7f)
                lineTo(9.0f, 19.4f)
                lineTo(3.4f, 20.8f)
                curveTo(3.0f, 20.9f, 2.7f, 20.6f, 2.8f, 20.2f)
                lineTo(4.6f, 15.0f)
                close()
            }
        }
    }

    val Marker: ImageVector by lazy {
        strokeIcon("Marker") {
            solidPath {
                // Bold marker barrel + wide chisel nib
                moveTo(15.2f, 2.8f)
                lineTo(21.2f, 8.8f)
                lineTo(19.2f, 10.8f)
                lineTo(13.2f, 4.8f)
                close()
                moveTo(12.0f, 6.0f)
                lineTo(18.0f, 12.0f)
                lineTo(10.8f, 19.2f)
                lineTo(4.8f, 13.2f)
                close()
                moveTo(4.2f, 14.4f)
                lineTo(9.6f, 19.8f)
                lineTo(3.2f, 21.2f)
                lineTo(2.8f, 20.8f)
                close()
            }
        }
    }

    val FountainPen: ImageVector by lazy {
        strokeIcon("FountainPen") {
            solidPath {
                // Classic calligraphy fountain nib with EvenOdd ink slit + breather hole
                moveTo(12.0f, 2.2f)
                lineTo(19.0f, 11.4f)
                lineTo(15.8f, 17.5f)
                horizontalLineTo(8.2f)
                lineTo(5.0f, 11.4f)
                close()
                // Slit & breather hole cutout
                moveTo(11.3f, 2.2f)
                horizontalLineTo(12.7f)
                verticalLineTo(10.3f)
                horizontalLineTo(11.3f)
                close()
                moveTo(12.0f, 9.6f)
                arcToRelative(1.6f, 1.6f, 0f, true, true, -0.01f, 0f)
                // Collar base
                moveTo(7.0f, 19.0f)
                horizontalLineTo(17.0f)
                verticalLineTo(21.4f)
                horizontalLineTo(7.0f)
                close()
            }
        }
    }

    val LaserPointer: ImageVector by lazy {
        strokeIcon("LaserPointer") {
            linePath(2.4f) {
                moveTo(3.5f, 20.5f)
                lineTo(13.0f, 11.0f)
            }
            linePath(1.9f) {
                moveTo(16.8f, 3.0f)
                verticalLineTo(5.6f)
                moveTo(21.0f, 7.2f)
                horizontalLineTo(18.4f)
                moveTo(19.8f, 4.2f)
                lineTo(18.0f, 6.0f)
                moveTo(13.8f, 4.2f)
                lineTo(15.4f, 5.8f)
                moveTo(19.8f, 10.2f)
                lineTo(18.2f, 8.6f)
            }
            solidPath {
                moveTo(16.8f, 6.8f)
                arcToRelative(2.1f, 2.1f, 0f, true, true, -0.01f, 0f)
            }
        }
    }

    val Highlighter: ImageVector by lazy {
        strokeIcon("Highlighter") {
            solidPath {
                moveTo(15.0f, 2.8f)
                lineTo(21.2f, 9.0f)
                lineTo(11.5f, 18.7f)
                lineTo(5.3f, 12.5f)
                close()
                moveTo(4.6f, 13.7f)
                lineTo(10.3f, 19.4f)
                lineTo(4.0f, 20.5f)
                close()
                moveTo(12.2f, 5.6f)
                lineTo(18.4f, 11.8f)
                lineTo(17.5f, 12.7f)
                lineTo(11.3f, 6.5f)
                close()
            }
            linePath(2.3f) {
                moveTo(4.0f, 21.2f)
                horizontalLineTo(17.5f)
            }
        }
    }

    val Eraser: ImageVector by lazy {
        strokeIcon("Eraser") {
            solidPath {
                // Classic tilted two-part block eraser (grip & tip cutout)
                moveTo(14.5f, 3.3f)
                curveTo(15.3f, 2.5f, 16.6f, 2.5f, 17.4f, 3.3f)
                lineTo(21.2f, 7.1f)
                curveTo(22.0f, 7.9f, 22.0f, 9.2f, 21.2f, 10.0f)
                lineTo(11.4f, 19.8f)
                horizontalLineTo(5.4f)
                lineTo(2.8f, 17.2f)
                curveTo(2.0f, 16.4f, 2.0f, 15.1f, 2.8f, 14.3f)
                close()
                // Tip hollow cutout
                moveTo(8.5f, 10.6f)
                lineTo(4.4f, 14.7f)
                curveTo(4.0f, 15.1f, 4.0f, 15.8f, 4.4f, 16.2f)
                lineTo(6.5f, 18.3f)
                horizontalLineTo(10.6f)
                lineTo(13.9f, 15.0f)
                close()
            }
            linePath(2.2f) {
                moveTo(11.2f, 20.5f)
                horizontalLineTo(20.5f)
            }
        }
    }

    val EraserStroke: ImageVector by lazy {
        strokeIcon("EraserStroke") {
            solidPath {
                moveTo(15.2f, 3.4f)
                lineTo(20.6f, 8.8f)
                lineTo(12.2f, 17.2f)
                lineTo(6.8f, 11.8f)
                close()
            }
            linePath(2.2f) {
                moveTo(3.5f, 20.2f)
                curveTo(7.8f, 17.2f, 14.2f, 21.5f, 20.5f, 18.5f)
            }
        }
    }

    val Undo: ImageVector by lazy {
        strokeIcon("Undo") {
            linePath(2.3f) {
                moveTo(9.2f, 13.8f)
                lineTo(4.2f, 8.8f)
                lineTo(9.2f, 3.8f)
                moveTo(4.6f, 8.8f)
                horizontalLineTo(14.5f)
                curveTo(17.9f, 8.8f, 20.2f, 11.1f, 20.2f, 14.5f)
                curveTo(20.2f, 17.9f, 17.9f, 20.2f, 14.5f, 20.2f)
                horizontalLineTo(11.2f)
            }
        }
    }

    val Redo: ImageVector by lazy {
        strokeIcon("Redo") {
            linePath(2.3f) {
                moveTo(14.8f, 13.8f)
                lineTo(19.8f, 8.8f)
                lineTo(14.8f, 3.8f)
                moveTo(19.4f, 8.8f)
                horizontalLineTo(9.5f)
                curveTo(6.1f, 8.8f, 3.8f, 11.1f, 3.8f, 14.5f)
                curveTo(3.8f, 17.9f, 6.1f, 20.2f, 9.5f, 20.2f)
                horizontalLineTo(12.8f)
            }
        }
    }

    val FocusEye: ImageVector by lazy {
        strokeIcon("FocusEye") {
            solidPath {
                moveTo(12.0f, 5.2f)
                curveTo(16.6f, 5.2f, 20.4f, 8.0f, 22.0f, 12.0f)
                curveTo(20.4f, 16.0f, 16.6f, 18.8f, 12.0f, 18.8f)
                curveTo(7.4f, 18.8f, 3.6f, 16.0f, 2.0f, 12.0f)
                curveTo(3.6f, 8.0f, 7.4f, 5.2f, 12.0f, 5.2f)
                close()
                moveTo(12.0f, 8.2f)
                arcToRelative(3.8f, 3.8f, 0f, true, true, -0.01f, 0f)
            }
            solidPath {
                moveTo(12.0f, 10.2f)
                arcToRelative(1.8f, 1.8f, 0f, true, true, -0.01f, 0f)
            }
        }
    }

    val FocusEyeOff: ImageVector by lazy {
        strokeIcon("FocusEyeOff") {
            linePath {
                moveTo(3.0f, 3.0f)
                lineTo(21.0f, 21.0f)
                moveTo(10.6f, 5.7f)
                curveTo(11.1f, 5.6f, 11.5f, 5.5f, 12.0f, 5.5f)
                curveTo(15.6f, 5.5f, 18.8f, 7.2f, 21.5f, 12.0f)
                curveTo(20.6f, 13.6f, 19.6f, 14.9f, 18.4f, 16.0f)
                moveTo(6.5f, 8.0f)
                curveTo(4.9f, 9.0f, 3.6f, 10.4f, 2.5f, 12.0f)
                curveTo(5.2f, 16.8f, 8.4f, 18.5f, 12.0f, 18.5f)
                curveTo(13.2f, 18.5f, 14.3f, 18.3f, 15.4f, 17.9f)
            }
        }
    }

    val BookPdf: ImageVector by lazy {
        strokeIcon("BookPdf") {
            solidPath {
                moveTo(3.5f, 5.2f)
                curveTo(3.5f, 4.0f, 4.5f, 3.0f, 5.7f, 3.0f)
                horizontalLineTo(10.8f)
                curveTo(11.5f, 3.0f, 12.0f, 3.5f, 12.0f, 4.2f)
                verticalLineTo(20.4f)
                curveTo(11.0f, 19.4f, 9.5f, 19.0f, 7.8f, 19.0f)
                horizontalLineTo(5.2f)
                curveTo(4.2f, 19.0f, 3.5f, 18.3f, 3.5f, 17.3f)
                close()
                moveTo(20.5f, 5.2f)
                curveTo(20.5f, 4.0f, 19.5f, 3.0f, 18.3f, 3.0f)
                horizontalLineTo(13.2f)
                curveTo(12.5f, 3.0f, 12.0f, 3.5f, 12.0f, 4.2f)
                verticalLineTo(20.4f)
                curveTo(13.0f, 19.4f, 14.5f, 19.0f, 16.2f, 19.0f)
                horizontalLineTo(18.8f)
                curveTo(19.8f, 19.0f, 20.5f, 18.3f, 20.5f, 17.3f)
                close()
                // Crisp page line cutouts
                moveTo(5.8f, 7.5f)
                horizontalLineTo(9.8f)
                verticalLineTo(9.0f)
                horizontalLineTo(5.8f)
                close()
                moveTo(5.8f, 11.2f)
                horizontalLineTo(9.8f)
                verticalLineTo(12.7f)
                horizontalLineTo(5.8f)
                close()
                moveTo(14.2f, 7.5f)
                horizontalLineTo(18.2f)
                verticalLineTo(9.0f)
                horizontalLineTo(14.2f)
                close()
                moveTo(14.2f, 11.2f)
                horizontalLineTo(18.2f)
                verticalLineTo(12.7f)
                horizontalLineTo(14.2f)
                close()
            }
        }
    }

    val ToolboxGrid: ImageVector by lazy {
        strokeIcon("ToolboxGrid") {
            solidPath {
                moveTo(4.7f, 3.5f)
                horizontalLineTo(9.8f)
                curveTo(10.5f, 3.5f, 11.0f, 4.0f, 11.0f, 4.7f)
                verticalLineTo(9.8f)
                curveTo(11.0f, 10.5f, 10.5f, 11.0f, 9.8f, 11.0f)
                horizontalLineTo(4.7f)
                curveTo(4.0f, 11.0f, 3.5f, 10.5f, 3.5f, 9.8f)
                verticalLineTo(4.7f)
                curveTo(3.5f, 4.0f, 4.0f, 3.5f, 4.7f, 3.5f)
                close()
                moveTo(14.2f, 3.5f)
                horizontalLineTo(19.3f)
                curveTo(20.0f, 3.5f, 20.5f, 4.0f, 20.5f, 4.7f)
                verticalLineTo(9.8f)
                curveTo(20.5f, 10.5f, 20.0f, 11.0f, 19.3f, 11.0f)
                horizontalLineTo(14.2f)
                curveTo(13.5f, 11.0f, 13.0f, 10.5f, 13.0f, 9.8f)
                verticalLineTo(4.7f)
                curveTo(13.0f, 4.0f, 13.5f, 3.5f, 14.2f, 3.5f)
                close()
                moveTo(4.7f, 13.0f)
                horizontalLineTo(9.8f)
                curveTo(10.5f, 13.0f, 11.0f, 13.5f, 11.0f, 14.2f)
                verticalLineTo(19.3f)
                curveTo(11.0f, 20.0f, 10.5f, 20.5f, 9.8f, 20.5f)
                horizontalLineTo(4.7f)
                curveTo(4.0f, 20.5f, 3.5f, 20.0f, 3.5f, 19.3f)
                verticalLineTo(14.2f)
                curveTo(3.5f, 13.5f, 4.0f, 13.0f, 4.7f, 13.0f)
                close()
            }
            linePath(2.4f) {
                moveTo(13.5f, 16.8f)
                horizontalLineTo(20.0f)
                moveTo(16.8f, 13.5f)
                verticalLineTo(20.0f)
            }
        }
    }

    val SplitDual: ImageVector by lazy {
        strokeIcon("SplitDual") {
            solidPath {
                moveTo(3.8f, 4.5f)
                horizontalLineTo(20.2f)
                curveTo(21.2f, 4.5f, 22.0f, 5.3f, 22.0f, 6.3f)
                verticalLineTo(17.7f)
                curveTo(22.0f, 18.7f, 21.2f, 19.5f, 20.2f, 19.5f)
                horizontalLineTo(3.8f)
                curveTo(2.8f, 19.5f, 2.0f, 18.7f, 2.0f, 17.7f)
                verticalLineTo(6.3f)
                curveTo(2.0f, 5.3f, 2.8f, 4.5f, 3.8f, 4.5f)
                close()
                // Left pane cutout
                moveTo(4.2f, 6.8f)
                horizontalLineTo(10.8f)
                verticalLineTo(17.2f)
                horizontalLineTo(4.2f)
                close()
                // Right pane cutout
                moveTo(13.2f, 6.8f)
                horizontalLineTo(19.8f)
                verticalLineTo(17.2f)
                horizontalLineTo(13.2f)
                close()
            }
        }
    }

    val Ruler: ImageVector by lazy {
        strokeIcon("Ruler") {
            linePath {
                moveTo(4.0f, 16.0f)
                lineTo(16.0f, 4.0f)
                lineTo(20.0f, 8.0f)
                lineTo(8.0f, 20.0f)
                close()
                moveTo(13.5f, 6.5f)
                lineTo(15.5f, 8.5f)
                moveTo(10.5f, 9.5f)
                lineTo(12.0f, 11.0f)
                moveTo(7.5f, 12.5f)
                lineTo(9.5f, 14.5f)
            }
        }
    }

    val Protractor: ImageVector by lazy {
        strokeIcon("Protractor") {
            linePath {
                moveTo(3.0f, 17.0f)
                arcToRelative(9.0f, 9.0f, 0f, false, true, 18.0f, 0f)
                close()
                moveTo(12.0f, 17.0f)
                lineTo(12.0f, 14.5f)
                moveTo(8.0f, 17.0f)
                lineTo(9.0f, 15.0f)
                moveTo(16.0f, 17.0f)
                lineTo(15.0f, 15.0f)
            }
        }
    }

    val Compass: ImageVector by lazy {
        strokeIcon("Compass") {
            linePath {
                moveTo(12.0f, 3.0f)
                verticalLineTo(6.0f)
                moveTo(12.0f, 6.0f)
                lineTo(6.0f, 20.5f)
                moveTo(12.0f, 6.0f)
                lineTo(18.0f, 20.5f)
                moveTo(7.5f, 14.5f)
                curveTo(10.0f, 16.0f, 14.0f, 16.0f, 16.5f, 14.5f)
            }
        }
    }

    val SetSquare: ImageVector by lazy {
        strokeIcon("SetSquare") {
            linePath {
                moveTo(4.0f, 4.0f)
                verticalLineTo(20.0f)
                horizontalLineTo(20.0f)
                close()
                moveTo(8.0f, 11.5f)
                verticalLineTo(16.0f)
                horizontalLineTo(12.5f)
                close()
            }
        }
    }

    val GraphPlot: ImageVector by lazy {
        strokeIcon("GraphPlot") {
            linePath {
                moveTo(4.0f, 20.0f)
                verticalLineTo(4.0f)
                moveTo(4.0f, 20.0f)
                horizontalLineTo(20.0f)
                moveTo(6.5f, 16.5f)
                curveTo(9.5f, 16.5f, 10.5f, 7.5f, 13.5f, 7.5f)
                curveTo(16.5f, 7.5f, 17.5f, 14.5f, 20.0f, 6.0f)
            }
        }
    }

    val Lasso: ImageVector by lazy {
        strokeIcon("Lasso") {
            linePath {
                moveTo(12.0f, 4.5f)
                curveTo(16.7f, 4.5f, 20.0f, 7.3f, 20.0f, 11.0f)
                curveTo(20.0f, 14.7f, 16.7f, 17.5f, 12.0f, 17.5f)
                curveTo(7.3f, 17.5f, 4.0f, 14.7f, 4.0f, 11.0f)
                curveTo(4.0f, 7.3f, 7.3f, 4.5f, 12.0f, 4.5f)
                close()
                moveTo(10.0f, 17.5f)
                curveTo(8.5f, 19.5f, 6.5f, 20.5f, 4.5f, 20.0f)
            }
        }
    }

    val QuickShape: ImageVector by lazy {
        strokeIcon("QuickShape") {
            solidPath {
                moveTo(10.5f, 3.0f)
                lineTo(17.5f, 14.5f)
                horizontalLineTo(3.5f)
                close()
            }
            solidPath {
                moveTo(16.0f, 11.5f)
                arcToRelative(4.8f, 4.8f, 0f, true, true, -0.01f, 0f)
                moveTo(16.0f, 13.7f)
                arcToRelative(2.6f, 2.6f, 0f, true, true, -0.01f, 0f)
            }
        }
    }

    val ScratchOut: ImageVector by lazy {
        strokeIcon("ScratchOut") {
            linePath {
                moveTo(4.0f, 8.0f)
                lineTo(19.0f, 6.0f)
                lineTo(5.0f, 12.5f)
                lineTo(20.0f, 11.5f)
                lineTo(6.0f, 18.0f)
                lineTo(18.0f, 17.0f)
            }
        }
    }

    val StudyTape: ImageVector by lazy {
        strokeIcon("StudyTape") {
            linePath {
                moveTo(3.5f, 8.0f)
                horizontalLineTo(20.5f)
                verticalLineTo(16.0f)
                horizontalLineTo(3.5f)
                close()
                moveTo(8.0f, 8.0f)
                lineTo(12.0f, 16.0f)
                moveTo(13.5f, 8.0f)
                lineTo(17.5f, 16.0f)
            }
        }
    }

    val TextBox: ImageVector by lazy {
        strokeIcon("TextBox") {
            linePath {
                moveTo(5.0f, 6.0f)
                horizontalLineTo(19.0f)
                moveTo(12.0f, 6.0f)
                verticalLineTo(19.0f)
                moveTo(9.0f, 19.0f)
                horizontalLineTo(15.0f)
            }
        }
    }

    val TableGrid: ImageVector by lazy {
        strokeIcon("TableGrid") {
            linePath {
                moveTo(4.0f, 5.0f)
                horizontalLineTo(20.0f)
                verticalLineTo(19.0f)
                horizontalLineTo(4.0f)
                close()
                moveTo(4.0f, 10.0f)
                horizontalLineTo(20.0f)
                moveTo(4.0f, 14.5f)
                horizontalLineTo(20.0f)
                moveTo(10.0f, 5.0f)
                verticalLineTo(19.0f)
                moveTo(15.0f, 5.0f)
                verticalLineTo(19.0f)
            }
        }
    }

    val SigmaFormula: ImageVector by lazy {
        strokeIcon("SigmaFormula") {
            linePath {
                moveTo(18.0f, 5.0f)
                horizontalLineTo(6.0f)
                lineTo(13.0f, 12.0f)
                lineTo(6.0f, 19.0f)
                horizontalLineTo(18.0f)
            }
        }
    }

    val Shapes3D: ImageVector by lazy {
        strokeIcon("Shapes3D") {
            linePath {
                moveTo(12.0f, 3.0f)
                lineTo(20.0f, 7.5f)
                verticalLineTo(16.5f)
                lineTo(12.0f, 21.0f)
                lineTo(4.0f, 16.5f)
                verticalLineTo(7.5f)
                close()
                moveTo(4.0f, 7.5f)
                lineTo(12.0f, 12.0f)
                lineTo(20.0f, 7.5f)
                moveTo(12.0f, 12.0f)
                verticalLineTo(21.0f)
            }
        }
    }

    val CropSnip: ImageVector by lazy {
        strokeIcon("CropSnip") {
            linePath {
                moveTo(6.5f, 3.0f)
                verticalLineTo(17.5f)
                horizontalLineTo(21.0f)
                moveTo(3.0f, 6.5f)
                horizontalLineTo(17.5f)
                verticalLineTo(21.0f)
            }
        }
    }

    val PaletteBg: ImageVector by lazy {
        strokeIcon("PaletteBg") {
            linePath {
                moveTo(12.0f, 3.5f)
                curveTo(7.0f, 3.5f, 3.5f, 7.0f, 3.5f, 12.0f)
                curveTo(3.5f, 16.5f, 7.0f, 20.5f, 11.5f, 20.5f)
                curveTo(12.8f, 20.5f, 13.5f, 19.6f, 13.5f, 18.5f)
                curveTo(13.5f, 17.5f, 14.3f, 16.8f, 15.3f, 16.8f)
                horizontalLineTo(17.0f)
                curveTo(19.0f, 16.8f, 20.5f, 15.0f, 20.5f, 12.5f)
                curveTo(20.5f, 7.2f, 16.8f, 3.5f, 12.0f, 3.5f)
                close()
            }
        }
    }

    val Calculator: ImageVector by lazy {
        strokeIcon("Calculator") {
            linePath {
                moveTo(5.0f, 3.0f)
                horizontalLineTo(19.0f)
                verticalLineTo(21.0f)
                horizontalLineTo(5.0f)
                close()
                moveTo(8.0f, 6.5f)
                horizontalLineTo(16.0f)
                moveTo(8.5f, 12.0f)
                horizontalLineTo(10.5f)
                moveTo(13.5f, 12.0f)
                horizontalLineTo(15.5f)
                moveTo(8.5f, 16.5f)
                horizontalLineTo(10.5f)
                moveTo(13.5f, 16.5f)
                horizontalLineTo(15.5f)
            }
        }
    }

    val Timer: ImageVector by lazy {
        strokeIcon("Timer") {
            linePath {
                moveTo(9.5f, 3.0f)
                horizontalLineTo(14.5f)
                moveTo(12.0f, 6.0f)
                arcToRelative(7.5f, 7.5f, 0f, true, true, -0.01f, 0f)
                moveTo(12.0f, 13.5f)
                lineTo(15.5f, 10.5f)
            }
        }
    }

    val ExportShare: ImageVector by lazy {
        strokeIcon("ExportShare") {
            linePath {
                moveTo(12.0f, 15.0f)
                verticalLineTo(4.0f)
                moveTo(8.0f, 8.0f)
                lineTo(12.0f, 4.0f)
                lineTo(16.0f, 8.0f)
                moveTo(5.0f, 14.5f)
                verticalLineTo(19.5f)
                horizontalLineTo(19.0f)
                verticalLineTo(14.5f)
            }
        }
    }

    val SelectPointer: ImageVector by lazy {
        strokeIcon("SelectPointer") {
            path(
                fill = SolidColor(Color.White),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.5f, 3.2f)
                lineTo(5.5f, 18.8f)
                lineTo(9.8f, 14.7f)
                lineTo(12.9f, 20.6f)
                lineTo(15.2f, 19.4f)
                lineTo(12.1f, 13.5f)
                lineTo(17.8f, 13.5f)
                close()
            }
        }
    }

    val MenuLines: ImageVector by lazy {
        strokeIcon("MenuLines") {
            linePath(2.4f) {
                moveTo(4.0f, 6.2f)
                horizontalLineTo(20.0f)
                moveTo(4.0f, 12.0f)
                horizontalLineTo(20.0f)
                moveTo(4.0f, 17.8f)
                horizontalLineTo(15.5f)
            }
        }
    }

    val HomeBoard: ImageVector by lazy {
        strokeIcon("HomeBoard") {
            linePath {
                moveTo(3.5f, 10.5f)
                lineTo(12.0f, 3.5f)
                lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9.0f)
                verticalLineTo(19.5f)
                horizontalLineTo(18.5f)
                verticalLineTo(9.0f)
                moveTo(10.0f, 19.5f)
                verticalLineTo(14.0f)
                horizontalLineTo(14.0f)
                verticalLineTo(19.5f)
            }
        }
    }

    val ShapeCircle: ImageVector by lazy {
        strokeIcon("ShapeCircle") {
            linePath {
                moveTo(12.0f, 4.0f)
                arcToRelative(8.0f, 8.0f, 0f, true, true, -0.01f, 0f)
            }
        }
    }

    val ShapeSquare: ImageVector by lazy {
        strokeIcon("ShapeSquare") {
            linePath {
                moveTo(5.0f, 5.0f)
                horizontalLineTo(19.0f)
                verticalLineTo(19.0f)
                horizontalLineTo(5.0f)
                close()
            }
        }
    }

    val ShapeTriangle: ImageVector by lazy {
        strokeIcon("ShapeTriangle") {
            linePath {
                moveTo(12.0f, 4.5f)
                lineTo(20.0f, 18.5f)
                horizontalLineTo(4.0f)
                close()
            }
        }
    }

    val ShapeLine: ImageVector by lazy {
        strokeIcon("ShapeLine") {
            linePath {
                moveTo(4.5f, 19.5f)
                lineTo(19.5f, 4.5f)
            }
        }
    }

    val ShapeArrow: ImageVector by lazy {
        strokeIcon("ShapeArrow") {
            linePath {
                moveTo(4.5f, 19.5f)
                lineTo(19.0f, 5.0f)
                moveTo(11.5f, 5.0f)
                horizontalLineTo(19.0f)
                verticalLineTo(12.5f)
            }
        }
    }

    val ShapeCylinder: ImageVector by lazy {
        strokeIcon("ShapeCylinder") {
            linePath {
                moveTo(12.0f, 4.0f)
                arcToRelative(6.5f, 2.5f, 0f, true, true, -0.01f, 0f)
                moveTo(5.5f, 6.5f)
                verticalLineTo(17.5f)
                arcToRelative(6.5f, 2.5f, 0f, false, false, 13.0f, 0f)
                verticalLineTo(6.5f)
            }
        }
    }

    val ShapeOval: ImageVector by lazy {
        strokeIcon("ShapeOval") {
            linePath {
                moveTo(12.0f, 6.5f)
                arcToRelative(8.5f, 5.5f, 0f, true, true, -0.01f, 0f)
            }
        }
    }

    val ShapeRectangle: ImageVector by lazy {
        strokeIcon("ShapeRectangle") {
            linePath {
                moveTo(3.5f, 6.5f)
                horizontalLineTo(20.5f)
                verticalLineTo(17.5f)
                horizontalLineTo(3.5f)
                close()
            }
        }
    }

    val ShapeCone: ImageVector by lazy {
        strokeIcon("ShapeCone") {
            linePath {
                moveTo(12.0f, 3.5f)
                lineTo(5.5f, 17.0f)
                arcToRelative(6.5f, 2.5f, 0f, false, false, 13.0f, 0f)
                lineTo(12.0f, 3.5f)
            }
        }
    }

    val ShapePentagon: ImageVector by lazy {
        strokeIcon("ShapePentagon") {
            linePath {
                moveTo(12.0f, 3.8f)
                lineTo(20.0f, 9.6f)
                lineTo(16.9f, 19.2f)
                horizontalLineTo(7.1f)
                lineTo(4.0f, 9.6f)
                close()
            }
        }
    }

    val DuplicateIcon: ImageVector by lazy {
        strokeIcon("DuplicateIcon") {
            linePath {
                moveTo(8.5f, 8.5f)
                horizontalLineTo(19.5f)
                verticalLineTo(19.5f)
                horizontalLineTo(8.5f)
                close()
                moveTo(4.5f, 15.5f)
                verticalLineTo(4.5f)
                horizontalLineTo(15.5f)
            }
        }
    }
}
