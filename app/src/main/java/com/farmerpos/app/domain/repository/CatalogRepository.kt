package com.farmerpos.app.domain.repository

import com.farmerpos.app.domain.model.Category
import com.farmerpos.app.domain.model.MenuItem

interface CatalogRepository {

    fun getCategories(): List<Category>

    fun getMenuItems(
        categoryId: String? = null
    ): List<MenuItem>

    fun saveCategory(category: Category)

    fun saveMenuItem(menuItem: MenuItem)
}
