
package com.farmerpos.app.domain.model

data class Category(
    val id: String,
    val name: String,
    val displayOrder: Int = 0
) {

    init {
        require(id.isNotBlank()) {
            "Category ID cannot be blank"
        }

        require(name.isNotBlank()) {
            "Category name cannot be blank"
        }

        require(displayOrder >= 0) {
            "Display order cannot be negative"
        }
    }
}
