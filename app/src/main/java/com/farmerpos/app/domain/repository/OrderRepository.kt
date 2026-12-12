package com.farmerpos.app.domain.repository

import com.farmerpos.app.domain.model.Order

interface OrderRepository {

    fun save(order: Order)

    fun findById(id: String): Order?

    fun findAll(): List<Order>
}
