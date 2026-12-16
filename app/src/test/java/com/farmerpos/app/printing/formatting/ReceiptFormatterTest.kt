package com.farmerpos.app.printing.formatting

import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.printing.encoding.ReceiptTextProfile
import org.junit.Assert.*
import org.junit.Test

class ReceiptFormatterTest {
    private fun item(id: String, name: String, cents: Long) = MenuItem(id, "cat", name, Money(cents))
    private fun reference() = Order("test", 1)
        .withItem(item("1", "Carbonara", 1200), 2)
        .withItem(item("2", "Tagliata", 1800))
        .withItem(item("3", "Acqua", 250))
        .withItem(item("4", "Coperto", 200), 2)

    @Test fun formatsActualOrderAndTotal() {
        val lines = printableLines(ReceiptFormatter().format(reference()))
        assertTrue(lines.contains("RIEPILOGO PARZIALE"))
        //assertTrue(lines.contains("Tavolo: 1"))
        assertTrue(lines.contains("Carbonara"))
        assertTrue(lines.any { it.startsWith("2 x 12,00 EUR") && it.endsWith("24,00 EUR") })
        assertTrue(lines.any { it.startsWith("TOTALE") && it.endsWith("48,50 EUR") })
    }

    @Test fun preservesHistoricalPrices() {
        val menuItem = item("1", "Caffè", 150)
        val order = Order("test", 1).withItem(menuItem, 2)
            .withItem(menuItem.copy(price = Money(200)))
        val lines = printableLines(ReceiptFormatter().format(order))
        assertTrue(lines.any { it.startsWith("2 x 1,50 EUR") && it.endsWith("3,00 EUR") })
        assertTrue(lines.any { it.startsWith("1 x 2,00 EUR") && it.endsWith("2,00 EUR") })
        assertTrue(lines.any { it.startsWith("TOTALE") && it.endsWith("5,00 EUR") })
    }

    @Test fun wrapsLongNamesAndLargeAmountsAtEveryWidth() {
        val name = "Piatto speciale con " + "X".repeat(80)
        val order = Order("test", 1).withItem(item("1", name, Long.MAX_VALUE))
        for (columns in listOf(32, 42, 48)) {
            val lines = printableLines(ReceiptFormatter(columns).format(order))
            assertTrue(lines.all { it.length <= columns })
            assertEquals(80, lines.sumOf { line -> line.count { it == 'X' } })
            assertTrue(lines.any { it.endsWith("92233720368547758,07 EUR") })
        }
    }

    @Test fun asciiTransliteratesAccentsAndRemovesControls() {
        val profile = ReceiptTextProfile.ASCII
        assertEquals("Caffe  Tiramisu", profile.sanitize("Caffè\n\u001bTiramisù"))
        val order = Order("test", 1).withItem(item("1", "Caffè\u001b@", 150))
        val lines = printableLines(ReceiptFormatter().format(order))
        assertTrue(lines.contains("Caffe @"))
    }

    @Test fun pc858EncodesItalianTextAndEuro() {
        val profile = ReceiptTextProfile.PC858
        assertArrayEquals(byteArrayOf(0x8A.toByte(), 0xD5.toByte()), profile.encode("è€"))
        val bytes = ReceiptFormatter(48, profile).format(
            Order("test", 1).withItem(item("1", "Caffè", 150)))
        assertArrayEquals(byteArrayOf(0x1B, 0x40, 0x1B, 0x74, 19), bytes.copyOfRange(0, 5))
        assertTrue(bytes.contains(0xD5.toByte()))
    }

    @Test fun initializesAndCutsAtEnd() {
        val bytes = ReceiptFormatter().format(reference())
        assertArrayEquals(byteArrayOf(0x1B, 0x40), bytes.copyOfRange(0, 2))
        assertArrayEquals(byteArrayOf(0x1D, 0x56, 0), bytes.copyOfRange(bytes.size - 3, bytes.size))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyOrder() { ReceiptFormatter().format(Order("test", 1)) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOversizedPayload() {
        val order = Order("test", 1).withItem(item("1", "X".repeat(66000), 100))
        ReceiptFormatter().format(order)
    }

    // Independent decoder for this project's small ASCII command subset.
    private fun printableLines(bytes: ByteArray): List<String> {
        val text = StringBuilder()
        var index = 0
        while (index < bytes.size) {
            when (val value = bytes[index].toInt() and 0xff) {
                0x1B -> {
                    val command = bytes[index + 1].toInt() and 0xff
                    assertTrue(command in listOf(0x40, 0x61, 0x45, 0x74))
                    index += if (command == 0x40) 2 else 3
                }
                0x1D -> { assertEquals(0x56, bytes[index + 1].toInt()); index += 3 }
                else -> { text.append(value.toChar()); index++ }
            }
        }
        return text.toString().split('\n')
    }
}
