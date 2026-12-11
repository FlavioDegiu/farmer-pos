
package com.farmerpos.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class OrderItemTest {

    private val carbonara = MenuItem(
        id = "item-001",
        categoryId = "cat-001",
        name = "Carbonara",
        price = Money(1200)
    )

    @Test
    fun calculatesLineTotal() {

        val item = OrderItem.fromMenuItem(
            carbonara,
            quantity = 3
        )

        assertEquals(
            Money(3600),
            item.lineTotal
        )
    }

    @Test
    fun preservesOriginalPriceAndName() {

        val item = OrderItem.fromMenuItem(carbonara)

        val updatedMenuItem = carbonara.copy(
            name = "Carbonara speciale",
            price = Money(1500)
        )

        assertEquals("Carbonara", item.nameSnapshot)
        assertEquals(Money(1200), item.unitPrice)
        assertEquals(Money(1500), updatedMenuItem.price)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroQuantity() {

        OrderItem.fromMenuItem(carbonara, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeQuantity() {

        OrderItem.fromMenuItem(carbonara, -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnavailableMenuItem() {

        OrderItem.fromMenuItem(
            carbonara.copy(isAvailable = false)
        )
    }
}
