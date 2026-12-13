package com.farmerpos.app.printing.transport

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class TcpPrinterTransport internal constructor(
    private val host: String,
    private val port: Int,
    private val connectTimeoutMillis: Int,
    private val totalTimeoutMillis: Int,
    private val socketFactory: () -> Socket
) : PrinterTransport {
    constructor(host: String, port: Int = 9100, connectTimeoutMillis: Int = 3000,
                totalTimeoutMillis: Int = 6000) : this(host, port, connectTimeoutMillis, totalTimeoutMillis, { Socket() })
    init {
        require(host.isNotBlank()); require(port in 1..65535)
        require(connectTimeoutMillis > 0 && totalTimeoutMillis > 0)
    }
    override fun send(payload: ByteArray) {
        require(payload.isNotEmpty())
        socketFactory().use { socket ->
            // 0 = active, 1 = completed/failed, 2 = deadline expired.
            val state = AtomicInteger(0)
            val start = System.nanoTime()
            val deadline = watchdog.schedule({
                if (state.compareAndSet(0, 2)) {
                    try { socket.close() } catch (_: IOException) { }
                }
            }, totalTimeoutMillis.toLong(), TimeUnit.MILLISECONDS)
            try {
                socket.connect(InetSocketAddress(host, port), minOf(connectTimeoutMillis, totalTimeoutMillis))
                if (state.get() == 2 || System.nanoTime() - start >= TimeUnit.MILLISECONDS.toNanos(totalTimeoutMillis.toLong())) {
                    throw SocketTimeoutException("Print deadline exceeded; delivery uncertain")
                }
                socket.getOutputStream().apply { write(payload); flush() }
                if (!state.compareAndSet(0, 1) ||
                    System.nanoTime() - start >= TimeUnit.MILLISECONDS.toNanos(totalTimeoutMillis.toLong())) {
                    throw SocketTimeoutException("Print deadline exceeded; delivery uncertain")
                }
            } catch (error: IOException) {
                if (!state.compareAndSet(0, 1) && state.get() == 2) {
                    throw SocketTimeoutException("Print deadline exceeded; delivery uncertain").apply { initCause(error) }
                }
                throw error
            } finally {
                state.compareAndSet(0, 1)
                deadline.cancel(false)
                watchdog.purge() // Android API 21 compatible; remove cancelled tasks.
            }
        }
    }
    companion object {
        private val watchdog = ScheduledThreadPoolExecutor(1) { task ->
            Thread(task, "farmerpos-print-deadline").apply { isDaemon = true }
        }
    }
}
