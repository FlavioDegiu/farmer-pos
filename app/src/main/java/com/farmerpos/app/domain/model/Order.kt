package com.farmerpos.app.domain.model

import java.util.Collections

class Order(
    val id: String,
    val tableNumber: Int,
    items: List<OrderItem> = emptyList()
) {

    init {
        require(id.isNotBlank()) {
            "Order ID cannot be blank"
        }

        require(tableNumber > 0) {
            "Table number must be positive"
        }
    }

    val items: List<OrderItem> =
        Collections.unmodifiableList(ArrayList(items))

    fun withItem(
        menuItem: MenuItem,
        quantity: Int = 1
    ): Order {

        val newItem = OrderItem.fromMenuItem(
            menuItem,
            quantity
        )

        val index = items.indexOfFirst {

            it.menuItemId == newItem.menuItemId &&
                    it.nameSnapshot == newItem.nameSnapshot &&
                    it.unitPrice == newItem.unitPrice
        }

        if (index == -1) {

            return Order(
                id,
                tableNumber,
                items + newItem
            )
        }

        val existing = items[index]

        if (
            quantity > Int.MAX_VALUE - existing.quantity
        ) {
            throw ArithmeticException("Quantity overflow")
        }

        return withQuantity(
            index,
            existing.quantity + quantity
        )
    }

    fun withQuantity(
        index: Int,
        quantity: Int
    ): Order {

        require(index in items.indices) {
            "Invalid order item index"
        }

        require(quantity > 0) {
            "Quantity must be positive"
        }

        val updatedItems = items.toMutableList()

        updatedItems[index] =
            updatedItems[index].copy(quantity = quantity)

        return Order(
            id,
            tableNumber,
            updatedItems
        )
    }

    fun withoutItem(index: Int): Order {

        require(index in items.indices) {
            "Invalid order item index"
        }

        val updatedItems = items.toMutableList()

        updatedItems.removeAt(index)

        return Order(
            id,
            tableNumber,
            updatedItems
        )
    }
}
