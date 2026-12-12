package com.farmerpos.app.data.repository

import android.content.ContentValues
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.local.inTransaction
import com.farmerpos.app.data.local.updateOrInsertById
import com.farmerpos.app.domain.billing.BillCalculator
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order
import com.farmerpos.app.domain.model.OrderItem
import com.farmerpos.app.domain.repository.OrderRepository

class SqliteOrderRepository(
    private val database: FarmerPosDatabase
) : OrderRepository {

    override fun save(order: Order) {

        // Validate monetary arithmetic before persistence.
        BillCalculator.calculateTotal(order)

        database.writableDatabase.inTransaction {

            val orderValues = ContentValues().apply {

                put("table_number", order.tableNumber)
            }

            updateOrInsertById(
                table = "orders",
                id = order.id,
                values = orderValues
            )

            delete(
                "order_items",
                "order_id = ?",
                arrayOf(order.id)
            )

            order.items.forEachIndexed { index, item ->

                val values = ContentValues().apply {

                    put("order_id", order.id)

                    put("position", index)

                    put(
                        "menu_item_id",
                        item.menuItemId
                    )

                    put(
                        "name_snapshot",
                        item.nameSnapshot
                    )

                    put(
                        "unit_price_cents",
                        item.unitPrice.cents
                    )

                    put("quantity", item.quantity)
                }

                insertOrThrow(
                    "order_items",
                    null,
                    values
                )
            }
        }
    }

    override fun findById(id: String): Order? {

        require(id.isNotBlank()) {
            "Order ID cannot be blank"
        }

        return loadOrders(id).singleOrNull()
    }

    override fun findAll(): List<Order> {

        return loadOrders()
    }

    private fun loadOrders(
        id: String? = null
    ): List<Order> {

        val sql = """
            SELECT
                o.id,
                o.table_number,
                i.position,
                i.menu_item_id,
                i.name_snapshot,
                i.unit_price_cents,
                i.quantity
            FROM orders o
            LEFT JOIN order_items i
                ON o.id = i.order_id
        """.trimIndent()

        val selection = if (id != null) {
            " WHERE o.id = ?"
        } else {
            ""
        }

        val args = id?.let { arrayOf(it) }

        val query = sql +
                selection +
                " ORDER BY o.table_number, o.id, i.position"

        return database.writableDatabase.inTransaction {

            val orders =
                linkedMapOf<String, OrderAccumulator>()

            rawQuery(query, args).use { cursor ->

                while (cursor.moveToNext()) {

                    val orderId = cursor.getString(0)

                    val order = orders.getOrPut(orderId) {

                        OrderAccumulator(
                            tableNumber = cursor.getInt(1)
                        )
                    }

                    if (!cursor.isNull(2)) {

                        order.items.add(
                            OrderItem(
                                menuItemId = cursor.getString(3),
                                nameSnapshot = cursor.getString(4),
                                unitPrice = Money(
                                    cursor.getLong(5)
                                ),
                                quantity = cursor.getInt(6)
                            )
                        )
                    }
                }
            }

            orders.map { (orderId, data) ->

                Order(
                    id = orderId,
                    tableNumber = data.tableNumber,
                    items = data.items
                )
            }
        }
    }

    private class OrderAccumulator(
        val tableNumber: Int,
        val items: MutableList<OrderItem> =
            mutableListOf()
    )
}
