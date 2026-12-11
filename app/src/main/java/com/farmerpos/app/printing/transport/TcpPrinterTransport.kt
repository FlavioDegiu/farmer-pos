
package com.farmerpos.app.printing.transport

import java.net.InetSocketAddress
import java.net.Socket

class TcpPrinterTransport(
    private val host: String,
    private val port: Int = 9100,
    private val connectTimeoutMillis: Int = 3000
) : PrinterTransport {

    init {
        require(host.isNotBlank()) {
            "Host must not be blank"
        }

        require(port in 1..65535) {
            "Invalid TCP port"
        }

        require(connectTimeoutMillis > 0) {
            "Connection timeout must be positive"
        }
    }

    override fun send(payload: ByteArray) {

        require(payload.isNotEmpty()) {
            "Print payload must not be empty"
        }

        Socket().use { socket ->

            socket.connect(
                InetSocketAddress(host, port),
                connectTimeoutMillis
            )

            val output = socket.getOutputStream()

            output.write(payload)
            output.flush()
        }
    }
}
