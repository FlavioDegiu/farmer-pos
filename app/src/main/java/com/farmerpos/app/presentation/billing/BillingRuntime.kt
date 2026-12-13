package com.farmerpos.app.presentation.billing

import android.content.Context
import com.farmerpos.app.data.local.DemoCatalog
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.repository.SqliteCatalogRepository
import com.farmerpos.app.data.repository.SqliteOrderRepository
import java.util.concurrent.Executors

// Process-scoped worker: pending writes finish before a recreated screen loads.
internal object BillingRuntime {
    val executor = Executors.newSingleThreadExecutor()
    private var services: Services? = null

    @Synchronized
    fun get(context: Context): Services {
        return services ?: Services(context.applicationContext).also { services = it }
    }

    class Services(context: Context) {
        private val database = FarmerPosDatabase(context)
        val catalog = SqliteCatalogRepository(database)
        val orders = SqliteOrderRepository(database)
        val session = BillingSession(catalog, orders)

        fun seedDemo() {
            DemoCatalog.seedIfEmpty(database, catalog)
        }
    }
}
