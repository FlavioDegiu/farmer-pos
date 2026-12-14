package com.farmerpos.app.domain.model

import java.util.Collections
import java.util.UUID

class Order(val id: String, val tableNumber: Int, items: List<OrderItem> = emptyList(),
            val discount: Money = Money.ZERO) {
    init { require(id.isNotBlank()); require(tableNumber > 0) }
    val items: List<OrderItem> = Collections.unmodifiableList(ArrayList(items))
    private fun replace(items: List<OrderItem>) = Order(id, tableNumber, items, discount)
    fun withItem(menuItem: MenuItem, quantity: Int = 1): Order {
        val next = OrderItem.fromMenuItem(menuItem, quantity)
        val index = items.indexOfFirst { !it.customized && it.menuItemId == next.menuItemId &&
            it.nameSnapshot == next.nameSnapshot && it.unitPrice == next.unitPrice }
        if (index == -1) return replace(items + next)
        val existing = items[index]
        if (quantity > Int.MAX_VALUE - existing.quantity) throw ArithmeticException("Quantity overflow")
        return withQuantity(index, existing.quantity + quantity)
    }
    fun withQuantity(index: Int, quantity: Int): Order {
        require(index in items.indices && quantity > 0)
        return replace(items.toMutableList().apply { this[index] = this[index].copy(quantity = quantity) })
    }
    fun withoutItem(index: Int): Order {
        require(index in items.indices)
        return replace(items.toMutableList().apply { removeAt(index) })
    }
    fun withDiscount(value: Money): Order = Order(id, tableNumber, items, value)
    fun withFreeItem(name: String, price: Money, note: String = ""): Order {
        require(name.isNotBlank() && name.length <= 120 && name.none { it.isISOControl() })
        return replace(items + OrderItem("free-${UUID.randomUUID()}", name.trim(), price, 1, note.trim(), true))
    }
    // quantityToEdit is explicit; split a grouped row without changing its other units.
    fun withEditedItem(index: Int, price: Money, note: String, quantityToEdit: Int = 1): Order {
        require(index in items.indices)
        val item = items[index]
        require(quantityToEdit in 1..item.quantity)
        val edited = item.copy(unitPrice = price, note = note.trim(), quantity = quantityToEdit, customized = true)
        val result = items.toMutableList()
        if (quantityToEdit == item.quantity) result[index] = edited
        else {
            result[index] = item.copy(quantity = item.quantity - quantityToEdit)
            result.add(index + 1, edited)
        }
        return replace(result)
    }
}
