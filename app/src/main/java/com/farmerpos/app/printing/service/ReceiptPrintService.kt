package com.farmerpos.app.printing.service

import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.printing.formatting.ReceiptFormatter
import com.farmerpos.app.printing.settings.PrinterSettings
import com.farmerpos.app.printing.transport.PrinterTransport
import com.farmerpos.app.printing.transport.TcpPrinterTransport
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.MessageDigest

interface PrintAttemptStore {
    fun lastSignature(): String?
    fun record(signature: String)
}

enum class PrintOutcome { SENT, CONFIRM_REPEAT, NOT_CONFIGURED }

class PrintTransmissionException(cause: IOException) : IOException("Print delivery is uncertain", cause)

// Called on a serialized background worker, never from the Android main thread.
class ReceiptPrintService(
    private val attempts: PrintAttemptStore,
    private val transportFactory: (PrinterSettings) -> PrinterTransport = {
        TcpPrinterTransport(it.host, it.port)
    }
) {
    fun print(order: Order, settings: PrinterSettings, allowRepeat: Boolean = false): PrintOutcome {
        val payload = ReceiptFormatter(settings.columns, settings.profile, settings.restaurantName).format(order)
        val signature = signature(order)
        if (!allowRepeat && attempts.lastSignature() == signature) return PrintOutcome.CONFIRM_REPEAT
        val transport = transportFactory(settings)
        // Persist intent BEFORE network I/O; no silent automatic retries.
        attempts.record(signature)
        try {
            transport.send(payload)
        } catch (error: IOException) {
            throw PrintTransmissionException(error)
        }
        return PrintOutcome.SENT
    }

    // Independent of printer address, width and encoding; detects unchanged content.
    private fun signature(order: Order): String {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { output ->
            fun writeText(text: String) {
                val bytes = text.toByteArray(Charsets.UTF_8)
                output.writeInt(bytes.size)
                output.write(bytes)
            }
            writeText(order.id)
            output.writeInt(order.tableNumber)
            output.writeInt(order.items.size)
            for (item in order.items) {
                writeText(item.menuItemId)
                writeText(item.nameSnapshot)
                output.writeLong(item.unitPrice.cents)
                output.writeInt(item.quantity)
            }
            // Preserve legacy signatures for orders without new fields.
            if (order.discount.cents != 0L || order.items.any { it.note.isNotEmpty() || it.customized }) {
                output.writeInt(3)
                output.writeLong(order.discount.cents)
                order.items.forEach { writeText(it.note); output.writeBoolean(it.customized) }
            }
        }
        return MessageDigest.getInstance("SHA-256").digest(buffer.toByteArray())
            .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    }
}
