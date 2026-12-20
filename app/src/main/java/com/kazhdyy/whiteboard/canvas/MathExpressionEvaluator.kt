package com.kazhdyy.whiteboard.canvas

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Lightweight zero-dependency math parser for the Coordinate Axes & Graph Plotter.
 * Supports: +, -, *, /, ^, parentheses, variable x, constants pi/e, and sin/cos/tan/sqrt/abs/ln.
 */
object MathExpressionEvaluator {

    fun evaluate(rawExpression: String, xValue: Double): Double? {
        val cleaned = rawExpression
            .trim()
            .lowercase()
            .removePrefix("y=")
            .removePrefix("y =")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null

        return runCatching {
            val parser = Parser(cleaned, xValue)
            val value = parser.parseExpression()
            if (parser.hasRemaining() || value.isNaN() || value.isInfinite()) null else value
        }.getOrNull()
    }

    private class Parser(
        private val input: String,
        private val xValue: Double,
    ) {
        private var pos = 0

        fun hasRemaining(): Boolean = pos < input.length

        private fun peek(): Char? = if (pos < input.length) input[pos] else null

        private fun consume(expected: Char): Boolean {
            if (peek() == expected) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var value = parseTerm()
            while (true) {
                value = when {
                    consume('+') -> value + parseTerm()
                    consume('-') -> value - parseTerm()
                    else -> return value
                }
            }
        }

        private fun parseTerm(): Double {
            var value = parsePower()
            while (true) {
                value = when {
                    consume('*') -> value * parsePower()
                    consume('/') -> {
                        val denom = parsePower()
                        if (abs(denom) < 1e-9) Double.NaN else value / denom
                    }
                    // Implicit multiplication e.g. 2x or 2(x+1) or x(x-1)
                    peek() == 'x' || peek() == '(' -> value * parsePower()
                    else -> return value
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (consume('^')) {
                base.pow(parsePower())
            } else {
                base
            }
        }

        private fun parseUnary(): Double = when {
            consume('+') -> parseUnary()
            consume('-') -> -parseUnary()
            else -> parsePrimary()
        }

        private fun parsePrimary(): Double {
            if (consume('(')) {
                val inner = parseExpression()
                if (!consume(')')) throw IllegalArgumentException("Missing ')'")
                return inner
            }

            val start = pos
            val ch = peek() ?: throw IllegalArgumentException("Unexpected end")

            if (ch.isDigit() || ch == '.') {
                while (peek()?.let { it.isDigit() || it == '.' } == true) {
                    pos++
                }
                return input.substring(start, pos).toDouble()
            }

            if (ch.isLetter()) {
                while (peek()?.isLetter() == true) {
                    pos++
                }
                val ident = input.substring(start, pos)
                return when (ident) {
                    "x" -> xValue
                    "pi" -> Math.PI
                    "e" -> Math.E
                    else -> {
                        if (!consume('(')) throw IllegalArgumentException("Unknown symbol: $ident")
                        val arg = parseExpression()
                        if (!consume(')')) throw IllegalArgumentException("Missing ')' after $ident")
                        when (ident) {
                            "sin" -> sin(arg)
                            "cos" -> cos(arg)
                            "tan" -> tan(arg)
                            "sqrt" -> if (arg < 0) Double.NaN else sqrt(arg)
                            "abs" -> abs(arg)
                            "ln" -> if (arg <= 0) Double.NaN else ln(arg)
                            else -> throw IllegalArgumentException("Unsupported function: $ident")
                        }
                    }
                }
            }

            throw IllegalArgumentException("Unexpected char: $ch")
        }
    }
}
