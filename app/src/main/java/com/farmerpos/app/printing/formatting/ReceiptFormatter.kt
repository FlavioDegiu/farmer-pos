package com.farmerpos.app.printing.formatting

import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.printing.encoding.EscPosEncoder
import com.farmerpos.app.printing.encoding.ReceiptTextProfile

class ReceiptFormatter(
    private val columns: Int = 48,
    private val profile: ReceiptTextProfile = ReceiptTextProfile.ASCII
) {
    init { require(columns in listOf(32, 42, 48)) }

    fun format(order: Order): ByteArray {
        require(order.items.isNotEmpty()) { "Cannot print an empty order" }
        val total = BillCalculator.calculateTotal(order)
        val encoder = EscPosEncoder().initialize()
        profile.codePage?.let { encoder.selectCodePage(it) }
        fun line(text: String) {
            require(text.length <= columns) { "Receipt line exceeds configured width" }
            encoder.encodedLine(profile.encode(text))
        }
        fun wrap(text: String) {
            // Preserve all characters, preferring word boundaries; hard-wrap long words.
            var rest = text
            while (rest.length > columns) {
                val space = rest.lastIndexOf(' ', columns)
                val end = if (space > 0) space else columns
                line(rest.substring(0, end).trimEnd())
                rest = rest.substring(end).trimStart()
            }
            if (rest.isNotEmpty()) line(rest)
        }
        fun pair(left: String, right: String) {
            if (left.length + right.length + 1 <= columns) {
                line(left + " ".repeat(columns - left.length - right.length) + right)
            } else {
                wrap(left)
                line(right.padStart(columns))
            }
        }
        val separator = "-".repeat(columns)
        encoder.alignCenter().bold(true)
        line("FARMERPOS")
        encoder.bold(false)
        line("PRECONTO NON FISCALE")
        encoder.alignLeft()
        line("Tavolo: ${order.tableNumber}")
        line(separator)
        for (item in order.items) {
            wrap(profile.sanitize(item.nameSnapshot).ifBlank { "?" })
            pair("${item.quantity} x ${amount(item.unitPrice)}", amount(item.lineTotal))
        }
        line(separator)
        encoder.bold(true)
        pair("TOTALE", amount(total))
        encoder.bold(false)
        line(separator)
        encoder.alignCenter()
        line("Grazie e arrivederci!")
        encoder.feed(4).cut()
        return encoder.build().also { require(it.size <= 64 * 1024) { "Print job too large" } }
    }

    private fun amount(money: Money): String =
        "${money.cents / 100},${(money.cents % 100).toString().padStart(2, '0')} ${profile.currency}"
}
