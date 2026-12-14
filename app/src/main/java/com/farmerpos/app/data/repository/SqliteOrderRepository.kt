package com.farmerpos.app.data.repository

import android.content.ContentValues
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.local.inTransaction
import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.domain.model.OrderItem
import com.farmerpos.app.domain.model.OrderRecord
import com.farmerpos.app.domain.model.OrderStatus
import com.farmerpos.app.domain.repository.ManagedOrderRepository

class SqliteOrderRepository(private val database: FarmerPosDatabase) : ManagedOrderRepository {
    override fun save(order: Order) {
        BillCalculator.calculateTotal(order)
        database.writableDatabase.inTransaction {
            val existing = rawQuery("SELECT table_number, status FROM orders WHERE id = ?", arrayOf(order.id)).use {
                if (it.moveToFirst()) it.getInt(0) to it.getString(1) else null
            }
            if (existing == null) {
                insertOrThrow("orders", null, ContentValues().apply {
                    put("id", order.id); put("table_number", order.tableNumber)
                    put("status", OrderStatus.OPEN.name); put("created_at", System.currentTimeMillis()); put("discount_cents", order.discount.cents)
                })
            } else {
                check(existing.first == order.tableNumber) { "Cannot move an existing order" }
                check(existing.second == OrderStatus.OPEN.name) { "Order is terminal" }
                check(update("orders", ContentValues().apply { put("discount_cents", order.discount.cents) },
                    "id = ? AND status = 'OPEN'", arrayOf(order.id)) == 1)
            }
            delete("order_items", "order_id = ?", arrayOf(order.id))
            order.items.forEachIndexed { index, item ->
                insertOrThrow("order_items", null, ContentValues().apply {
                    put("order_id", order.id); put("position", index)
                    put("menu_item_id", item.menuItemId); put("name_snapshot", item.nameSnapshot)
                    put("unit_price_cents", item.unitPrice.cents); put("quantity", item.quantity)
                    put("note", item.note); put("customized", if (item.customized) 1 else 0)
                })
            }
        }
    }
    override fun findById(id: String): Order? {
        require(id.isNotBlank())
        return load("o.id = ?", arrayOf(id)).singleOrNull()?.order
    }
    override fun findAll(): List<Order> = load().map { it.order }
    override fun findOpen(tableNumber: Int): OrderRecord? {
        require(tableNumber > 0)
        return load("o.status = 'OPEN' AND o.table_number = ?", arrayOf(tableNumber.toString())).singleOrNull()
    }
    override fun openOrders(): List<OrderRecord> = load("o.status = 'OPEN'")
    override fun archive(limit: Int, offset: Int): List<OrderRecord> {
        require(limit in 1..100 && offset >= 0)
        return load("o.id IN (SELECT id FROM orders WHERE status != 'OPEN' ORDER BY ended_at DESC, id LIMIT ? OFFSET ?)",
            arrayOf(limit.toString(), offset.toString()), "o.ended_at DESC, o.id, i.position")
    }
    override fun finish(id: String, status: OrderStatus) {
        require(status == OrderStatus.CLOSED || status == OrderStatus.CANCELLED)
        database.writableDatabase.inTransaction {
            if (status == OrderStatus.CLOSED) {
                check(rawQuery("SELECT 1 FROM order_items WHERE order_id = ? LIMIT 1", arrayOf(id)).use { it.moveToFirst() }) { "Cannot close empty order" }
            }
            val changed = update("orders", ContentValues().apply {
                put("status", status.name); put("ended_at", System.currentTimeMillis())
            }, "id = ? AND status = 'OPEN'", arrayOf(id))
            check(changed == 1) { "Order is missing or terminal" }
        }
    }
    // A separate last-attempt marker for each open order. Never changes bill contents.
    fun lastPrintSignature(id: String): String? = database.readableDatabase.rawQuery(
        "SELECT last_print_signature FROM orders WHERE id = ? AND status = 'OPEN'", arrayOf(id)
    ).use { cursor ->
        check(cursor.moveToFirst()) { "Order is missing or terminal" }
        if (cursor.isNull(0)) null else cursor.getString(0)
    }

    fun recordPrintSignature(id: String, signature: String) {
        require(Regex("[0-9a-f]{64}").matches(signature))
        database.writableDatabase.inTransaction {
            val updated = update("orders", ContentValues().apply {
                put("last_print_signature", signature)
            }, "id = ? AND status = 'OPEN'", arrayOf(id))
            check(updated == 1) { "Order is missing or terminal" }
        }
    }

    private fun load(where: String? = null, args: Array<String>? = null,
                     sort: String = "o.table_number, o.id, i.position"): List<OrderRecord> {
        val sql = """SELECT o.id, o.table_number, o.status, o.created_at, o.ended_at,
            i.position, i.menu_item_id, i.name_snapshot, i.unit_price_cents, i.quantity, i.note, i.customized, o.discount_cents
            FROM orders o LEFT JOIN order_items i ON o.id = i.order_id""" +
            (if (where == null) "" else " WHERE $where") + " ORDER BY $sort"
        return database.writableDatabase.inTransaction {
            val rows = linkedMapOf<String, Accumulator>()
            rawQuery(sql, args).use { c ->
                while (c.moveToNext()) {
                    val a = rows.getOrPut(c.getString(0)) {
                        Accumulator(c.getInt(1), OrderStatus.valueOf(c.getString(2)),
                            if (c.isNull(3)) null else c.getLong(3), if (c.isNull(4)) null else c.getLong(4), Money(c.getLong(12)))
                    }
                    if (!c.isNull(5)) a.items.add(OrderItem(c.getString(6), c.getString(7), Money(c.getLong(8)), c.getInt(9), c.getString(10), c.getInt(11) == 1))
                }
            }
            rows.map { (id, a) -> OrderRecord(Order(id, a.table, a.items, a.discount), a.status, a.createdAt, a.endedAt) }
        }
    }
    private class Accumulator(val table: Int, val status: OrderStatus, val createdAt: Long?, val endedAt: Long?, val discount: Money,
                              val items: MutableList<OrderItem> = mutableListOf())
}
