package com.farmerpos.app.printing.settings

import com.farmerpos.app.printing.encoding.ReceiptTextProfile

data class PrinterSettings(
    val host: String,
    val port: Int = 9100,
    val columns: Int = 48,
    val profile: ReceiptTextProfile = ReceiptTextProfile.ASCII,
    val restaurantName: String = "FARMERPOS"
) {
    init {
        // Numeric IPv4 only: no DNS dependency on an isolated network.
        val parts = host.split('.')
        require(parts.size == 4 && parts.all {
            it.isNotEmpty() && it.length <= 3 && it.all { c -> c in '0'..'9' } &&
                (it.length == 1 || it[0] != '0') && (it.toIntOrNull() ?: -1) in 0..255
        }) { "Invalid IPv4 address" }
        require(port in 1..65535) { "Invalid TCP port" }
        require(restaurantName.isNotBlank() && restaurantName.length <= 120 && restaurantName.none { it.isISOControl() }) { "Invalid restaurant name" }
        require(columns in listOf(32, 42, 48)) { "Invalid receipt width" }
    }
}
