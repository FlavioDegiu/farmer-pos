
package com.farmerpos.app.domain.model

data class OrderItem(
    val menuItemId: String,
    val nameSnapshot: String,
    val unitPrice: Money,
    val quantity: Int
) {

    init {
        require(menuItemId.isNotBlank()) {
            "Menu item ID cannot be blank"
        }

        require(nameSnapshot.isNotBlank()) {
            "Item name cannot be blank"
        }

        require(quantity > 0) {
            "Quantity must be positive"
        }
    }

    val lineTotal: Money
        get() = unitPrice * quantity

    companion object {

        fun fromMenuItem(
            menuItem: MenuItem,
            quantity: Int = 1
        ): OrderItem {

            require(menuItem.isAvailable) {
                "Menu item is unavailable"
            }

            return OrderItem(
                menuItemId = menuItem.id,
                nameSnapshot = menuItem.name,
                unitPrice = menuItem.price,
                quantity = quantity
            )
        }
    }
}
