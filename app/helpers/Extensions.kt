package app.helpers

import godot.global.GD
import kotlin.math.roundToInt
import kotlin.random.Random

fun <T> List<T>.getClamped(index: Int): T = get(index.clamp(0, lastIndex))

fun <K, V> Map<K, V>.invert(): Map<V, K> = map { (k, v) -> v to k }.toMap()

fun Int.clamp(min: Int, max: Int) =
    when {
        this < min -> min
        this > max -> max
        else -> this
    }

fun Int.weightBetween(min: Int, max: Int): Double =
    GD.inverseLerp(min.toDouble(), max.toDouble(), this.toDouble())

fun Number.asPercent() = toDouble().times(100).roundToInt()

fun ClosedFloatingPointRange<Double>.random() = Random.nextDouble(start, endInclusive)

fun joinLines(vararg lines: String) = lines.joinToString("\n")

fun ClosedFloatingPointRange<Double>.formatPercentRange() =
    "${start.asPercent()}-${endInclusive.asPercent()}%"
