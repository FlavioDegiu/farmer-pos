
package com.farmerpos.app.printing.encoding

import java.io.ByteArrayOutputStream


/*

    Fluent Interface
    progressive payload building

    EX:

    val payload = EscPosEncoder()
    .initialize()
    .alignCenter()
    .bold(true)
    .line("RestaurantPOS")
    .bold(false)
    .feed(3)
    .cut()
    .build()

    Returns a byte array ready for TCP transport

 */
class EscPosEncoder {

    private val buffer = ByteArrayOutputStream()

    fun initialize() = apply {
        buffer.write(byteArrayOf(0x1B, 0x40))
    }

    fun alignLeft() = apply {
        buffer.write(byteArrayOf(0x1B, 0x61, 0x00))
    }

    fun alignCenter() = apply {
        buffer.write(byteArrayOf(0x1B, 0x61, 0x01))
    }

    fun bold(enabled: Boolean) = apply {

        val mode: Byte = if (enabled) 1 else 0

        buffer.write(
            byteArrayOf(0x1B, 0x45, mode)
        )
    }

    fun text(value: String) = apply {
        require(value.all { it in ' '..'~' }) {
            "Only printable ASCII text is supported"
        }

        buffer.write(value.toByteArray(Charsets.US_ASCII))
    }

    fun line(value: String = "") = apply {
        text(value)
        feed()
    }

    fun feed(lines: Int = 1) = apply {
        require(lines in 0..255)

        repeat(lines) {
            buffer.write(0x0A)
        }
    }

    fun cut() = apply {
        buffer.write(byteArrayOf(0x1D, 0x56, 0x00))
    }

    fun build(): ByteArray {
        return buffer.toByteArray()
    }
}
