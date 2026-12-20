package com.kazhdyy.whiteboard.canvas

/**
 * Lightweight, 100% offline math & formula formatter.
 * Converts recognized handwriting tokens like `x^2 + y^2 = r^2`, `sqrt(x)`,
 * `H_2O`, `<=`, `pi`, `theta`, `+-` into clean Unicode textbook notation
 * while leaving normal English prose completely untouched.
 */
object MathTextFormatter {

    private val SUPERSCRIPTS = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ', 'x' to 'ˣ', 'y' to 'ʸ',
    )

    private val SUBSCRIPTS = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'n' to 'ₙ', 'i' to 'ᵢ', 'x' to 'ₓ', 'a' to 'ₐ', 'e' to 'ₑ',
    )

    private val POWER_REGEX = Regex("""\^([0-9+\-nixy]+)""")
    private val SUB_REGEX = Regex("""_([0-9+\-nixae]+)""")
    private val SQRT_PAREN_REGEX = Regex("""\bsqrt\s*\(([^)]+)\)""", RegexOption.IGNORE_CASE)
    private val SQRT_WORD_REGEX = Regex("""\bsqrt\s+([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE)
    private val MUL_REGEX = Regex("""(?<=[0-9A-Za-z)])\s*\*\s*(?=[0-9A-Za-z(])""")

    private val SYMBOL_WORDS = listOf(
        Regex("""\binfinity\b""", RegexOption.IGNORE_CASE) to "∞",
        Regex("""\binfty\b""", RegexOption.IGNORE_CASE) to "∞",
        Regex("""\btheta\b""", RegexOption.IGNORE_CASE) to "θ",
        Regex("""\balpha\b""", RegexOption.IGNORE_CASE) to "α",
        Regex("""\bbeta\b""", RegexOption.IGNORE_CASE) to "β",
        Regex("""\bgamma\b""", RegexOption.IGNORE_CASE) to "γ",
        Regex("""\bdelta\b""", RegexOption.IGNORE_CASE) to "Δ",
        Regex("""\blambda\b""", RegexOption.IGNORE_CASE) to "λ",
        Regex("""\bsigma\b""", RegexOption.IGNORE_CASE) to "σ",
        Regex("""\bomega\b""", RegexOption.IGNORE_CASE) to "Ω",
        Regex("""\bphi\b""", RegexOption.IGNORE_CASE) to "φ",
        Regex("""\bmu\b""", RegexOption.IGNORE_CASE) to "μ",
        Regex("""\bpi\b""", RegexOption.IGNORE_CASE) to "π",
        Regex("""\bsum\b""", RegexOption.IGNORE_CASE) to "∑",
        Regex("""\bint\b""", RegexOption.IGNORE_CASE) to "∫",
    )

    fun format(raw: String): String {
        var out = raw.trim()
        if (out.isEmpty()) return out

        // Multi-char operators
        out = out
            .replace("<->", "↔")
            .replace("->", "→")
            .replace("<-", "←")
            .replace("<=", "≤")
            .replace(">=", "≥")
            .replace("!=", "≠")
            .replace("+-", "±")
            .replace("+/-", "±")

        // Roots
        out = SQRT_PAREN_REGEX.replace(out) { m -> "√(${m.groupValues[1].trim()})" }
        out = SQRT_WORD_REGEX.replace(out) { m -> "√${m.groupValues[1]}" }

        // Superscripts & subscripts
        out = POWER_REGEX.replace(out) { m ->
            m.groupValues[1].map { SUPERSCRIPTS[it] ?: it }.joinToString("")
        }
        out = SUB_REGEX.replace(out) { m ->
            m.groupValues[1].map { SUBSCRIPTS[it] ?: it }.joinToString("")
        }

        // Multiplication sign in math expressions
        out = MUL_REGEX.replace(out, " × ")

        // Standalone Greek & calculus keywords
        for ((regex, symbol) in SYMBOL_WORDS) {
            out = regex.replace(out, symbol)
        }

        return out
    }
}
