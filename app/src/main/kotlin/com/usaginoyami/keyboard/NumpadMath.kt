package com.usaginoyami.keyboard

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Conta do teclado numérico (Kotlin puro, testável na JVM).
 * Lê a expressão que termina no cursor ("12+3×4"), calcula e devolve o resultado em pt-BR ("24").
 * `+ - × ÷ ( ) %`; "200+10%" = 220 (porcentagem sobre o valor da esquerda, como nas calculadoras de bolso).
 */
object NumpadMath {

    class Match(
        /** Quantos caracteres antes do cursor formam a expressão. */
        val consumed: Int,
        /** Resultado já formatado ("1234,5"). */
        val result: String,
    )

    private const val ALLOWED = "0123456789.,+-−×÷*/()% "
    private const val MAX_LEN = 60

    /** Procura a expressão no fim do texto. Devolve null se não houver conta válida com pelo menos uma operação. */
    fun findAndEvaluate(before: String): Match? {
        var start = before.length
        while (start > 0 && before[start - 1] in ALLOWED && before.length - start < MAX_LEN) start--
        // Se o trecho todo não fecha (ex.: "12 34+5"), vai tirando o começo até achar uma conta que fecha.
        var s = start
        while (s < before.length) {
            if (before[s] == ' ') {
                s++
                continue
            }
            val candidate = before.substring(s)
            val parser = Parser(candidate)
            val value = parser.run()
            if (value != null && parser.ops > 0) {
                val text = format(value) ?: return null
                return Match(candidate.length, text)
            }
            s++
        }
        return null
    }

    fun format(value: Double): String? {
        if (value.isNaN() || value.isInfinite() || kotlin.math.abs(value) > 1e15) return null
        val text = BigDecimal(value).setScale(10, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        return text.replace('.', ',')
    }

    private class Bad : Exception()

    private class Num(val v: Double, val pct: Boolean)

    private class Parser(private val s: String) {
        private var i = 0
        var ops = 0
            private set

        fun run(): Double? = try {
            val v = expr()
            if (peek() != null) null else v
        } catch (e: Bad) {
            null
        }

        private fun peek(): Char? {
            while (i < s.length && s[i] == ' ') i++
            return s.getOrNull(i)
        }

        private fun expr(): Double {
            var acc = term().v
            while (true) {
                val c = peek()
                if (c != '+' && c != '-' && c != '−') return acc
                i++
                ops++
                val t = term()
                // "200 + 10%" soma 10% de 200.
                val operand = if (t.pct) acc * t.v else t.v
                acc = if (c == '+') acc + operand else acc - operand
            }
        }

        private fun term(): Num {
            var left = unary()
            while (true) {
                val c = peek()
                if (c != '×' && c != '÷' && c != '*' && c != '/') return left
                i++
                ops++
                val right = unary()
                left = if (c == '×' || c == '*') {
                    Num(left.v * right.v, false)
                } else {
                    if (right.v == 0.0) throw Bad()
                    Num(left.v / right.v, false)
                }
            }
        }

        private fun unary(): Num {
            val c = peek()
            if (c == '-' || c == '−') {
                i++
                val u = unary()
                return Num(-u.v, u.pct)
            }
            if (c == '+') {
                i++
                return unary()
            }
            val p = primary()
            if (peek() == '%') {
                i++
                ops++
                return Num(p / 100.0, true)
            }
            return Num(p, false)
        }

        private fun primary(): Double {
            if (peek() == '(') {
                i++
                val v = expr()
                if (peek() != ')') throw Bad()
                i++
                return v
            }
            return number()
        }

        private fun number(): Double {
            peek()
            val start = i
            var digits = 0
            var sep = false
            while (i < s.length) {
                val c = s[i]
                if (c in '0'..'9') {
                    digits++
                } else if ((c == ',' || c == '.') && !sep) {
                    sep = true
                } else {
                    break
                }
                i++
            }
            if (digits == 0) throw Bad()
            return s.substring(start, i).replace(',', '.').toDouble()
        }
    }

    /** Só para os testes: calcula uma expressão inteira (null se inválida). */
    fun evaluate(expr: String): String? {
        val p = Parser(expr)
        val v = p.run() ?: return null
        return format(v)
    }
}
