package com.farmerpos.app.domain.model

enum class OrderStatus { OPEN, CLOSED, CANCELLED }

data class OrderRecord(
    val order: Order,
    val status: OrderStatus,
    val createdAt: Long?, // null for migrated v1 orders
    val endedAt: Long?
)
