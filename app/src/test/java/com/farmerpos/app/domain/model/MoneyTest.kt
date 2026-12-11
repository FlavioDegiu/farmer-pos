
package com.farmerpos.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {

    @Test
    fun addsMoneyWithoutRoundingErrors() {

        val result = Money(10) + Money(20)

        assertEquals(Money(30), result)
    }

    @Test
    fun multipliesMoneyByQuantity() {

        val result = Money(1250) * 3

        assertEquals(Money(3750), result)
    }

    @Test
    fun multiplyingByZeroReturnsZero() {

        assertEquals(
            Money.ZERO,
            Money(1200) * 0
        )
    }

    @Test
    fun addingZeroPreservesValue() {

        assertEquals(
            Money(1200),
            Money(1200) + Money.ZERO
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeAmount() {

        Money(-100)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeQuantity() {

        Money(1200) * -1
    }

    @Test(expected = ArithmeticException::class)
    fun detectsAdditionOverflow() {

        Money(Long.MAX_VALUE) + Money(1)
    }

    @Test(expected = ArithmeticException::class)
    fun detectsMultiplicationOverflow() {

        Money(Long.MAX_VALUE) * 2
    }
}
