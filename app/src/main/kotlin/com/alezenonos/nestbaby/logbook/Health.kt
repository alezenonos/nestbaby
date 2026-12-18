package com.alezenonos.nestbaby.logbook

import java.math.BigDecimal

private val amountPattern = Regex("""\d+([.,]\d+)?""")

/**
 * A typed medicine amount as it will be stored and shown, or null when it is not a number above 0.
 *
 * Digits with at most one decimal point or comma; the comma becomes a point and surrounding spaces
 * go. Nothing else changes, so "2.50" stays "2.50": the dose shown is the dose typed.
 */
fun parseAmount(typed: String): String? {
    val amount = typed.trim().replace(',', '.')
    if (!amountPattern.matches(amount)) return null
    return amount.takeIf { BigDecimal(it).signum() > 0 }
}
