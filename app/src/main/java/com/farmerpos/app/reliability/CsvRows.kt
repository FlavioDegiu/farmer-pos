package com.farmerpos.app.reliability

internal object CsvRows {
    // Quote every field, including separators/newlines; neutralize spreadsheet formulas.
    fun row(values: List<String>): String = values.joinToString(";") { value ->
        val first = value.trimStart().firstOrNull()
        val safe = if (first in listOf('=', '+', '-', '@') || value.firstOrNull() in listOf('\t','\r','\n')) "'$value" else value
        "\"${safe.replace("\"", "\"\"")}\""
    } + "\r\n"
    fun amount(cents: Long): String {
        require(cents >= 0)
        return "${cents / 100},${(cents % 100).toString().padStart(2, '0')}"
    }
}
