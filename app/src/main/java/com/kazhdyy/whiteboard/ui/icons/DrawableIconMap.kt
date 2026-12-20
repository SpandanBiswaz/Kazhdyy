package com.kazhdyy.whiteboard.ui.icons

import androidx.annotation.DrawableRes
import com.kazhdyy.whiteboard.R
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
        "white" -> R.drawable.ic_pen_white
        "black" -> R.drawable.ic_pen_black
        "red" -> R.drawable.ic_pen_red
        "orange" -> R.drawable.ic_pen_orange
        "yellow" -> R.drawable.ic_pen_yellow
        "green" -> R.drawable.ic_pen_green
        "cyan" -> R.drawable.ic_pen_cyan
        "blue" -> R.drawable.ic_pen_blue
        "purple" -> R.drawable.ic_pen_purple
        "pink" -> R.drawable.ic_pen_pink
        else -> R.drawable.ic_pen_white
    }

    @DrawableRes
    fun fountainPen(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_fountain_white
        "black" -> R.drawable.ic_fountain_black
        "red" -> R.drawable.ic_fountain_red
        "orange" -> R.drawable.ic_fountain_orange
        "yellow" -> R.drawable.ic_fountain_yellow
        "green" -> R.drawable.ic_fountain_green
        "cyan" -> R.drawable.ic_fountain_cyan
        "blue" -> R.drawable.ic_fountain_blue
        "purple" -> R.drawable.ic_fountain_purple
        "pink" -> R.drawable.ic_fountain_pink
        else -> R.drawable.ic_fountain_white
    }

    @DrawableRes
    fun bulletMarker(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_marker_white
        "black" -> R.drawable.ic_marker_black
        "red" -> R.drawable.ic_marker_red
        "orange" -> R.drawable.ic_marker_orange
        "yellow" -> R.drawable.ic_marker_yellow
        "green" -> R.drawable.ic_marker_green
        "cyan" -> R.drawable.ic_marker_cyan
        "blue" -> R.drawable.ic_marker_blue
        "purple" -> R.drawable.ic_marker_purple
        "pink" -> R.drawable.ic_marker_pink
        else -> R.drawable.ic_marker_white
    }

    @DrawableRes
    fun highlighter(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_highlighter_white
        "black" -> R.drawable.ic_highlighter_black
        "red" -> R.drawable.ic_highlighter_red
        "orange" -> R.drawable.ic_highlighter_orange
        "yellow" -> R.drawable.ic_highlighter_yellow
        "green" -> R.drawable.ic_highlighter_green
        "cyan" -> R.drawable.ic_highlighter_cyan
        "blue" -> R.drawable.ic_highlighter_blue
        "purple" -> R.drawable.ic_highlighter_purple
        "pink" -> R.drawable.ic_highlighter_pink
        else -> R.drawable.ic_highlighter_yellow
    }

    @DrawableRes
    fun magicPen(colorArgb: Long): Int = when (KazhdyyInkColors.colorKey(colorArgb)) {
        "white" -> R.drawable.ic_magic_white
        "black" -> R.drawable.ic_magic_black
        "red" -> R.drawable.ic_magic_red
        "orange" -> R.drawable.ic_magic_orange
        "yellow" -> R.drawable.ic_magic_yellow
        "green" -> R.drawable.ic_magic_green
        "cyan" -> R.drawable.ic_magic_cyan
        "blue" -> R.drawable.ic_magic_blue
        "purple" -> R.drawable.ic_magic_purple
        "pink" -> R.drawable.ic_magic_pink
        else -> R.drawable.ic_magic_red
    }
}
