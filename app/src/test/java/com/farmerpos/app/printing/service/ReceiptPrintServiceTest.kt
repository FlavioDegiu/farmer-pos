package com.farmerpos.app.printing.service

import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.printing.settings.PrinterSettings
import com.farmerpos.app.printing.transport.PrinterTransport
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import com.farmerpos.app.printing.formatting.ReceiptFormatter

class ReceiptPrintServiceTest {
    private val settings = PrinterSettings("127.0.0.1")
    private val order = Order("test", 1).withItem(MenuItem("1", "cat", "Acqua", Money(250)))
    private class Store : PrintAttemptStore {
        var signature: String? = null
        var fail = false
        override fun lastSignature() = signature
        override fun record(signature: String) {
            check(!fail) { "Injected store failure" }
            this.signature = signature
        }
    }
    private class Transport(private val store: Store) : PrinterTransport {
        var calls = 0
        var fail = false
        var payload: ByteArray? = null
        override fun send(payload: ByteArray) {
            assertNotNull(store.signature)
            calls++
            this.payload = payload.copyOf()
            if (fail) throw IOException("Injected socket failure")
        }
    }

    @Test fun recordsAttemptBeforeSendingAndPassesDynamicPayload() {
        val store = Store(); val transport = Transport(store)
        val service = ReceiptPrintService(store) { transport }
        assertEquals(PrintOutcome.SENT, service.print(order, settings))
        assertEquals(1, transport.calls)
        assertTrue(String(requireNotNull(transport.payload), Charsets.US_ASCII).contains("2,50 EUR"))
    }

    @Test fun unchangedOrderRequiresExplicitConfirmationEvenAfterServiceRecreation() {
        val store = Store(); val transport = Transport(store)
        ReceiptPrintService(store) { transport }.print(order, settings)
        val restarted = ReceiptPrintService(store) { transport }
        assertEquals(PrintOutcome.CONFIRM_REPEAT, restarted.print(order, settings.copy(columns = 32)))
        assertEquals(1, transport.calls)
        assertEquals(PrintOutcome.SENT, restarted.print(order, settings, allowRepeat = true))
        assertEquals(2, transport.calls)
    }

    @Test fun changedOrderCanBePrintedWithoutRepeatConfirmation() {
        val store = Store(); val transport = Transport(store)
        val service = ReceiptPrintService(store) { transport }
        service.print(order, settings)
        assertEquals(PrintOutcome.SENT, service.print(order.withQuantity(0, 2), settings))
        assertEquals(2, transport.calls)
    }

    @Test fun ioFailureIsUncertainAndNeverAutomaticallyRetried() {
        val store = Store(); val transport = Transport(store).apply { fail = true }
        val service = ReceiptPrintService(store) { transport }
        try { service.print(order, settings); fail("Expected a transmission failure") }
        catch (_: PrintTransmissionException) { }
        assertEquals(1, transport.calls)
        assertEquals(PrintOutcome.CONFIRM_REPEAT, service.print(order, settings))
        assertEquals(1, transport.calls)
    }

    @Test fun sendsExactDynamicReceiptOverLocalTcp() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 3000
                val received = executor.submit<ByteArray> {
                    server.accept().use { client ->
                        client.soTimeout = 3000
                        client.getInputStream().readBytes()
                    }
                }
                val service = ReceiptPrintService(Store())
                val configured = settings.copy(port = server.localPort)
                assertEquals(PrintOutcome.SENT, service.print(order, configured))
                assertArrayEquals(ReceiptFormatter().format(order), received.get(5, TimeUnit.SECONDS))
            }
        } finally { executor.shutdownNow() }
    }

    @Test fun failedAttemptPersistencePreventsTransmission() {
        val store = Store().apply { fail = true }; val transport = Transport(store)
        val service = ReceiptPrintService(store) { transport }
        try { service.print(order, settings); fail("Expected a storage failure") }
        catch (_: IllegalStateException) { }
        assertEquals(0, transport.calls)
    }
}
