package com.farmerpos.app.printing.transport

import org.junit.Assert.*
import org.junit.Test
import java.io.OutputStream
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class TcpDeadlineTest {
    // Deterministic blocked write: close is the only way to unblock it.
    @Test(timeout = 5000) fun deadlineClosesBlockedSocket() {
        val closed = CountDownLatch(1)
        val fake = object : Socket() {
            override fun connect(endpoint: SocketAddress?, timeout: Int) { }
            override fun getOutputStream(): OutputStream = object : OutputStream() {
                override fun write(b: Int) {
                    check(closed.await(3, TimeUnit.SECONDS)) { "Watchdog did not close socket" }
                    throw SocketException("closed")
                }
            }
            override fun close() { closed.countDown() }
        }
        try {
            TcpPrinterTransport("127.0.0.1", 9100, 1000, 100, { fake }).send(byteArrayOf(1))
            fail("Blocked send must fail")
        } catch (_: SocketTimeoutException) { }
        assertEquals(0L, closed.count)
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsInvalidDeadline() {
        TcpPrinterTransport("127.0.0.1", totalTimeoutMillis = 0)
    }
    @Test(timeout = 5000) fun sendsToRealLoopback() {
        java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 2000
            val reader = java.util.concurrent.Executors.newSingleThreadExecutor()
            try {
                val future = reader.submit<ByteArray> { server.accept().use { it.soTimeout = 2000; it.getInputStream().readBytes() } }
                val bytes = byteArrayOf(0x1b, 0x40, 0x41, 0x0a)
                TcpPrinterTransport("127.0.0.1", server.localPort).send(bytes)
                assertArrayEquals(bytes, future.get(3, TimeUnit.SECONDS))
            } finally { reader.shutdownNow() }
        }
    }
}
