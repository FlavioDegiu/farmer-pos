package com.farmerpos.app.domain.repository

import com.farmerpos.app.domain.model.OrderRecord
import com.farmerpos.app.domain.model.OrderStatus

interface ManagedOrderRepository : OrderRepository {
    fun findOpen(tableNumber: Int): OrderRecord?
    fun openOrders(): List<OrderRecord>
    fun archive(limit: Int, offset: Int): List<OrderRecord>
    fun finish(id: String, status: OrderStatus)
}
