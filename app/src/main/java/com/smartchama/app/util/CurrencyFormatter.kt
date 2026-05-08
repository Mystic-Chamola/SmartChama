package com.smartchama.app.util

import java.text.DecimalFormat

object CurrencyFormatter {
    private val kesFormat = DecimalFormat("KES #,##0.00")
    
    fun formatKES(amount: Double): String {
        return kesFormat.format(amount)
    }
    
    fun formatKES(amount: Double, showDecimals: Boolean): String {
        return if (showDecimals) {
            kesFormat.format(amount)
        } else {
            DecimalFormat("KES #,##0").format(amount)
        }
    }
}
