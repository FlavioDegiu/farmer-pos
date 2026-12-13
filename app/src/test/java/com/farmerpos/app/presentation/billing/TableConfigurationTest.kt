package com.farmerpos.app.presentation.billing

import org.junit.Assert.*
import org.junit.Test

class TableConfigurationTest {
    @Test fun preservesCustomOrderAndSeparators() {
        assertEquals(listOf(40, 2, 101, 9), TableConfiguration.parse("40, 2; 101\n9"))
    }
    @Test fun roundTripsConfiguration() {
        val numbers = listOf(42, 3, Int.MAX_VALUE)
        assertEquals(numbers, TableConfiguration.parse(TableConfiguration.encode(numbers)))
        assertEquals((1..12).toList(), TableConfiguration.defaults)
    }
    @Test fun rejectsInvalidNumbers() {
        for (text in listOf("", "0", "-3", "2.5", "1A", "2147483648", "+1", ", ;")) {
            try { TableConfiguration.parse(text); fail("Accepted invalid configuration") }
            catch (_: IllegalArgumentException) { }
        }
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsDuplicates() {
        TableConfiguration.parse("1, 01")
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsExcessiveTableCount() {
        TableConfiguration.parse((1..201).joinToString(","))
    }
    @Test fun keepsOpenUnconfiguredTablesVisibleWithoutDuplicates() {
        assertEquals(listOf(40, 2, 9, 15), TableConfiguration.visible(listOf(40, 2), listOf(15, 2, 9)))
        assertEquals(listOf(40, 2), TableConfiguration.visible(listOf(40, 2), emptyList()))
    }
    @Test fun choosesCurrentOnlyIfConfiguredOrOpen() {
        assertEquals(2, TableConfiguration.afterConfiguration(2, listOf(40, 2), emptyList()))
        assertEquals(9, TableConfiguration.afterConfiguration(9, listOf(40, 2), listOf(9)))
        assertEquals(40, TableConfiguration.afterConfiguration(9, listOf(40, 2), emptyList()))
    }
}
