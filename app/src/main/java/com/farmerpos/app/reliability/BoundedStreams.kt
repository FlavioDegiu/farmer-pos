package com.farmerpos.app.reliability

import java.io.*

internal class BoundedOutput(private val target: OutputStream, private val limit: Long) : OutputStream() {
    private var count = 0L
    private fun reserve(n: Int) {
        require(n.toLong() <= limit - count) { "Export size limit exceeded" }
        count += n
    }
    override fun write(b: Int) { reserve(1); target.write(b) }
    override fun write(b: ByteArray, off: Int, len: Int) { reserve(len); target.write(b, off, len) }
    override fun flush() = target.flush()
}
internal fun copyBounded(input: InputStream, output: OutputStream, limit: Long) {
    input.copyTo(BoundedOutput(output, limit))
}
