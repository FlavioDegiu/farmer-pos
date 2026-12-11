
package com.farmerpos.app.printing

import org.junit.Assert.*
import org.junit.Test
import com.farmerpos.app.printing.transport.TcpPrinterTransport

class TestReceiptTest {

    @Test
    fun receiptContainsExpectedContent() {
        val payload = TestReceipt.build()
        val content = String(payload, Charsets.US_ASCII)

        assertTrue(content.contains("PRECONTO NON FISCALE"))
        assertTrue(content.contains("Carbonara"))
        assertTrue(content.contains("Tagliata"))
        assertTrue(content.contains("Acqua"))
        assertTrue(content.contains("Coperto"))
        assertTrue(content.contains("48,50 EUR"))
    }

    @Test
    fun receiptStartsWithInitializationCommand() {
        val payload = TestReceipt.build()

        assertArrayEquals(
            byteArrayOf(0x1B, 0x40),
            payload.take(2).toByteArray()
        )
    }

    @Test
    fun receiptEndsWithCutCommand() {
        val payload = TestReceipt.build()

        assertArrayEquals(
            byteArrayOf(0x1D, 0x56, 0x00),
            payload.takeLast(3).toByteArray()
        )
    }

}
