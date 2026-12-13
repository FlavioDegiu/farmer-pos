package com.farmerpos.app.presentation.billing

import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.domain.repository.CatalogRepository
import com.farmerpos.app.domain.repository.OrderRepository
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
        assertEquals(BillingSession.DRAFT_ID, state.order.id)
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
    private class FakeOrders : OrderRepository {
        var saved: Order? = null
        var failWrites = false
        override fun save(order: Order) {
            check(!failWrites) { "Injected failure" }
            saved = order
        }
        override fun findById(id: String): Order? = saved?.takeIf { it.id == id }
        override fun findAll(): List<Order> = listOfNotNull(saved)
    }
}
