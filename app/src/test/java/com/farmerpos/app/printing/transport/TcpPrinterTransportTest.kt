
package com.farmerpos.app.printing.transport

import org.junit.Assert.assertArrayEquals
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class TcpPrinterTransportTest {

    @Test
    fun sendsExactPayloadToTcpServer() {

        val payload = byteArrayOf(
            0x1B, 0x40,
            0x41, 0x0A,
            0x1D, 0x56, 0x00
        )

        val executor =
            Executors.newSingleThreadExecutor()

        try {
            ServerSocket(
                0,
                1,
                InetAddress.getByName("127.0.0.1")
            ).use { server ->

                server.soTimeout = 3000

                val received = executor.submit<ByteArray> {

                    server.accept().use { client ->
                        client.soTimeout = 3000

                        client.getInputStream().readBytes()
                    }
                }

                val transport = TcpPrinterTransport(
                    host = "127.0.0.1",
                    port = server.localPort
                )

                transport.send(payload)

                assertArrayEquals(
                    payload,
                    received.get(5, TimeUnit.SECONDS)
                )
            }

        } finally {
            executor.shutdownNow()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidPort() {

        TcpPrinterTransport(
            host = "127.0.0.1",
            port = 70000
        )
    }
}
