package com.farmerpos.app.domain.billing

import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order

object BillCalculator {
    fun calculateSubtotal(order: Order): Money = order.items.fold(Money.ZERO) { total, item -> total + item.lineTotal }
    fun calculateTotal(order: Order): Money {
        val subtotal = calculateSubtotal(order)
        require(order.discount.cents <= subtotal.cents) { "Discount exceeds subtotal" }
        return Money(subtotal.cents - order.discount.cents)
    }
}
