package com.farmerpos.app.data.local

import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.repository.CatalogRepository

internal object DemoCatalog {
    fun seedIfEmpty(database: FarmerPosDatabase, catalog: CatalogRepository): Boolean =
        database.writableDatabase.inTransaction {
            if (catalog.getCategories().isNotEmpty() || catalog.getMenuItems().isNotEmpty()) {
                return@inTransaction false
            }
            val categories = listOf(
                Category("demo-antipasti", "Antipasti", 0),
                Category("demo-primi", "Primi", 1),
                Category("demo-secondi", "Secondi", 2),
                Category("demo-contorni", "Contorni", 3),
                Category("demo-bevande", "Bevande", 4),
                Category("demo-dolci", "Dolci", 5),
                Category("demo-coperti", "Coperti", 6)
            )
            categories.forEach(catalog::saveCategory)
            val items = listOf(
                item("bruschetta", "antipasti", "Bruschetta", 500),
                item("carbonara", "primi", "Carbonara", 1200),
                item("amatriciana", "primi", "Amatriciana", 1100),
                item("gricia", "primi", "Gricia", 1100),
                item("cacio", "primi", "Cacio e pepe", 1000),
                item("fettuccine", "primi", "Fettuccine", 1300),
                item("ravioli", "primi", "Ravioli", 1400),
                item("tagliata", "secondi", "Tagliata", 1800),
                item("bistecca", "secondi", "Bistecca", 2200),
                item("patate", "contorni", "Patate", 450),
                item("acqua", "bevande", "Acqua", 250),
                item("caffe", "bevande", "Caffè", 150),
                item("tiramisu", "dolci", "Tiramisù", 550),
                item("coperto", "coperti", "Coperto", 200)
            )
            items.forEach(catalog::saveMenuItem)
            true
        }

    private fun item(id: String, category: String, name: String, cents: Long) =
        MenuItem("demo-$id", "demo-$category", name, Money(cents))
}
