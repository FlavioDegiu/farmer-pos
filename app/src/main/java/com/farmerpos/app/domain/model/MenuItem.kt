
package com.farmerpos.app.domain.model

data class MenuItem(
    val id: String,
    val categoryId: String,
    val name: String,
    val price: Money,
    val isAvailable: Boolean = true
) {

    init {
        require(id.isNotBlank()) {
            "Menu item ID cannot be blank"
        }

        require(categoryId.isNotBlank()) {
            "Category ID cannot be blank"
        }

        require(name.isNotBlank()) {
            "Menu item name cannot be blank"
        }
    }
}
