
package com.farmerpos.app.domain.model

data class Money(
    val cents: Long
) {

    init {
        require(cents >= 0L) {
            "Money cannot be negative"
        }
    }

    operator fun plus(other: Money): Money {

        if (other.cents > Long.MAX_VALUE - cents) {
            throw ArithmeticException("Money addition overflow")
        }

        return Money(cents + other.cents)
    }

    operator fun times(quantity: Int): Money {

        require(quantity >= 0) {
            "Quantity cannot be negative"
        }

        if (
            quantity > 0 &&
            cents > Long.MAX_VALUE / quantity
        ) {
            throw ArithmeticException(
                "Money multiplication overflow"
            )
        }

        return Money(cents * quantity)
    }

    companion object {

        val ZERO = Money(0L)
    }
}
