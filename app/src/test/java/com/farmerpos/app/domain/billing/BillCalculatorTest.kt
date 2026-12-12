package com.farmerpos.app.domain.billing

import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import org.junit.Assert.assertEquals
import org.junit.Test

class BillCalculatorTest {

    private fun menuItem(
        id: String,
        name: String,
        cents: Long
    ) = MenuItem(
        id = id,
        categoryId = "test-category",
        name = name,
        price = Money(cents)
    )

    @Test
    fun emptyOrderHasZeroTotal() {

        val order = Order("order-001", 5)

        assertEquals(
            Money.ZERO,
            BillCalculator.calculateTotal(order)
        )
    }

    @Test
    fun calculatesCompleteRestaurantBill() {

        val order = Order("order-001", 5)
            .withItem(
                menuItem("1", "Carbonara", 1200),
                2
            )
            .withItem(
                menuItem("2", "Tagliata", 1800)
            )
            .withItem(
                menuItem("3", "Acqua", 250)
            )
            .withItem(
                menuItem("4", "Coperto", 200),
                2
            )

        assertEquals(
            Money(4850),
            BillCalculator.calculateTotal(order)
        )
    }

    @Test
    fun recalculatesTotalAfterQuantityChange() {

        val order = Order("order-001", 5)
            .withItem(
                menuItem("1", "Carbonara", 1200)
            )
            .withQuantity(0, 3)

        assertEquals(
            Money(3600),
            BillCalculator.calculateTotal(order)
        )
    }

    @Test
    fun recalculatesTotalAfterItemRemoval() {

        val order = Order("order-001", 5)
            .withItem(
                menuItem("1", "Carbonara", 1200)
            )
            .withItem(
                menuItem("2", "Acqua", 250)
            )
            .withoutItem(0)

        assertEquals(
            Money(250),
            BillCalculator.calculateTotal(order)
        )
    }

    @Test(expected = ArithmeticException::class)
    fun detectsTotalOverflow() {

        val order = Order("order-001", 5)
            .withItem(
                menuItem("1", "Item A", Long.MAX_VALUE)
            )
            .withItem(
                menuItem("2", "Item B", 1)
            )

        BillCalculator.calculateTotal(order)
    }
}
