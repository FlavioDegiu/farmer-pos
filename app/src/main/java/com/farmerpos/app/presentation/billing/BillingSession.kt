package com.farmerpos.app.presentation.billing

import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.domain.model.OrderStatus
import com.farmerpos.app.domain.repository.CatalogRepository
import com.farmerpos.app.domain.repository.ManagedOrderRepository
import java.util.UUID

class BillingSession(private val catalog: CatalogRepository, private val orders: ManagedOrderRepository) {
    fun load(table: Int = 1): BillingSnapshot {
        require(table > 0)
        val record = orders.findOpen(table)
        val order = record?.order ?: Order(UUID.randomUUID().toString(), table)
        BillCalculator.calculateTotal(order)
        return BillingSnapshot(catalog.getCategories(), catalog.getMenuItems(), order, record != null)
    }
    fun add(order: Order, item: MenuItem): Order = persist(order.withItem(item))
    fun increment(order: Order, index: Int): Order {
        val quantity = order.items[index].quantity
        if (quantity == Int.MAX_VALUE) throw ArithmeticException("Quantity overflow")
        return persist(order.withQuantity(index, quantity + 1))
    }
    fun decrement(order: Order, index: Int): Order {
        val quantity = order.items[index].quantity
        return persist(if (quantity == 1) order.withoutItem(index) else order.withQuantity(index, quantity - 1))
    }
    private fun persist(candidate: Order): Order {
        BillCalculator.calculateTotal(candidate)
        orders.save(candidate)
        return candidate
    }
    fun finish(order: Order, status: OrderStatus): BillingSnapshot {
        orders.finish(order.id, status)
        return load(order.tableNumber)
    }
}

data class BillingSnapshot(val categories: List<Category>, val menuItems: List<MenuItem>,
                           val order: Order, val persisted: Boolean = false)
