package com.example

import kotlin.math.abs
import kotlin.math.max

data class NewtonStep(
    val iteration: Int,
    val x: Double,
    val fx: Double,
    val dfx: Double,
    val nextX: Double
)

sealed interface NewtonResult {
    data class Converged(
        val root: Double,
        val fx: Double,
        val iterations: Int,
        val steps: List<NewtonStep>
    ) : NewtonResult

    data class Failed(
        val reason: String,
        val lastX: Double?,
        val steps: List<NewtonStep>
    ) : NewtonResult
}

object NewtonSolver {

    fun derivative(fn: (Double) -> Double, x: Double): Double {
        val h = max(1e-7, abs(x) * 1e-7)
        val fp = safeEval(fn, x + h)
        val fm = safeEval(fn, x - h)
        if (fp.isFinite() && fm.isFinite()) {
            return (fp - fm) / (2.0 * h)
        }
        val f0 = safeEval(fn, x)
        if (fp.isFinite() && f0.isFinite()) {
            return (fp - f0) / h
        }
        if (fm.isFinite() && f0.isFinite()) {
            return (f0 - fm) / h
        }
        return Double.NaN
    }

    fun solve(
        equation: String,
        initialGuess: Double,
        angleMode: AngleMode = AngleMode.RAD,
        ans: Double = 0.0,
        tolerance: Double = 1e-9,
        maxIterations: Int = 50
    ): NewtonResult {
        if (equation.isBlank()) {
            return NewtonResult.Failed("Введите уравнение", null, emptyList())
        }
        if (!initialGuess.isFinite()) {
            return NewtonResult.Failed("Некорректное x₀", null, emptyList())
        }

        val fn = try {
            MathEngine.compileEquation(equation, angleMode, ans)
        } catch (e: Exception) {
            return NewtonResult.Failed(e.message ?: "Ошибка синтаксиса", null, emptyList())
        }

        return solveCompiled(fn, initialGuess, tolerance, maxIterations)
    }

    fun solveCompiled(
        fn: (Double) -> Double,
        initialGuess: Double,
        tolerance: Double = 1e-9,
        maxIterations: Int = 50
    ): NewtonResult {
        val steps = mutableListOf<NewtonStep>()
        var x = initialGuess

        for (i in 1..maxIterations) {
            val fx = safeEval(fn, x)
            if (!fx.isFinite()) {
                return NewtonResult.Failed(
                    reason = "f(x) не определена в точке x = $x",
                    lastX = x,
                    steps = steps
                )
            }

            if (abs(fx) <= tolerance) {
                return NewtonResult.Converged(
                    root = x,
                    fx = fx,
                    iterations = i - 1,
                    steps = steps
                )
            }

            val dfx = derivative(fn, x)
            if (!dfx.isFinite() || abs(dfx) < 1e-14) {
                return NewtonResult.Failed(
                    reason = "Производная f'(x) ≈ 0 — смените x₀",
                    lastX = x,
                    steps = steps
                )
            }

            val rawDelta = fx / dfx
            var nextX = x - rawDelta

            // Mild backtracking damping when full Newton step lands outside domain or blows up
            var nextFx = safeEval(fn, nextX)
            if (!nextFx.isFinite()) {
                var alpha = 0.5
                var recovered = false
                repeat(8) {
                    val candidate = x - alpha * rawDelta
                    val cf = safeEval(fn, candidate)
                    if (cf.isFinite()) {
                        nextX = candidate
                        nextFx = cf
                        recovered = true
                        return@repeat
                    }
                    alpha *= 0.5
                }
                if (!recovered) {
                    return NewtonResult.Failed(
                        reason = "Шаг вышел за область определения",
                        lastX = x,
                        steps = steps
                    )
                }
            }

            steps.add(
                NewtonStep(
                    iteration = i,
                    x = x,
                    fx = fx,
                    dfx = dfx,
                    nextX = nextX
                )
            )

            val stepSize = abs(nextX - x)
            x = nextX

            if (!x.isFinite()) {
                return NewtonResult.Failed("Метод разошёлся", null, steps)
            }

            val residual = safeEval(fn, x)
            if (stepSize <= tolerance * max(1.0, abs(x)) || (residual.isFinite() && abs(residual) <= tolerance)) {
                return NewtonResult.Converged(
                    root = x,
                    fx = residual,
                    iterations = i,
                    steps = steps
                )
            }
        }

        val finalFx = safeEval(fn, x)
        return if (finalFx.isFinite() && abs(finalFx) <= max(tolerance * 100.0, 1e-6)) {
            NewtonResult.Converged(
                root = x,
                fx = finalFx,
                iterations = maxIterations,
                steps = steps
            )
        } else {
            NewtonResult.Failed(
                reason = "Нет сходимости за $maxIterations итераций",
                lastX = x,
                steps = steps
            )
        }
    }

    /**
     * Scans [rangeStart, rangeEnd] to find starting seeds (sign changes & near-zero dips),
     * refines each with Newton's method, and returns sorted unique roots.
     */
    fun findMultipleRoots(
        equation: String,
        angleMode: AngleMode = AngleMode.RAD,
        ans: Double = 0.0,
        rangeStart: Double = -10.0,
        rangeEnd: Double = 10.0,
        samples: Int = 400,
        tolerance: Double = 1e-9
    ): Result<List<Double>> {
        val fn = try {
            MathEngine.compileEquation(equation, angleMode, ans)
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val roots = mutableListOf<Double>()
        val step = (rangeEnd - rangeStart) / samples.toDouble()

        fun addUniqueRoot(r: Double) {
            if (!r.isFinite() || r < rangeStart - 0.5 || r > rangeEnd + 0.5) return
            val verify = safeEval(fn, r)
            if (!verify.isFinite() || abs(verify) > 1e-5) return
            val clean = if (abs(r) < 1e-10) 0.0 else r
            if (roots.none { abs(it - clean) < 1e-4 }) {
                roots.add(clean)
            }
        }

        var prevX = rangeStart
        var prevY = safeEval(fn, prevX)
        for (i in 1..samples) {
            val currX = rangeStart + i * step
            val currY = safeEval(fn, currX)
            if (prevY.isFinite() && currY.isFinite()) {
                if (abs(prevY) < 1e-6) {
                    val res = solveCompiled(fn, prevX, tolerance, 40)
                    if (res is NewtonResult.Converged) addUniqueRoot(res.root)
                }
                if ((prevY < 0.0 && currY > 0.0) || (prevY > 0.0 && currY < 0.0)) {
                    // Guard against vertical asymptote sign flip (like tan(x) or 1/x)
                    val midY = safeEval(fn, (prevX + currX) * 0.5)
                    if (midY.isFinite() && abs(midY) < max(abs(prevY), abs(currY)) * 5.0) {
                        val seed = (prevX + currX) * 0.5
                        val res = solveCompiled(fn, seed, tolerance, 40)
                        if (res is NewtonResult.Converged) addUniqueRoot(res.root)
                    }
                }
            }
            prevX = currX
            prevY = currY
        }

        roots.sort()
        return Result.success(roots)
    }

    private fun safeEval(fn: (Double) -> Double, x: Double): Double {
        return try {
            fn(x)
        } catch (_: Exception) {
            Double.NaN
        }
    }
}
