package com.farmerpos.app.printing.settings

import android.content.Context
import com.farmerpos.app.printing.encoding.ReceiptTextProfile
import com.farmerpos.app.printing.service.PrintAttemptStore

// All methods are invoked by BillingRuntime.executor.
class PrinterPreferences(context: Context) : PrintAttemptStore {
    private val preferences = context.applicationContext.getSharedPreferences(
        "farmerpos_printer", Context.MODE_PRIVATE
    )

    fun load(): PrinterSettings? {
        val host = preferences.getString("host", null) ?: return null
        return PrinterSettings(
            host, preferences.getInt("port", 9100), preferences.getInt("columns", 48),
            ReceiptTextProfile.valueOf(preferences.getString("profile", "ASCII") ?: "ASCII"), restaurantName()
        )
    }

    fun restaurantName(): String = preferences.getString("restaurant_name", "FARMERPOS") ?: "FARMERPOS"
    fun saveRestaurantName(name: String) {
        require(name.isNotBlank() && name.length <= 120 && name.none { it.isISOControl() })
        check(preferences.edit().putString("restaurant_name", name).commit())
    }
    fun save(settings: PrinterSettings) {
        check(preferences.edit().putString("host", settings.host)
            .putInt("port", settings.port).putInt("columns", settings.columns)
            .putString("profile", settings.profile.name).putString("restaurant_name", settings.restaurantName).commit()) { "Printer settings write failed" }
    }

    override fun lastSignature(): String? = preferences.getString("last_attempt", null)
    override fun record(signature: String) {
        check(preferences.edit().putString("last_attempt", signature).commit()) {
            "Print attempt could not be persisted"
        }
    }
}
