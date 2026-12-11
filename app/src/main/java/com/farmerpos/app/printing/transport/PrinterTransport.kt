
package com.farmerpos.app.printing.transport

import java.io.IOException

interface PrinterTransport {

    @Throws(IOException::class)
    fun send(payload: ByteArray)
}
