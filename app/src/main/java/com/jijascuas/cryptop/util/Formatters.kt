package com.jijascuas.cryptop.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val usLocale = Locale.US
    private val usSymbols = DecimalFormatSymbols(usLocale)

    fun formatPrice(price: Double): String {
        if (price.isNaN() || price.isInfinite() || price == 0.0) return "$0.00"
        return when {
            price >= 1000.0 -> "$" + DecimalFormat("#,##0.00", usSymbols).format(price)
            price >= 10.0 -> "$" + String.format(usLocale, "%.2f", price)
            price >= 1.0 -> "$" + String.format(usLocale, "%.3f", price)
            price >= 0.01 -> "$" + String.format(usLocale, "%.4f", price)
            else -> "$" + String.format(usLocale, "%.6f", price)
        }
    }

    fun formatCompactUsd(amount: Double): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000_000_000.0 -> "${sign}$${String.format(usLocale, "%.2fT", absVal / 1_000_000_000_000.0)}"
            absVal >= 1_000_000_000.0 -> "${sign}$${String.format(usLocale, "%.2fB", absVal / 1_000_000_000.0)}"
            absVal >= 1_000_000.0 -> "${sign}$${String.format(usLocale, "%.2fM", absVal / 1_000_000.0)}"
            absVal >= 1_000.0 -> "${sign}$${String.format(usLocale, "%.1fK", absVal / 1_000.0)}"
            else -> "${sign}$${String.format(usLocale, "%.2f", absVal)}"
        }
    }

    fun formatCompactNumber(value: Double): String {
        val absVal = abs(value)
        return when {
            absVal >= 1_000_000_000.0 -> String.format(usLocale, "%.2fB", value / 1_000_000_000.0)
            absVal >= 1_000_000.0 -> String.format(usLocale, "%.2fM", value / 1_000_000.0)
            absVal >= 1_000.0 -> String.format(usLocale, "%.2fK", value / 1_000.0)
            else -> String.format(usLocale, "%.2f", value)
        }
    }

    fun formatPercent(pct: Double): String {
        val sign = if (pct >= 0) "+" else ""
        return "${sign}${String.format(usLocale, "%.2f", pct)}%"
    }

    fun formatInt(value: Int): String {
        return NumberFormat.getIntegerInstance(usLocale).format(value)
    }
}
