package com.farmerpos.app.data.repository

import android.content.ContentValues
import com.farmerpos.app.data.local.FarmerPosDatabase
import com.farmerpos.app.data.local.inTransaction
import com.farmerpos.app.data.local.updateOrInsertById
import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem
import com.farmerpos.app.domain.model.Money
import com.farmerpos.app.domain.repository.CatalogRepository

class SqliteCatalogRepository(
    private val database: FarmerPosDatabase
) : CatalogRepository {

    override fun getCategories(): List<Category> {

        val categories = mutableListOf<Category>()

        val sql = """
            SELECT id, name, display_order
            FROM categories
            ORDER BY display_order, name, id
        """.trimIndent()

        database.readableDatabase
            .rawQuery(sql, null)
            .use { cursor ->

                while (cursor.moveToNext()) {

                    categories.add(
                        Category(
                            id = cursor.getString(0),
                            name = cursor.getString(1),
                            displayOrder = cursor.getInt(2)
                        )
                    )
                }
            }

        return categories
    }

    override fun getMenuItems(
        categoryId: String?
    ): List<MenuItem> {

        val items = mutableListOf<MenuItem>()

        val sql = """
            SELECT
                id,
                category_id,
                name,
                price_cents,
                is_available
            FROM menu_items
        """.trimIndent()

        val selection = if (categoryId != null) {
            " WHERE category_id = ?"
        } else {
            ""
        }

        val args = categoryId?.let {
            arrayOf(it)
        }

        database.readableDatabase
            .rawQuery(
                sql + selection + " ORDER BY name, id",
                args
            )
            .use { cursor ->

                while (cursor.moveToNext()) {

                    items.add(
                        MenuItem(
                            id = cursor.getString(0),
                            categoryId = cursor.getString(1),
                            name = cursor.getString(2),
                            price = Money(cursor.getLong(3)),
                            isAvailable = cursor.getInt(4) == 1
                        )
                    )
                }
            }

        return items
    }

    override fun saveCategory(category: Category) {

        val values = ContentValues().apply {

            put("name", category.name)

            put(
                "display_order",
                category.displayOrder
            )
        }

        database.writableDatabase.inTransaction {

            updateOrInsertById(
                table = "categories",
                id = category.id,
                values = values
            )
        }
    }

    override fun saveMenuItem(menuItem: MenuItem) {

        val values = ContentValues().apply {

            put("category_id", menuItem.categoryId)

            put("name", menuItem.name)

            put("price_cents", menuItem.price.cents)

            put(
                "is_available",
                if (menuItem.isAvailable) 1 else 0
            )
        }

        database.writableDatabase.inTransaction {

            updateOrInsertById(
                table = "menu_items",
                id = menuItem.id,
                values = values
            )
        }
    }
}
