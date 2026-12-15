package com.example

import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

enum class AngleMode { RAD, DEG }

class MathSyntaxException(message: String) : IllegalArgumentException(message)

object MathEngine {

    private sealed class Token {
        data class Num(val value: Double) : Token()
        data class Ident(val name: String) : Token()
        data class Op(val ch: Char) : Token()
        data object LParen : Token()
        data object RParen : Token()
    }

    private val functions = setOf(
        "sin", "cos", "tan", "tg", "ctg", "cot",
        "asin", "acos", "atan",
        "sinh", "cosh", "tanh",
        "sqrt", "abs", "ln", "log", "log10", "exp",
        "floor", "ceil", "round"
    )

    private val constantsAndVars = setOf("x", "pi", "e")

    fun compile(rawExpression: String, angleMode: AngleMode = AngleMode.RAD): (Double) -> Double {
        val cleaned = rawExpression
            .replace("×", "*")
            .replace("·", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", " pi ")
            .replace("√", " sqrt")
            .replace(",", ".")
            .trim()

        if (cleaned.isEmpty()) throw MathSyntaxException("Пустое выражение")

        val rawTokens = tokenize(cleaned)
        val tokens = insertImplicitMultiplication(rawTokens)
        val ast = Parser(tokens, angleMode).parse()
        return { x -> ast.eval(x) }
    }

    fun evaluateOnce(expression: String, angleMode: AngleMode = AngleMode.DEG): Double {
        val fn = compile(expression, angleMode)
        return fn(0.0)
    }

    private fun tokenize(input: String): List<Token> {
        val result = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() || ch == '.' -> {
                    val start = i
                    var hasDot = false
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') {
                            if (hasDot) throw MathSyntaxException("Лишняя точка в числе")
                            hasDot = true
                        }
                        i++
                    }
                    // Поддержка научной нотации вида 1e-5
                    if (i < input.length && (input[i] == 'e' || input[i] == 'E')) {
                        val next = input.getOrNull(i + 1)
                        if (next != null && (next.isDigit() || next == '+' || next == '-')) {
                            i++
                            if (input[i] == '+' || input[i] == '-') i++
                            if (i >= input.length || !input[i].isDigit()) {
                                throw MathSyntaxException("Некорректная степень числа")
                            }
                            while (i < input.length && input[i].isDigit()) i++
                        }
                    }
                    val num = input.substring(start, i).toDoubleOrNull()
                        ?: throw MathSyntaxException("Ошибка в числе")
                    result.add(Token.Num(num))
                }
                ch.isLetter() -> {
                    val start = i
                    while (i < input.length && input[i].isLetterOrDigit()) i++
                    val ident = input.substring(start, i).lowercase()
                    result.add(Token.Ident(ident))
                }
                ch == '(' -> {
                    result.add(Token.LParen)
                    i++
                }
                ch == ')' -> {
                    result.add(Token.RParen)
                    i++
                }
                ch in charArrayOf('+', '-', '*', '/', '^', '%') -> {
                    result.add(Token.Op(ch))
                    i++
                }
                else -> throw MathSyntaxException("Неизвестный символ: $ch")
            }
        }
        return result
    }

    private fun insertImplicitMultiplication(tokens: List<Token>): List<Token> {
        if (tokens.isEmpty()) return tokens
        val out = mutableListOf<Token>()
        for (idx in tokens.indices) {
            val curr = tokens[idx]
            if (idx > 0) {
                val prev = tokens[idx - 1]
                val prevIsValue = prev is Token.Num ||
                    prev is Token.RParen ||
                    (prev is Token.Ident && prev.name in constantsAndVars)

                val currStartsValueOrFunc = curr is Token.Num ||
                    curr is Token.LParen ||
                    curr is Token.Ident

                if (prevIsValue && currStartsValueOrFunc) {
                    out.add(Token.Op('*'))
                }
            }
            out.add(curr)
        }
        return out
    }

    private interface Node {
        fun eval(x: Double): Double
    }

    private class Parser(
        private val tokens: List<Token>,
        private val angleMode: AngleMode
    ) {
        private var pos = 0

        fun parse(): Node {
            val node = parseExpr()
            if (pos < tokens.size) {
                throw MathSyntaxException("Лишние символы в конце")
            }
            return node
        }

        private fun peek(): Token? = tokens.getOrNull(pos)

        private fun parseExpr(): Node {
            var left = parseTerm()
            while (true) {
                val t = peek()
                if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                    pos++
                    val right = parseTerm()
                    val op = t.ch
                    // Фиксируем неизменяемую ссылку lhs, предотвращая StackOverflowError
                    val lhs = left
                    left = object : Node {
                        override fun eval(x: Double): Double =
                            if (op == '+') lhs.eval(x) + right.eval(x)
                            else lhs.eval(x) - right.eval(x)
                    }
                } else break
            }
            return left
        }

        private fun parseTerm(): Node {
            var left = parseSignedFactor()
            while (true) {
                val t = peek()
                if (t is Token.Op && (t.ch == '*' || t.ch == '/' || t.ch == '%')) {
                    pos++
                    val right = parseSignedFactor()
                    val op = t.ch
                    // Фиксируем неизменяемую ссылку lhs, предотвращая бесконечную рекурсию
                    val lhs = left
                    left = object : Node {
                        override fun eval(x: Double): Double = when (op) {
                            '*' -> lhs.eval(x) * right.eval(x)
                            '/' -> lhs.eval(x) / right.eval(x)
                            else -> lhs.eval(x) % right.eval(x)
                        }
                    }
                } else break
            }
            return left
        }

        private fun parseSignedFactor(): Node {
            val t = peek()
            if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                pos++
                val inner = parseSignedFactor()
                return if (t.ch == '-') {
                    object : Node {
                        override fun eval(x: Double): Double = -inner.eval(x)
                    }
                } else inner
            }
            return parsePower()
        }

        private fun parsePower(): Node {
            val left = parsePrimary()
            val t = peek()
            if (t is Token.Op && t.ch == '^') {
                pos++
                val right = parseSignedFactor()
                return object : Node {
                    override fun eval(x: Double): Double = left.eval(x).pow(right.eval(x))
                }
            }
            return left
        }

        private fun parsePrimary(): Node {
            val t = peek() ?: throw MathSyntaxException("Неожиданный конец выражения")
            return when (t) {
                is Token.Num -> {
                    pos++
                    object : Node {
                        override fun eval(x: Double): Double = t.value
                    }
                }
                is Token.LParen -> {
                    pos++
                    val inner = parseExpr()
                    if (peek() != Token.RParen) {
                        throw MathSyntaxException("Не закрыта скобка")
                    }
                    pos++
                    inner
                }
                is Token.Ident -> {
                    pos++
                    when (t.name) {
                        "x" -> object : Node {
                            override fun eval(x: Double): Double = x
                        }
                        "pi" -> object : Node {
                            override fun eval(x: Double): Double = PI
                        }
                        "e" -> object : Node {
                            override fun eval(x: Double): Double = E
                        }
                        in functions -> {
                            if (peek() != Token.LParen) {
                                throw MathSyntaxException("После ${t.name} нужны скобки ()")
                            }
                            pos++
                            val arg = parseExpr()
                            if (peek() != Token.RParen) {
                                throw MathSyntaxException("Не закрыта скобка у ${t.name}")
                            }
                            pos++
                            buildFunctionNode(t.name, arg)
                        }
                        else -> throw MathSyntaxException("Неизвестно: ${t.name}")
                    }
                }
                else -> throw MathSyntaxException("Ошибка синтаксиса")
            }
        }

        private fun buildFunctionNode(name: String, arg: Node): Node {
            val toRad: (Double) -> Double = { v ->
                if (angleMode == AngleMode.DEG) Math.toRadians(v) else v
            }
            val fromRad: (Double) -> Double = { v ->
                if (angleMode == AngleMode.DEG) Math.toDegrees(v) else v
            }
            return object : Node {
                override fun eval(x: Double): Double {
                    val v = arg.eval(x)
                    return when (name) {
                        "sin" -> sin(toRad(v))
                        "cos" -> cos(toRad(v))
                        "tan", "tg" -> tan(toRad(v))
                        "ctg", "cot" -> 1.0 / tan(toRad(v))
                        "asin" -> fromRad(asin(v))
                        "acos" -> fromRad(acos(v))
                        "atan" -> fromRad(atan(v))
                        "sinh" -> sinh(v)
                        "cosh" -> cosh(v)
                        "tanh" -> tanh(v)
                        "sqrt" -> sqrt(v)
                        "abs" -> abs(v)
                        "ln" -> ln(v)
                        "log", "log10" -> log10(v)
                        "exp" -> exp(v)
                        "floor" -> floor(v)
                        "ceil" -> ceil(v)
                        "round" -> round(v)
                        else -> Double.NaN
                    }
                }
            }
        }
    }
}
