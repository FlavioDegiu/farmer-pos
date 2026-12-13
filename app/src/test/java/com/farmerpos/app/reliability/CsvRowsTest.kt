package com.farmerpos.app.reliability

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvRowsTest {
    @Test fun quotesSeparatorsAndQuotes() {
        assertEquals("\"a;b\";\"Caffè \"\"speciale\"\"\"\r\n", CsvRows.row(listOf("a;b", "Caffè \"speciale\"")))
    }
    @Test fun neutralizesFormulas() {
        assertEquals("\"'=1+2\";\"'  @SUM(A1)\"\r\n", CsvRows.row(listOf("=1+2", "  @SUM(A1)")))
    }
    @Test fun formatsCentsExactly() {
        assertEquals("92233720368547758,07", CsvRows.amount(Long.MAX_VALUE))
        assertEquals("0,05", CsvRows.amount(5))
    }
}
