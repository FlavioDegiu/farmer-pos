package com.farmerpos.app.presentation.billing

import android.content.Context

internal class TablePreferences(context: Context, name: String = "farmerpos_tables") {
    private val preferences = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    fun load(): List<Int> {
        val value = preferences.getString("numbers", null) ?: return TableConfiguration.defaults
        return TableConfiguration.parse(value)
    }

    fun save(numbers: List<Int>) {
        val encoded = TableConfiguration.encode(numbers)
        check(preferences.edit().putString("numbers", encoded).commit()) { "Table settings write failed" }
    }
}
