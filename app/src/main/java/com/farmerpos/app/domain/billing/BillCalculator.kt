package com.farmerpos.app.domain.billing

import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.model.Order

object BillCalculator {

    fun calculateTotal(order: Order): Money {

        return order.items.fold(Money.ZERO) { total, item ->

            total + item.lineTotal
        }
    }
}
