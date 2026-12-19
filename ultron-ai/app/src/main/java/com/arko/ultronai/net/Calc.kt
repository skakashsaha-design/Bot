package com.arko.ultronai.net

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Small offline expression evaluator: + - * / % ^ ( ) and sqrt sin cos tan ln log abs, pi, e. */
class Calc(private val s: String) {
    private var i = 0

    fun parse(): Double {
        val v = expr()
        skip()
        if (i < s.length) throw IllegalArgumentException("Unexpected '" + s[i] + "'")
        return v
    }

    private fun skip() { while (i < s.length && s[i] == ' ') i++ }
    private fun peek(): Char { skip(); return if (i < s.length) s[i] else '\u0000' }

    private fun expr(): Double {
        var v = term()
        while (true) {
            val c = peek()
            if (c == '+') { i++; v += term() }
            else if (c == '-') { i++; v -= term() }
            else return v
        }
    }

    private fun term(): Double {
        var v = power()
        while (true) {
            val c = peek()
            if (c == '*') { i++; v *= power() }
            else if (c == '/') {
                i++
                val d = power()
                if (d == 0.0) throw ArithmeticException("Division by zero")
                v /= d
            }
            else if (c == '%') { i++; v %= power() }
            else return v
        }
    }

    private fun power(): Double {
        val base = unary()
        if (peek() == '^') { i++; return base.pow(power()) }
        return base
    }

    private fun unary(): Double {
        val c = peek()
        if (c == '-') { i++; return -unary() }
        if (c == '+') { i++; return unary() }
        return primary()
    }

    private fun primary(): Double {
        val c = peek()
        if (c == '(') {
            i++
            val v = expr()
            if (peek() != ')') throw IllegalArgumentException("Missing )")
            i++
            return v
        }
        if (c.isDigit() || c == '.') {
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            return s.substring(st, i).toDouble()
        }
        if (c.isLetter()) {
            val st = i
            while (i < s.length && s[i].isLetter()) i++
            val name = s.substring(st, i).lowercase(Locale.ROOT)
            if (peek() == '(') {
                i++
                val a = expr()
                if (peek() != ')') throw IllegalArgumentException("Missing )")
                i++
                return when (name) {
                    "sqrt" -> sqrt(a)
                    "sin" -> sin(a)
                    "cos" -> cos(a)
                    "tan" -> tan(a)
                    "ln" -> ln(a)
                    "log" -> log10(a)
                    "abs" -> abs(a)
                    else -> throw IllegalArgumentException("Unknown function $name")
                }
            }
            return when (name) {
                "pi" -> Math.PI
                "e" -> Math.E
                else -> throw IllegalArgumentException("Unknown name $name")
            }
        }
        throw IllegalArgumentException("Unexpected input")
    }

    companion object {
        fun format(v: Double): String {
            if (v.isNaN() || v.isInfinite()) return "Not a number"
            if (v == Math.rint(v) && abs(v) < 1e15) return v.toLong().toString()
            return DecimalFormat("0.##########", DecimalFormatSymbols(Locale.US)).format(v)
        }
    }
}
