package com.farmerpos.app.presentation.billing

import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.domain.repository.CatalogRepository
import com.farmerpos.app.domain.repository.ManagedOrderRepository
import com.farmerpos.app.domain.model.OrderRecord
import com.farmerpos.app.domain.model.OrderStatus
import org.junit.Assert.*
import org.junit.Test

class BillingSessionTest {
    private val category = Category("primi", "Primi")
    private val item = MenuItem("carbonara", category.id, "Carbonara", Money(1200))
    private val orders = FakeOrders()
    private val catalog = object : CatalogRepository {
        override fun getCategories() = listOf(category)
        override fun getMenuItems(categoryId: String?) = listOf(item).filter { categoryId == null || it.categoryId == categoryId }
        override fun saveCategory(category: Category) = Unit
        override fun saveMenuItem(menuItem: MenuItem) = Unit
    }
    private val session = BillingSession(catalog, orders)

    @Test fun loadsEmptyDraftWhenNoOrderExists() {
        val state = session.load()
        assertEquals(1, state.order.tableNumber)
        assertFalse(state.persisted)
        assertTrue(state.order.items.isEmpty())
        assertNull(orders.saved)
    }
    @Test fun loadsCatalog() {
        val state = session.load()
        assertEquals(listOf(category), state.categories)
        assertEquals(listOf(item), state.menuItems)
    }
    @Test fun persistsAdditionBeforeReturningNewState() {
        val original = session.load().order
        val updated = session.add(original, item)
        assertSame(updated, orders.saved)
        assertTrue(original.items.isEmpty())
        assertEquals(Money(1200), BillCalculator.calculateTotal(updated))
    }
    @Test fun restoresLastCommittedDraft() {
        val updated = session.add(session.load().order, item)
        val reopened = BillingSession(catalog, orders).load()
        assertEquals(updated.items, reopened.order.items)
    }
    @Test fun incrementsAndPersistsQuantity() {
        val original = session.add(session.load().order, item)
        val updated = session.increment(original, 0)
        assertEquals(2, updated.items.single().quantity)
        assertSame(updated, orders.saved)
    }
    @Test fun removesLineWhenQuantityReachesZero() {
        val original = session.add(session.load().order, item)
        val updated = session.decrement(original, 0)
        assertTrue(updated.items.isEmpty())
        assertSame(updated, orders.saved)
    }
    @Test fun decrementsQuantityAboveOne() {
        val original = session.add(session.add(session.load().order, item), item)
        val updated = session.decrement(original, 0)
        assertEquals(1, updated.items.single().quantity)
        assertSame(updated, orders.saved)
    }
    @Test fun failedWriteLeavesLastConfirmedStateUntouched() {
        val original = session.add(session.load().order, item)
        orders.failWrites = true
        try {
            session.increment(original, 0)
            fail("Expected write failure")
        } catch (_: IllegalStateException) {
            // Expected failure from the fake repository.
        }
        assertSame(original, orders.saved)
        assertEquals(1, original.items.single().quantity)
    }
    @Test fun keepsTablesIndependent() {
        val first = session.add(session.load(1).order, item)
        val second = session.add(session.load(2).order, item)
        assertNotEquals(first.id, second.id)
        assertEquals(first.id, session.load(1).order.id)
        assertEquals(second.id, session.load(2).order.id)
    }
    @Test fun closingFreesTableWithNewOrderId() {
        val first = session.add(session.load(1).order, item)
        val fresh = session.finish(first, OrderStatus.CLOSED)
        assertNotEquals(first.id, fresh.order.id)
        assertFalse(fresh.persisted)
        assertTrue(fresh.order.items.isEmpty())
        assertEquals(OrderStatus.CLOSED, orders.archive(30, 0).single().status)
    }
    @Test fun cancelledOrderRetainsItems() {
        val first = session.add(session.load(1).order, item)
        session.finish(first, OrderStatus.CANCELLED)
        assertEquals(first.items, orders.archive(30, 0).single().order.items)
        assertEquals(OrderStatus.CANCELLED, orders.archive(30, 0).single().status)
    }
    private class FakeOrders : ManagedOrderRepository {
        private val records = linkedMapOf<String, OrderRecord>()
        var saved: Order? = null
        var failWrites = false
        override fun save(order: Order) {
            check(!failWrites) { "Injected failure" }
            check(records[order.id]?.status?.let { it == OrderStatus.OPEN } ?: true)
            check(openOrders().none { it.order.tableNumber == order.tableNumber && it.order.id != order.id })
            saved = order
            records[order.id] = OrderRecord(order, OrderStatus.OPEN, 1L, null)
        }
        override fun findById(id: String): Order? = records[id]?.order
        override fun findAll(): List<Order> = records.values.map { it.order }
        override fun findOpen(tableNumber: Int) = openOrders().singleOrNull { it.order.tableNumber == tableNumber }
        override fun openOrders() = records.values.filter { it.status == OrderStatus.OPEN }
        override fun archive(limit: Int, offset: Int) = records.values.filter { it.status != OrderStatus.OPEN }.drop(offset).take(limit)
        override fun finish(id: String, status: OrderStatus) {
            val current = requireNotNull(records[id])
            check(current.status == OrderStatus.OPEN && status != OrderStatus.OPEN)
            records[id] = current.copy(status = status, endedAt = 2L)
        }
    }
}
