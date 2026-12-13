package com.farmerpos.app.data.repository

import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.local.inTransaction

/** Catalog-only hard deletion. Order rows intentionally retain their snapshots. */
class CatalogAdministration(private val database: FarmerPosDatabase) {
    fun deleteItem(id: String) {
        require(id.isNotBlank())
        database.writableDatabase.inTransaction {
            check(delete("menu_items", "id = ?", arrayOf(id)) == 1) { "Menu item not found" }
        }
    }

    fun deleteCategory(id: String) {
        require(id.isNotBlank())
        database.writableDatabase.inTransaction {
            delete("menu_items", "category_id = ?", arrayOf(id))
            check(delete("categories", "id = ?", arrayOf(id)) == 1) { "Category not found" }
        }
    }
}
