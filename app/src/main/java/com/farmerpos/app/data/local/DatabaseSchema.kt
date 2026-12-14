package com.farmerpos.app.data.local

internal object DatabaseSchema {
    const val DATABASE_NAME = "farmerpos.db"
    const val DATABASE_VERSION = 3
    // Keep v1 DDL frozen for migration tests and fresh installs.
    const val CREATE_CATEGORIES = """
        CREATE TABLE categories (
            id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL,
            display_order INTEGER NOT NULL DEFAULT 0,
            CHECK(length(trim(name)) > 0), CHECK(display_order >= 0))
    """
    const val CREATE_MENU_ITEMS = """
        CREATE TABLE menu_items (
            id TEXT NOT NULL PRIMARY KEY, category_id TEXT NOT NULL,
            name TEXT NOT NULL, price_cents INTEGER NOT NULL,
            is_available INTEGER NOT NULL DEFAULT 1,
            FOREIGN KEY(category_id) REFERENCES categories(id) ON DELETE RESTRICT,
            CHECK(length(trim(name)) > 0), CHECK(price_cents >= 0),
            CHECK(is_available IN (0, 1)))
    """
    const val CREATE_ORDERS = """
        CREATE TABLE orders (
            id TEXT NOT NULL PRIMARY KEY, table_number INTEGER NOT NULL,
            CHECK(table_number > 0))
    """
    const val CREATE_ORDER_ITEMS = """
        CREATE TABLE order_items (
            order_id TEXT NOT NULL, position INTEGER NOT NULL,
            menu_item_id TEXT NOT NULL, name_snapshot TEXT NOT NULL,
            unit_price_cents INTEGER NOT NULL, quantity INTEGER NOT NULL,
            PRIMARY KEY(order_id, position),
            FOREIGN KEY(order_id) REFERENCES orders(id) ON DELETE CASCADE,
            CHECK(position >= 0), CHECK(length(trim(name_snapshot)) > 0),
            CHECK(unit_price_cents >= 0), CHECK(quantity > 0))
    """
    const val CREATE_MENU_CATEGORY_INDEX = "CREATE INDEX idx_menu_items_category ON menu_items(category_id)"
    const val CREATE_ORDER_TABLE_INDEX = "CREATE INDEX idx_orders_table_number ON orders(table_number)"
    val MIGRATION_1_2 = listOf(
        "ALTER TABLE orders ADD COLUMN status TEXT NOT NULL DEFAULT 'OPEN' CHECK(status IN ('OPEN', 'CLOSED', 'CANCELLED'))",
        "ALTER TABLE orders ADD COLUMN created_at INTEGER",
        "ALTER TABLE orders ADD COLUMN ended_at INTEGER",
        "ALTER TABLE orders ADD COLUMN last_print_signature TEXT",
        "CREATE UNIQUE INDEX idx_one_open_order ON orders(table_number) WHERE status = 'OPEN'",
        "CREATE INDEX idx_order_archive ON orders(status, ended_at)"
    )
    val MIGRATION_2_3 = listOf(
        "ALTER TABLE orders ADD COLUMN discount_cents INTEGER NOT NULL DEFAULT 0 CHECK(discount_cents >= 0)",
        "ALTER TABLE order_items ADD COLUMN note TEXT NOT NULL DEFAULT '' CHECK(length(note) <= 240)",
        "ALTER TABLE order_items ADD COLUMN customized INTEGER NOT NULL DEFAULT 0 CHECK(customized IN (0,1))"
    )
}
