
package com.farmerpos.app.domain.model

import org.junit.Test

class CatalogModelTest {

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankCategoryId() {

        Category("", "Primi")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeDisplayOrder() {

        Category("cat-001", "Primi", -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankMenuItemName() {

        MenuItem(
            "item-001",
            "cat-001",
            "",
            Money(1200)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankCategoryReference() {

        MenuItem(
            "item-001",
            "",
            "Carbonara",
            Money(1200)
        )
    }
}
