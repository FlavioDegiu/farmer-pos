package com.farmerpos.app.presentation.billing

import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.domain.repository.CatalogRepository
import com.farmerpos.app.domain.repository.OrderRepository

// A single persistent draft for the Phase 5 MVP.
class BillingSession(
    private val catalog: CatalogRepository,
    private val orders: OrderRepository
) {
    fun load(): BillingSnapshot {
        val order = orders.findById(DRAFT_ID) ?: Order(DRAFT_ID, TABLE_NUMBER)
        BillCalculator.calculateTotal(order)
        return BillingSnapshot(catalog.getCategories(), catalog.getMenuItems(), order)
    }

    fun add(order: Order, item: MenuItem): Order = persist(order.withItem(item))

    fun increment(order: Order, index: Int): Order {
        val quantity = order.items[index].quantity
        if (quantity == Int.MAX_VALUE) throw ArithmeticException("Quantity overflow")
        return persist(order.withQuantity(index, quantity + 1))
    }

    fun decrement(order: Order, index: Int): Order {
        val quantity = order.items[index].quantity
        return persist(if (quantity == 1) order.withoutItem(index)
                       else order.withQuantity(index, quantity - 1))
    }

    private fun persist(candidate: Order): Order {
        require(candidate.id == DRAFT_ID && candidate.tableNumber == TABLE_NUMBER)
        BillCalculator.calculateTotal(candidate)
        orders.save(candidate)
        return candidate
    }

    companion object {
        const val DRAFT_ID = "phase5-draft-table-1"
        const val TABLE_NUMBER = 1
    }
}

data class BillingSnapshot(
    val categories: List<Category>,
    val menuItems: List<MenuItem>,
    val order: Order
)
