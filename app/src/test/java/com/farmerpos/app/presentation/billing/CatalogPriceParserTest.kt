package com.farmerpos.app.presentation.billing

import com.farmerpos.app.domain.model.Money
import org.junit.Assert.*
import org.junit.Test

class CatalogPriceParserTest {
    @Test fun acceptsItalianAndDotDecimals() {
        assertEquals(Money(1250), CatalogPriceParser.parse("12,50"))
        assertEquals(Money(1250), CatalogPriceParser.parse("12.50"))
        assertEquals(Money(1250), CatalogPriceParser.parse("12,5"))
    }
    @Test fun acceptsWholeAndZeroAmounts() {
        assertEquals(Money(1200), CatalogPriceParser.parse("12"))
        assertEquals(Money.ZERO, CatalogPriceParser.parse("0"))
        assertEquals(Money(99999999), CatalogPriceParser.parse("999999,99"))
    }
    @Test fun rejectsInvalidInputs() {
        for (invalid in listOf("", "-1", "+1", "12,345", "1e3", "1.000,00", "1000000", "NaN", "12,")) {
            try { CatalogPriceParser.parse(invalid); fail("Accepted $invalid") }
            catch (_: IllegalArgumentException) { }
        }
    }
}
