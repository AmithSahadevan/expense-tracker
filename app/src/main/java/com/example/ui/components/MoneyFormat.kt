package com.example.ui.components

import java.util.Locale
import kotlin.math.abs

/**
 * "₹8,000": amounts are displayed in whole rupees, rounded half up, so ₹8,000.50 reads "₹8,001".
 * The stored amount keeps its paise. Sign is not included.
 */
fun formatMoney(currency: String, amount: Double): String {
    val value = abs(amount)
    return "$currency${String.format(Locale.US, "%,.0f", value)}"
}
