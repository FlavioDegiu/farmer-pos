package com.farmerpos.app.presentation.billing

import com.farmerpos.app.domain.model.Money
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

object MoneyFormatter {
    fun format(money: Money): String = NumberFormat
        .getCurrencyInstance(Locale.ITALY)
        .format(BigDecimal.valueOf(money.cents, 2))
}
