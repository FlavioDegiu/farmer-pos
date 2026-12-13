package com.farmerpos.app.presentation.billing

import com.farmerpos.app.domain.model.Money

object CatalogPriceParser {
    // Decimal comma or dot; no grouping, signs, exponent or rounding.
    fun parse(input: String): Money {
        val text = input.trim()
        require(Regex("[0-9]{1,6}([.,][0-9]{1,2})?").matches(text)) { "Invalid price" }
        val parts = text.replace(',', '.').split('.')
        val cents = parts[0].toLong() * 100 + (parts.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0L)
        return Money(cents)
    }
}
