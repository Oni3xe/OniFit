package com.oni3xe.oniganic.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class WeightUnit(val label: String, val step: Double) {
    KG("kg", 2.5),
    LB("lb", 5.0);
}

const val LB_PER_KG = 2.2046226218

fun kgToUnit(kg: Double, unit: WeightUnit): Double = if (unit == WeightUnit.LB) kg * LB_PER_KG else kg

fun unitToKg(value: Double, unit: WeightUnit): Double = if (unit == WeightUnit.LB) value / LB_PER_KG else value

/** Display value: at most one decimal, no trailing ".0" (135, 61.2, 2.5). */
fun formatNumber(v: Double): String {
    val r = (v * 10).roundToLong() / 10.0
    return if (abs(r - r.roundToLong()) < 1e-9) r.roundToLong().toString() else String.format(Locale.US, "%.1f", r)
}

fun formatWeight(kg: Double, unit: WeightUnit): String = "${formatNumber(kgToUnit(kg, unit))} ${unit.label.uppercase()}"

/** Large totals: 12 340 -> "12.3K", 1 250 000 -> "1.25M". */
fun formatBig(v: Double): String = when {
    v >= 1_000_000 -> String.format(Locale.US, "%.2fM", v / 1_000_000)
    v >= 10_000 -> String.format(Locale.US, "%.1fK", v / 1_000)
    else -> formatNumber(v)
}
