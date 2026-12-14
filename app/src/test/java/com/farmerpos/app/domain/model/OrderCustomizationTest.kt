package com.farmerpos.app.domain.model

import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.printing.formatting.ReceiptFormatter
import com.farmerpos.app.printing.service.*
import com.farmerpos.app.printing.settings.PrinterSettings
import org.junit.Assert.*
import org.junit.Test

class OrderCustomizationTest {
    private val carbonara = MenuItem("c", "primi", "Carbonara", Money(1200))
    private fun base() = Order("test", 21).withItem(carbonara, 2)
    @Test fun splitsOnlyOneUnitAndPreservesOriginal() {
        val original = base(); val edited = original.withEditedItem(0, Money(1000), "No guanciale")
        assertEquals(2, edited.items.size)
        assertEquals(1, edited.items[0].quantity); assertEquals(Money(1200), edited.items[0].unitPrice)
        assertEquals(1, edited.items[1].quantity); assertEquals(Money(1000), edited.items[1].unitPrice)
        assertEquals("No guanciale", edited.items[1].note)
        assertEquals(Money(2200), BillCalculator.calculateTotal(edited))
        assertEquals(2, original.items.single().quantity)
        assertEquals(Money(1200), carbonara.price)
    }
    @Test fun catalogAdditionNeverMergesWithCustomizedRow() {
        val edited = base().withEditedItem(0, Money(1200), "", 2).withItem(carbonara)
        assertEquals(2, edited.items.size); assertTrue(edited.items[0].customized)
        assertFalse(edited.items[1].customized)
        assertEquals(1, edited.items[1].quantity)
    }
    @Test fun noteOnlyAndAllUnitsAreSupported() {
        val edited = base().withEditedItem(0, Money(1200), "No sale", 2)
        assertEquals("No sale", edited.items.single().note)
        assertEquals(2, edited.items.single().quantity)
        assertEquals(Money(2400), BillCalculator.calculateTotal(edited))
    }
    @Test fun freeItemsRemainIndependentEvenWithSameNameAndPrice() {
        val order = base().withFreeItem("Fuori menu", Money(1750), "Senza contorno")
            .withFreeItem("Fuori menu", Money(1750))
        assertEquals(3, order.items.size)
        assertNotEquals(order.items[1].menuItemId, order.items[2].menuItemId)
        assertEquals(Money(5900), BillCalculator.calculateTotal(order))
    }
    @Test fun discountIsExactAndPreservedAcrossEdits() {
        val discounted = base().withDiscount(Money(250)).withEditedItem(0, Money(1000), "No guanciale")
        assertEquals(Money(2200), BillCalculator.calculateSubtotal(discounted))
        assertEquals(Money(1950), BillCalculator.calculateTotal(discounted))
        assertEquals(Money(250), discounted.withItem(carbonara).discount)
        assertEquals(Money(2200), BillCalculator.calculateTotal(discounted.withDiscount(Money.ZERO)))
        assertEquals(Money.ZERO, BillCalculator.calculateTotal(discounted.withDiscount(Money(2200))))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsDiscountLargerThanSubtotal() {
        BillCalculator.calculateTotal(base().withDiscount(Money(2401)))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsInvalidDiscountAfterRemoval() {
        BillCalculator.calculateTotal(base().withDiscount(Money(1500)).withQuantity(0, 1))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsControlInNote() {
        base().withEditedItem(0, Money(1200), "abc\u001b@")
    }
    @Test fun receiptIncludesHeaderNoteSubtotalDiscountAndTotal() {
        val order = base().withEditedItem(0, Money(1000), "No guanciale").withDiscount(Money(200))
        val text = ReceiptFormatter(32, restaurantName = "Ristorante Esempio").format(order).toString(Charsets.US_ASCII)
        assertTrue(text.contains("Ristorante Esempio")); assertTrue(text.contains("- No guanciale"))
        assertTrue(text.lineSequence().any { it.contains("SUBTOTALE") && it.endsWith("22,00 EUR") })
        assertTrue(text.lineSequence().any { it.contains("SCONTO") && it.endsWith("-2,00 EUR") })
        assertTrue(text.lineSequence().any { it.contains("TOTALE") && it.endsWith("20,00 EUR") })
        assertTrue(text.contains("PRECONTO NON FISCALE"))
    }
    @Test fun printFingerprintChangesWithNoteOrDiscount() {
        val store = object : PrintAttemptStore {
            var value: String? = null
            override fun lastSignature() = value
            override fun record(signature: String) { value = signature }
        }
        var calls = 0
        val service = ReceiptPrintService(store) { object : com.farmerpos.app.printing.transport.PrinterTransport {
            override fun send(payload: ByteArray) { calls++ }
        } }
        val settings = PrinterSettings("127.0.0.1")
        val a = base(); val b = a.withEditedItem(0, Money(1200), "No guanciale", 2)
        val c = b.withDiscount(Money(100))
        assertEquals(PrintOutcome.SENT, service.print(a, settings))
        assertEquals(PrintOutcome.SENT, service.print(b, settings))
        assertEquals(PrintOutcome.SENT, service.print(c, settings))
        assertEquals(PrintOutcome.CONFIRM_REPEAT, service.print(c, settings))
        assertEquals(3, calls)
    }
}
