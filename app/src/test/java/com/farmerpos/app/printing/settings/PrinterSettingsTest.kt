package com.farmerpos.app.printing.settings

import org.junit.Assert.*
import org.junit.Test

class PrinterSettingsTest {
    @Test fun defaultsToRawTcpAnd48Columns() {
        val settings = PrinterSettings("192.168.50.10")
        assertEquals(9100, settings.port)
        assertEquals(48, settings.columns)
        assertEquals("ASCII", settings.profile.name)
    }
    @Test fun rejectsInvalidConfiguration() {
        for (address in listOf("", "256.1.1.1", "printer.local", "192.168.1", "01.2.3.4")) {
            try { PrinterSettings(address); fail("Accepted $address") }
            catch (_: IllegalArgumentException) { }
        }
        for (port in listOf(0, 65536)) {
            try { PrinterSettings("127.0.0.1", port); fail("Accepted $port") }
            catch (_: IllegalArgumentException) { }
        }
        try { PrinterSettings("127.0.0.1", columns = 80); fail("Accepted 80 columns") }
        catch (_: IllegalArgumentException) { }
    }
}
