package com.example

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh
import kotlin.math.E

enum class AngleMode { RAD, DEG }

class MathSyntaxException(message: String) : IllegalArgumentException(message)

object MathEngine {

    private sealed class Token {
        data class Num(val value: Double) : Token()
        data class Ident(val name: String) : Token()
        data class Op(val ch: Char) : Token()
        data object LParen : Token()
        data object RParen : Token()
        data object Comma : Token()
        data object Bang : Token()
    }

    private val unaryFunctions = setOf(
        "sin", "cos", "tan", "tg", "ctg", "cot", "sec", "csc",
        "asin", "arcsin", "acos", "arccos", "atan", "arctan", "acot", "arcctg",
        "sinh", "cosh", "tanh", "asinh", "acosh", "atanh",
        "sqrt", "cbrt", "abs", "ln", "log10", "lg", "log2", "exp",
        "floor", "ceil", "round", "sign", "sgn", "deg", "rad",
        "gamma", "fact", "sqr", "cube", "inv"
    )

    private val binaryFunctions = setOf(
        "root", "pow", "mod", "ncr", "npr", "gcd", "lcm", "min", "max", "hypot", "atan2"
    )

    // Functions that accept either 1 or 2 arguments
    private val variadicFunctions = setOf("log")

    private val allFunctions = unaryFunctions + binaryFunctions + variadicFunctions

    private val constantsAndVars = setOf("x", "pi", "e", "phi", "tau", "ans")

    private const val PHI = 1.618033988749895
    private const val TAU = 2.0 * PI

    fun compile(
        rawExpression: String,
        angleMode: AngleMode = AngleMode.RAD,
        ans: Double = 0.0
    ): (Double) -> Double {
        val cleaned = normalizeExpression(rawExpression)
        if (cleaned.isEmpty()) throw MathSyntaxException("Пустое выражение")

        val rawTokens = tokenize(cleaned)
        val tokens = insertImplicitMultiplication(rawTokens)
        val ast = Parser(tokens, angleMode, ans).parse()
        return { x -> ast.eval(x) }
    }

    /**
     * Compiles either an expression `f(x)` (representing `f(x) = 0`)
     * or an equation `LHS = RHS` (representing `LHS - RHS = 0`).
     */
    fun compileEquation(
        rawEquation: String,
        angleMode: AngleMode = AngleMode.RAD,
        ans: Double = 0.0
    ): (Double) -> Double {
        val parts = rawEquation.split("=")
        return when (parts.size) {
            1 -> compile(parts[0], angleMode, ans)
            2 -> {
                val lhsText = parts[0].trim()
                val rhsText = parts[1].trim()
                if (lhsText.isEmpty() || rhsText.isEmpty()) {
                    throw MathSyntaxException("Неполное уравнение")
                }
                val lhs = compile(lhsText, angleMode, ans)
                val rhs = compile(rhsText, angleMode, ans)
                val equationFn: (Double) -> Double = { x -> lhs(x) - rhs(x) }
                equationFn
            }
            else -> throw MathSyntaxException("Допустим только один знак '='")
        }
    }

    fun evaluateOnce(
        expression: String,
        angleMode: AngleMode = AngleMode.DEG,
        ans: Double = 0.0
    ): Double {
        val fn = compile(expression, angleMode, ans)
        return fn(0.0)
    }

    private fun normalizeExpression(raw: String): String {
        return raw
            .replace("×", "*")
            .replace("·", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", " pi ")
            .replace("φ", " phi ")
            .replace("τ", " tau ")
            .replace("²", "^2")
            .replace("³", "^3")
            .replace("⁻¹", "^(-1)")
            .replace("∛", " cbrt")
            .replace("√", " sqrt")
            .replace(";", ",")
            .trim()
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
                            val afterSign = if (next == '+' || next == '-') input.getOrNull(i + 2) else next
                            if (afterSign != null && afterSign.isDigit()) {
                                i++
                                if (input[i] == '+' || input[i] == '-') i++
                                while (i < input.length && input[i].isDigit()) i++
                            }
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
                ch == ',' -> {
                    result.add(Token.Comma)
                    i++
                }
                ch == '!' -> {
                    result.add(Token.Bang)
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
                    prev is Token.Bang ||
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
        private val angleMode: AngleMode,
        private val ans: Double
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
                    if (t.ch == '%') {
                        // Treat `%` as postfix percentage (÷100) when not followed by a value
                        val next = tokens.getOrNull(pos + 1)
                        val isBinary = next is Token.Num ||
                            next is Token.LParen ||
                            next is Token.Ident ||
                            (next is Token.Op && (next.ch == '+' || next.ch == '-'))
                        if (!isBinary) {
                            pos++
                            val lhs = left
                            left = object : Node {
                                override fun eval(x: Double): Double = lhs.eval(x) / 100.0
                            }
                            continue
                        }
                    }
                    pos++
                    val right = parseSignedFactor()
                    val op = t.ch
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
            val left = parsePostfix()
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

        private fun parsePostfix(): Node {
            var node = parsePrimary()
            while (true) {
                when (val t = peek()) {
                    is Token.Bang -> {
                        pos++
                        val inner = node
                        node = object : Node {
                            override fun eval(x: Double): Double = factorial(inner.eval(x))
                        }
                    }
                    is Token.Op -> {
                        if (t.ch == '%') {
                            val next = tokens.getOrNull(pos + 1)
                            val isBinary = next is Token.Num ||
                                next is Token.LParen ||
                                next is Token.Ident
                            if (!isBinary) {
                                pos++
                                val inner = node
                                node = object : Node {
                                    override fun eval(x: Double): Double = inner.eval(x) / 100.0
                                }
                                continue
                            }
                        }
                        break
                    }
                    else -> break
                }
            }
            return node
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
                        "phi" -> object : Node {
                            override fun eval(x: Double): Double = PHI
                        }
                        "tau" -> object : Node {
                            override fun eval(x: Double): Double = TAU
                        }
                        "ans" -> object : Node {
                            override fun eval(x: Double): Double = ans
                        }
                        in allFunctions -> {
                            if (peek() != Token.LParen) {
                                throw MathSyntaxException("После ${t.name} нужны скобки ()")
                            }
                            pos++
                            val args = mutableListOf<Node>()
                            args.add(parseExpr())
                            while (peek() == Token.Comma) {
                                pos++
                                args.add(parseExpr())
                            }
                            if (peek() != Token.RParen) {
                                throw MathSyntaxException("Не закрыта скобка у ${t.name}")
                            }
                            pos++
                            buildFunctionNode(t.name, args)
                        }
                        else -> throw MathSyntaxException("Неизвестно: ${t.name}")
                    }
                }
                else -> throw MathSyntaxException("Ошибка синтаксиса")
            }
        }

        private fun buildFunctionNode(name: String, args: List<Node>): Node {
            val toRad: (Double) -> Double = { v ->
                if (angleMode == AngleMode.DEG) Math.toRadians(v) else v
            }
            val fromRad: (Double) -> Double = { v ->
                if (angleMode == AngleMode.DEG) Math.toDegrees(v) else v
            }

            if (name in binaryFunctions) {
                if (args.size != 2) {
                    throw MathSyntaxException("$name ожидает 2 аргумента через ','")
                }
                val aNode = args[0]
                val bNode = args[1]
                return object : Node {
                    override fun eval(x: Double): Double {
                        val a = aNode.eval(x)
                        val b = bNode.eval(x)
                        return when (name) {
                            "root" -> nthRoot(a, b)
                            "pow" -> a.pow(b)
                            "mod" -> a % b
                            "ncr" -> combinations(a, b)
                            "npr" -> permutations(a, b)
                            "gcd" -> gcdDouble(a, b)
                            "lcm" -> lcmDouble(a, b)
                            "min" -> min(a, b)
                            "max" -> max(a, b)
                            "hypot" -> hypot(a, b)
                            "atan2" -> fromRad(atan2(a, b))
                            else -> Double.NaN
                        }
                    }
                }
            }

            if (name == "log") {
                return when (args.size) {
                    1 -> {
                        val arg = args[0]
                        object : Node {
                            override fun eval(x: Double): Double = log10(arg.eval(x))
                        }
                    }
                    2 -> {
                        val baseNode = args[0]
                        val valNode = args[1]
                        object : Node {
                            override fun eval(x: Double): Double {
                                val base = baseNode.eval(x)
                                val value = valNode.eval(x)
                                if (base <= 0.0 || base == 1.0 || value <= 0.0) return Double.NaN
                                return ln(value) / ln(base)
                            }
                        }
                    }
                    else -> throw MathSyntaxException("log принимает 1 или 2 аргумента")
                }
            }

            if (args.size != 1) {
                throw MathSyntaxException("$name ожидает 1 аргумент")
            }
            val arg = args[0]
            return object : Node {
                override fun eval(x: Double): Double {
                    val v = arg.eval(x)
                    return when (name) {
                        "sin" -> sin(toRad(v))
                        "cos" -> cos(toRad(v))
                        "tan", "tg" -> tan(toRad(v))
                        "ctg", "cot" -> 1.0 / tan(toRad(v))
                        "sec" -> 1.0 / cos(toRad(v))
                        "csc" -> 1.0 / sin(toRad(v))
                        "asin", "arcsin" -> fromRad(asin(v))
                        "acos", "arccos" -> fromRad(acos(v))
                        "atan", "arctan" -> fromRad(atan(v))
                        "acot", "arcctg" -> fromRad(PI / 2.0 - atan(v))
                        "sinh" -> sinh(v)
                        "cosh" -> cosh(v)
                        "tanh" -> tanh(v)
                        "asinh" -> ln(v + sqrt(v * v + 1.0))
                        "acosh" -> if (v < 1.0) Double.NaN else ln(v + sqrt(v * v - 1.0))
                        "atanh" -> if (abs(v) >= 1.0) Double.NaN else 0.5 * ln((1.0 + v) / (1.0 - v))
                        "sqrt" -> sqrt(v)
                        "cbrt" -> cbrt(v)
                        "abs" -> abs(v)
                        "ln" -> ln(v)
                        "log10", "lg" -> log10(v)
                        "log2" -> log2(v)
                        "exp" -> exp(v)
                        "floor" -> floor(v)
                        "ceil" -> ceil(v)
                        "round" -> round(v)
                        "sign", "sgn" -> sign(v)
                        "deg" -> Math.toDegrees(v)
                        "rad" -> Math.toRadians(v)
                        "gamma" -> gamma(v)
                        "fact" -> factorial(v)
                        "sqr" -> v * v
                        "cube" -> v * v * v
                        "inv" -> 1.0 / v
                        else -> Double.NaN
                    }
                }
            }
        }
    }

    private fun nthRoot(degree: Double, value: Double): Double {
        if (!degree.isFinite() || !value.isFinite() || degree == 0.0) return Double.NaN
        if (value == 0.0) return if (degree > 0.0) 0.0 else Double.POSITIVE_INFINITY
        if (value > 0.0) return value.pow(1.0 / degree)
        // Allow odd integer roots of negative values (e.g. root(3, -8) = -2)
        val rounded = round(degree)
        if (abs(degree - rounded) < 1e-12 && abs(rounded) % 2.0 == 1.0) {
            return -(-value).pow(1.0 / rounded)
        }
        return Double.NaN
    }

    private fun factorial(v: Double): Double {
        if (!v.isFinite()) return Double.NaN
        val rounded = round(v)
        if (abs(v - rounded) < 1e-12) {
            val n = rounded.toLong()
            if (n < 0) return Double.NaN
            if (n > 170) return Double.POSITIVE_INFINITY
            var acc = 1.0
            for (i in 2L..n) acc *= i.toDouble()
            return acc
        }
        return gamma(v + 1.0)
    }

    private fun gamma(z: Double): Double {
        // Lanczos approximation
        if (!z.isFinite()) return Double.NaN
        if (z < 0.5) {
            val s = sin(PI * z)
            if (abs(s) < 1e-15) return Double.NaN
            return PI / (s * gamma(1.0 - z))
        }
        val p = doubleArrayOf(
            676.5203681218851,
            -1259.1392167224028,
            771.32342877765313,
            -176.61502916214059,
            12.507343278686905,
            -0.13857109526572012,
            9.9843695780195716e-6,
            1.5056327351493116e-7
        )
        val tBase = z - 1.0
        var x = 0.99999999999980993
        for (i in p.indices) {
            x += p[i] / (tBase + i + 1.0)
        }
        val t = tBase + p.size - 0.5
        return sqrt(2.0 * PI) * t.pow(tBase + 0.5) * exp(-t) * x
    }

    private fun combinations(n: Double, k: Double): Double {
        val ni = round(n)
        val ki = round(k)
        if (abs(n - ni) > 1e-9 || abs(k - ki) > 1e-9) return Double.NaN
        val nLong = ni.toLong()
        var kLong = ki.toLong()
        if (nLong < 0 || kLong < 0 || kLong > nLong) return Double.NaN
        if (kLong > nLong - kLong) kLong = nLong - kLong
        var res = 1.0
        for (i in 1L..kLong) {
            res = res * (nLong - kLong + i) / i
        }
        return res
    }

    private fun permutations(n: Double, k: Double): Double {
        val ni = round(n)
        val ki = round(k)
        if (abs(n - ni) > 1e-9 || abs(k - ki) > 1e-9) return Double.NaN
        val nLong = ni.toLong()
        val kLong = ki.toLong()
        if (nLong < 0 || kLong < 0 || kLong > nLong) return Double.NaN
        var res = 1.0
        for (i in 0L until kLong) {
            res *= (nLong - i).toDouble()
        }
        return res
    }

    private fun gcdDouble(a: Double, b: Double): Double {
        var x = abs(round(a)).toLong()
        var y = abs(round(b)).toLong()
        while (y != 0L) {
            val t = x % y
            x = y
            y = t
        }
        return x.toDouble()
    }

    private fun lcmDouble(a: Double, b: Double): Double {
        val x = abs(round(a)).toLong()
        val y = abs(round(b)).toLong()
        if (x == 0L || y == 0L) return 0.0
        val g = gcdDouble(x.toDouble(), y.toDouble()).toLong()
        return ((x / g) * y).toDouble()
    }
}
