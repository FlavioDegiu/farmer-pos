package com.farmerpos.app.domain.model

data class OrderItem(
    val menuItemId: String,
    val nameSnapshot: String,
    val unitPrice: Money,
    val quantity: Int,
    val note: String = "",
    // True for a free item or a manually edited row; never merge with catalog additions.
    val customized: Boolean = false
) {
    init {
        require(menuItemId.isNotBlank())
        require(nameSnapshot.isNotBlank())
        require(quantity > 0)
        require(note.length <= 240 && note.none { it.isISOControl() })
        require(note.isEmpty() || customized)
    }
    val lineTotal: Money get() = unitPrice * quantity
    companion object {
        fun fromMenuItem(menuItem: MenuItem, quantity: Int = 1): OrderItem {
            require(menuItem.isAvailable) { "Menu item is unavailable" }
            return OrderItem(menuItem.id, menuItem.name, menuItem.price, quantity)
        }
    }
}
