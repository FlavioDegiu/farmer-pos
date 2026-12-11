package com.farmerpos.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderTest {

    private val carbonara = MenuItem(
        id = "item-001",
        categoryId = "cat-001",
        name = "Carbonara",
        price = Money(1200)
    )

    private val acqua = MenuItem(
        id = "item-002",
        categoryId = "cat-002",
        name = "Acqua",
        price = Money(250)
    )

    private fun emptyOrder() =
        Order("order-001", 5)

    @Test
    fun createsEmptyOrder() {

        assertTrue(emptyOrder().items.isEmpty())
    }

    @Test
    fun addsNewItem() {

        val order = emptyOrder()
            .withItem(carbonara)

        assertEquals(1, order.items.size)
        assertEquals(1, order.items.first().quantity)
    }

    @Test
    fun mergesIdenticalItems() {

        val order = emptyOrder()
            .withItem(carbonara)
            .withItem(carbonara, 2)

        assertEquals(1, order.items.size)
        assertEquals(3, order.items.first().quantity)
    }

    @Test
    fun separatesItemsWithDifferentPrices() {

        val updatedCarbonara = carbonara.copy(
            price = Money(1300)
        )

        val order = emptyOrder()
            .withItem(carbonara)
            .withItem(updatedCarbonara)

        assertEquals(2, order.items.size)
        assertEquals(Money(1200), order.items[0].unitPrice)
        assertEquals(Money(1300), order.items[1].unitPrice)
    }

    @Test
    fun changesItemQuantity() {

        val order = emptyOrder()
            .withItem(carbonara)
            .withQuantity(index = 0, quantity = 4)

        assertEquals(4, order.items[0].quantity)
    }

    @Test
    fun removesSelectedItem() {

        val order = emptyOrder()
            .withItem(carbonara)
            .withItem(acqua)
            .withoutItem(0)

        assertEquals(1, order.items.size)
        assertEquals("Acqua", order.items[0].nameSnapshot)
    }

    @Test
    fun operationsPreserveOriginalOrder() {

        val original = emptyOrder()

        val updated = original.withItem(carbonara)

        assertTrue(original.items.isEmpty())
        assertEquals(1, updated.items.size)
    }

    @Test
    fun protectsAgainstExternalListModification() {

        val source = mutableListOf(
            OrderItem.fromMenuItem(carbonara)
        )

        val order = Order("order-001", 5, source)

        source.clear()

        assertEquals(1, order.items.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidTableNumber() {

        Order("order-001", 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidItemIndex() {

        emptyOrder().withoutItem(10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidQuantityUpdate() {

        emptyOrder()
            .withItem(carbonara)
            .withQuantity(0, 0)
    }

    @Test(expected = ArithmeticException::class)
    fun detectsQuantityOverflow() {

        emptyOrder()
            .withItem(carbonara, Int.MAX_VALUE)
            .withItem(carbonara)
    }
}
