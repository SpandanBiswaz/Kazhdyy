package com.kazhdyy.whiteboard.ui.icons

import androidx.annotation.DrawableRes
import com.kazhdyy.whiteboard.R
import com.kazhdyy.whiteboard.canvas.BoardShapePreset
import com.kazhdyy.whiteboard.canvas.PenStyle

/**
 * Canonical 10-color ink palette matching the sliced 2x5 sprite sheets:
 * Top row:    White, Black, Red, Orange, Yellow
 * Bottom row: Green, Cyan, Blue, Purple, Pink
 */
object KazhdyyInkColors {
    const val WHITE: Long = 0xFFF8FAFC
    const val BLACK: Long = 0xFF111827
    const val RED: Long = 0xFFEF4444
    const val ORANGE: Long = 0xFFF97316
    const val YELLOW: Long = 0xFFFACC15
    const val GREEN: Long = 0xFF22C55E
    const val CYAN: Long = 0xFF38BDF8
    const val BLUE: Long = 0xFF2563EB
    const val PURPLE: Long = 0xFFA855F7
    const val PINK: Long = 0xFFEC4899

    val ALL: List<Long> = listOf(
        WHITE, BLACK, RED, ORANGE, YELLOW,
        GREEN, CYAN, BLUE, PURPLE, PINK,
    )

    fun colorKey(argb: Long): String = when (argb) {
        WHITE -> "white"
        BLACK -> "black"
        RED -> "red"
        ORANGE -> "orange"
        YELLOW -> "yellow"
        GREEN -> "green"
        CYAN -> "cyan"
        BLUE -> "blue"
        PURPLE, 0xFFC084FC -> "purple"
        PINK -> "pink"
        else -> "white"
    }
}

object DrawableIconMap {

    @DrawableRes
    fun penIconFor(style: PenStyle, colorArgb: Long): Int = when (style) {
        PenStyle.STANDARD -> standardPen(colorArgb)
        PenStyle.FOUNTAIN -> fountainPen(colorArgb)
        PenStyle.MARKER -> bulletMarker(colorArgb)
        PenStyle.LASER_POINTER -> magicPen(colorArgb)
    }

    @DrawableRes
    fun standardPen(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_pen_normal_white
        "black" -> R.drawable.ic_pen_normal_black
        "red" -> R.drawable.ic_pen_normal_red
        "orange" -> R.drawable.ic_pen_normal_orange
        "yellow" -> R.drawable.ic_pen_normal_yellow
        "green" -> R.drawable.ic_pen_normal_green
        "cyan" -> R.drawable.ic_pen_normal_cyan
        "blue" -> R.drawable.ic_pen_normal_blue
        "purple" -> R.drawable.ic_pen_normal_purple
        "pink" -> R.drawable.ic_pen_normal_pink
        else -> R.drawable.ic_pen_normal_white
    }

    @DrawableRes
    fun fountainPen(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_pen_fountain_white
        "black" -> R.drawable.ic_pen_fountain_black
        "red" -> R.drawable.ic_pen_fountain_red
        "orange" -> R.drawable.ic_pen_fountain_orange
        "yellow" -> R.drawable.ic_pen_fountain_yellow
        "green" -> R.drawable.ic_pen_fountain_green
        "cyan" -> R.drawable.ic_pen_fountain_cyan
        "blue" -> R.drawable.ic_pen_fountain_blue
        "purple" -> R.drawable.ic_pen_fountain_purple
        "pink" -> R.drawable.ic_pen_fountain_pink
        else -> R.drawable.ic_pen_fountain_white
    }

    @DrawableRes
    fun bulletMarker(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_pen_marker_white
        "black" -> R.drawable.ic_pen_marker_black
        "red" -> R.drawable.ic_pen_marker_red
        "orange" -> R.drawable.ic_pen_marker_orange
        "yellow" -> R.drawable.ic_pen_marker_yellow
        "green" -> R.drawable.ic_pen_marker_green
        "cyan" -> R.drawable.ic_pen_marker_cyan
        "blue" -> R.drawable.ic_pen_marker_blue
        "purple" -> R.drawable.ic_pen_marker_purple
        "pink" -> R.drawable.ic_pen_marker_pink
        else -> R.drawable.ic_pen_marker_white
    }

    @DrawableRes
    fun highlighter(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_pen_highlighter_white
        "black" -> R.drawable.ic_pen_highlighter_black
        "red" -> R.drawable.ic_pen_highlighter_red
        "orange" -> R.drawable.ic_pen_highlighter_orange
        "yellow" -> R.drawable.ic_pen_highlighter_yellow
        "green" -> R.drawable.ic_pen_highlighter_green
        "cyan" -> R.drawable.ic_pen_highlighter_cyan
        "blue" -> R.drawable.ic_pen_highlighter_blue
        "purple" -> R.drawable.ic_pen_highlighter_purple
        "pink" -> R.drawable.ic_pen_highlighter_pink
        else -> R.drawable.ic_pen_highlighter_yellow
    }

    @DrawableRes
    fun magicPen(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_pen_magic_white
        "black" -> R.drawable.ic_pen_magic_black
        "red" -> R.drawable.ic_pen_magic_red
        "orange" -> R.drawable.ic_pen_magic_orange
        "yellow" -> R.drawable.ic_pen_magic_yellow
        "green" -> R.drawable.ic_pen_magic_green
        "cyan" -> R.drawable.ic_pen_magic_cyan
        "blue" -> R.drawable.ic_pen_magic_blue
        "purple" -> R.drawable.ic_pen_magic_purple
        "pink" -> R.drawable.ic_pen_magic_pink
        else -> R.drawable.ic_pen_magic_red
    }

    @DrawableRes
    fun shapeDrawableFor(preset: BoardShapePreset): Int = when (preset) {
        BoardShapePreset.LINE -> R.drawable.ic_shape_line
        BoardShapePreset.ARROW -> R.drawable.ic_shape_arrow
        BoardShapePreset.CIRCLE, BoardShapePreset.SPHERE, BoardShapePreset.VENN -> R.drawable.ic_shape_circle
        BoardShapePreset.OVAL -> R.drawable.ic_shape_oval
        BoardShapePreset.SQUARE -> R.drawable.ic_shape_square
        BoardShapePreset.RECTANGLE -> R.drawable.ic_shape_rectangle
        BoardShapePreset.TRIANGLE -> R.drawable.ic_shape_triangle
        BoardShapePreset.RIGHT_TRIANGLE -> R.drawable.ic_shape_right_triangle
        BoardShapePreset.PENTAGON -> R.drawable.ic_shape_pentagon
        BoardShapePreset.CUBOID, BoardShapePreset.PRISM -> R.drawable.ic_shape_cube
        BoardShapePreset.CYLINDER -> R.drawable.ic_shape_cylinder
        BoardShapePreset.CONE -> R.drawable.ic_shape_cone
    }
}
