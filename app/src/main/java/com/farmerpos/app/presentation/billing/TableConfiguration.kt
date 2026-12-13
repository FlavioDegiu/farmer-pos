package com.farmerpos.app.presentation.billing

/** Ordered list of default table numbers; independent of actual open orders. */
object TableConfiguration {
    val defaults: List<Int> get() = (1..12).toList()
    const val MAX_TABLES = 200

    fun parse(text: String): List<Int> {
        require(text.length <= 8192) { "Table configuration is too long" }
        val tokens = text.trim().split(Regex("[,;\\s]+")).filter { it.isNotEmpty() }
        require(tokens.size in 1..MAX_TABLES) { "Invalid table count" }
        val numbers = tokens.map { token ->
            require(token.all { it in '0'..'9' }) { "Invalid table number" }
            token.toIntOrNull()?.takeIf { it > 0 } ?: throw IllegalArgumentException("Invalid table number")
        }
        require(numbers.distinct().size == numbers.size) { "Duplicate table number" }
        return numbers
    }

    fun encode(numbers: List<Int>): String {
        val text = numbers.joinToString(", ")
        require(parse(text) == numbers)
        return text
    }

    fun visible(defaults: List<Int>, open: Collection<Int>): List<Int> =
        (defaults + open.sorted()).distinct()

    fun afterConfiguration(current: Int, defaults: List<Int>, open: Collection<Int>): Int =
        if (current in defaults || current in open) current else defaults.first()
}
