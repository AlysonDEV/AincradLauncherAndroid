package com.aincrad.launcher.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object QuickMath {

    private val formatter = DecimalFormat("#.######", DecimalFormatSymbols(Locale.US))

    fun evaluate(input: String): String? {
        val clean = input.replace(" ", "").replace(',', '.')
        if (clean.isEmpty()) return null
        if (!clean.any { it == '+' || it == '-' || it == '*' || it == '/' }) return null
        if (clean.any { it !in "0123456789+-*/.()" }) return null

        return try {
            val parser = Parser(clean)
            val value = parser.parseExpression()
            if (!parser.isAtEnd() || value.isNaN() || value.isInfinite()) {
                null
            } else {
                formatter.format(value)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= src.length

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < src.length) {
                when (src[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> return x
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (pos < src.length) {
                when (src[pos]) {
                    '*' -> { pos++; x *= parseFactor() }
                    '/' -> {
                        pos++
                        val d = parseFactor()
                        if (d == 0.0) throw ArithmeticException("Division by zero")
                        x /= d
                    }
                    else -> return x
                }
            }
            return x
        }

        private fun parseFactor(): Double {
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end")
            return when (src[pos]) {
                '+' -> { pos++; parseFactor() }
                '-' -> { pos++; -parseFactor() }
                '(' -> {
                    pos++
                    val v = parseExpression()
                    if (pos >= src.length || src[pos] != ')') {
                        throw IllegalArgumentException("Missing ')'")
                    }
                    pos++
                    v
                }
                else -> parseNumber()
            }
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (pos < src.length) {
                val c = src[pos]
                if (c in '0'..'9') {
                    pos++
                } else if (c == '.' && !hasDot) {
                    hasDot = true
                    pos++
                } else {
                    break
                }
            }
            if (start == pos) throw IllegalArgumentException("Expected number")
            return src.substring(start, pos).toDouble()
        }
    }
}
